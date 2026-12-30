package com.catjiang.xiaozhangben.data

import kotlinx.serialization.Serializable

@Serializable
data class BackupCat(val id: String, val name: String, val icon: String, val locked: Boolean = false, val sort: Int = 0, val kind: Int = 0)

@Serializable
data class BackupTx(
    val id: Long = 0,
    val catId: String,
    val amount: Long,
    val note: String = "",
    val at: Long,
    val created: Long = 0L,
    val updated: Long? = null,
    val src: Int = 0,
    /** 跨设备唯一标识；旧备份没有这个字段，导入时按 at+amount+note 生成稳定指纹 */
    val uid: String = "",
    /** 0=支出 1=收入；旧备份默认支出 */
    val type: Int = 0
)

@Serializable
data class Backup(val app: String = "小账本", val schema: Int = 1, val exportedAt: String = "", val categories: List<BackupCat> = emptyList(), val transactions: List<BackupTx> = emptyList())

/**
 * 备份合并（纯函数，便于单元测试）：
 * - 有 uid 的条目按 uid 判重
 * - 旧备份没有 uid → 用「发生时间+金额+备注+分类」生成稳定指纹，重复导入同样能识别
 * - 同金额同时间但备注不同的两笔，指纹不同，都会被保留（不会误合并合法交易）
 */
fun mergeBackup(existingUids: Set<String>, incoming: List<BackupTx>): Pair<List<Tx>, Int> {
    val seen = HashSet<String>(existingUids)
    val out = ArrayList<Tx>(incoming.size)
    var skipped = 0
    incoming.forEach { t ->
        val uid = t.uid.ifBlank { legacyUidOf(t) }
        if (!seen.add(uid)) { skipped++; return@forEach }
        out.add(
            Tx(
                catId = t.catId,
                amount = t.amount,
                note = t.note,
                at = t.at,
                created = if (t.created > 0) t.created else t.at,
                updated = t.updated,
                src = t.src,
                uid = uid,
                type = t.type
            )
        )
    }
    return out to skipped
}

/** 旧版备份没有 uid：生成 32 位稳定指纹（MD5，与 uid 同格式），同一笔重复导入指纹不变 */
fun legacyUidOf(t: BackupTx): String {
    val raw = t.at.toString() + "|" + t.amount + "|" + t.note + "|" + t.catId +
        (if (t.type == 0) "" else "|type=${t.type}")
    val md = java.security.MessageDigest.getInstance("MD5")
    return md.digest(raw.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

/** 纯转换便于核对旧收入类型及分类，已删除记录不进入用户导出文件。 */
internal fun backupOf(categories: List<Category>, transactions: List<Tx>, exportedAt: String): Backup = Backup(
    exportedAt = exportedAt,
    categories = categories.filter { it.deletedAt == null }.map {
        BackupCat(it.id, it.name, it.icon, it.locked, it.sort, it.kind)
    },
    transactions = transactions.filter { it.deletedAt == null }.map {
        BackupTx(it.id, it.catId, it.amount, it.note, it.at, it.created, it.updated, it.src, it.uid, it.type)
    }
)
