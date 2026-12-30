package com.catjiang.xiaozhangben.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.decodeFromJsonElement

/** 可安全展示给用户的校验失败，不包含文件内容或本机路径。 */
internal class BackupProblem(message: String) : Exception(message)

/** 支持既有 schema 1，旧文件可省略 app、schema、kind、type 与 uid。 */
internal object BackupCodec {
    const val MAX_BYTES = 10 * 1024 * 1024
    const val MAX_TRANSACTIONS = 50_000
    const val MAX_CATEGORIES = 2_000
    private const val MAX_TIME = 253_402_300_799_999L
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    fun decode(text: String): Backup {
        check(text.length <= MAX_BYTES && text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES,
            "备份超过 10 MB，当前版本暂不支持，请保留原文件")
        check(text.isNotBlank(), "备份文件为空，请重新选择")
        checkDepth(text)
        val document = try { json.parseToJsonElement(text.removePrefix("\uFEFF")) }
            catch (_: SerializationException) { throw BackupProblem("文件格式不正确，请选择小账本导出的 JSON 备份") }
        val root = document as? JsonObject
            ?: throw BackupProblem("备份内容应为 JSON 对象，请选择小账本导出的文件")
        root["app"]?.let { check(it is JsonPrimitive && it.isString && it.content == "小账本",
            "该文件不是小账本备份，请重新选择") }
        root["schema"]?.let { check(it is JsonPrimitive && !it.isString && it.intOrNull == 1,
            "暂不支持此备份版本，请更新应用后再试") }
        // 旧编码器会省略空列表，空账本可能只含 exportedAt。
        val legacyEmpty = root.keys.all { it in setOf("app", "schema", "exportedAt") } &&
            (root["exportedAt"] as? JsonPrimitive)?.let { it.isString && validExportTime(it.content) } == true
        check("categories" in root || "transactions" in root || legacyEmpty,
            "未找到分类或账目，请选择小账本导出的 JSON 备份")
        listOf("categories", "transactions").forEach { name ->
            check(name !in root || root[name] is JsonArray, "备份的分类或账目格式不正确")
        }
        check(((root["categories"] as? JsonArray)?.size ?: 0) <= MAX_CATEGORIES, "备份分类超过 2000 个，当前版本暂不支持")
        check(((root["transactions"] as? JsonArray)?.size ?: 0) <= MAX_TRANSACTIONS, "备份账目超过 50000 笔，当前版本暂不支持")
        val backup = try { json.decodeFromJsonElement<Backup>(root) }
            catch (_: SerializationException) { throw BackupProblem("备份字段缺失或类型不正确，请重新导出后再试") }
        validate(backup)
        return backup
    }

    private fun validate(backup: Backup) {
        check(backup.app == "小账本", "该文件不是小账本备份，请重新选择")
        check(backup.schema == 1, "暂不支持此备份版本，请更新应用后再试")
        check(backup.exportedAt.length <= 128, "备份导出时间格式不正确")
        val categoryIds = HashSet<String>()
        backup.categories.forEachIndexed { index, category ->
            val row = "第 ${index + 1} 个分类"
            check(validKey(category.id), "$row 的标识不正确")
            check(categoryIds.add(category.id), "备份中存在重复的分类标识，请重新导出")
            check(category.name.isNotBlank() && category.name.length <= 256 && category.icon.length <= 256,
                "$row 的名称或图标不正确")
            check(category.kind in 0..1, "$row 的类型不受支持")
        }
        var total = 0L
        backup.transactions.forEachIndexed { index, tx ->
            val row = "第 ${index + 1} 笔账目"
            check(validKey(tx.catId), "$row 的分类标识不正确")
            check(tx.uid.isBlank() || validKey(tx.uid), "$row 的唯一标识不正确")
            check(tx.amount > 0L, "$row 的金额必须是大于 0 的整数分")
            check(tx.at in 1L..MAX_TIME && tx.created in 0L..MAX_TIME &&
                (tx.updated == null || tx.updated in 0L..MAX_TIME), "$row 的时间超出有效范围")
            check(tx.type in 0..1 && tx.src in 0..1, "$row 的类型或来源不受支持")
            check(tx.note.length <= 32_768, "$row 的备注过长")
            total = try { Math.addExact(total, tx.amount) }
                catch (_: ArithmeticException) { throw BackupProblem("备份总金额超出可处理范围，请检查文件") }
        }
    }

    private fun validExportTime(value: String): Boolean = runCatching {
        java.time.LocalDateTime.parse(value, java.time.format.DateTimeFormatter
            .ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(java.time.format.ResolverStyle.STRICT))
    }.isSuccess

    private fun validKey(value: String): Boolean = value.isNotBlank() && value.length <= 256 &&
        value.none { it.isISOControl() }

    /** 在解析器分配对象前限制嵌套深度，忽略字符串中的括号与转义引号。 */
    private fun checkDepth(text: String) {
        var depth = 0
        var quoted = false
        var escaped = false
        text.forEach { char ->
            if (quoted) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') quoted = false
            } else when (char) {
                '"' -> quoted = true
                '{', '[' -> { depth++; check(depth <= 32, "备份结构嵌套过深，请重新导出") }
                '}', ']' -> depth--
            }
        }
    }

    private fun check(condition: Boolean, message: String) {
        if (!condition) throw BackupProblem(message)
    }
}
