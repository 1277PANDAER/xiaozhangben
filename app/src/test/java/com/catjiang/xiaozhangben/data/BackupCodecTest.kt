package com.catjiang.xiaozhangben.data

import org.junit.Assert.*
import org.junit.Test

class BackupCodecTest {
    private val tx = BackupTx(catId = "e1", amount = 1234, at = 1_700_000_000_000L)
    private val category = BackupCat("e1", "餐饮", "")
    private fun valid(transaction: BackupTx = tx) = Backup(categories = listOf(category), transactions = listOf(transaction))
    private fun invalid(text: String, message: String = "") {
        try { BackupCodec.decode(text); fail("expected BackupProblem") }
        catch (failure: BackupProblem) { assertTrue(failure.message.orEmpty(), failure.message.orEmpty().contains(message)) }
    }
    private fun invalid(backup: Backup, message: String = "") = invalid(BackupCodec.encode(backup), message)

    @Test fun `新导出明确带备份版本及空列表可往返`() {
        val text = BackupCodec.encode(Backup())
        assertTrue(text.contains("\"schema\": 1"))
        assertTrue(text.contains("\"app\": \"小账本\""))
        assertEquals(Backup(), BackupCodec.decode(text))
    }

    @Test fun `兼容省略元数据和可选字段的旧备份`() {
        val restored = BackupCodec.decode("""{"categories":[{"id":"e1","name":"吃饭","icon":""}],"transactions":[{"catId":"e1","amount":10,"at":100}]}""")
        assertEquals(1, restored.schema)
        assertEquals(0, restored.categories.single().kind)
        assertEquals(0, restored.transactions.single().type)
        assertEquals("", restored.transactions.single().uid)
    }

    @Test fun `旧空账本省略列表时仍然识别`() {
        assertTrue(BackupCodec.decode("""{"exportedAt":"2026-12-30 10:00:00"}""").transactions.isEmpty())
        invalid("""{"exportedAt":"2026-02-30 10:00:00"}""")
    }

    @Test fun `兼容未知扩展字段和UTF8BOM`() {
        val text = BackupCodec.encode(valid()).dropLast(1) + ",\"extension\":{\"x\":1}}"
        assertEquals(valid(), BackupCodec.decode("\uFEFF" + text))
    }

    @Test fun `拒绝空文件损坏JSON和非账本对象`() {
        listOf("", "  ", "{", "[]", "null", "{}", "{\"foo\":1}", "{\"transactions\":null}", "{\"categories\":{}}").forEach { invalid(it) }
    }

    @Test fun `未知版本和其他应用在解码记录前明确失败`() {
        invalid("""{"schema":2,"transactions":[{}]}""", "备份版本")
        invalid("""{"schema":0,"transactions":[]}""", "备份版本")
        invalid("""{"schema":"1","transactions":[]}""", "备份版本")
        invalid("""{"app":"其他应用","transactions":[]}""", "不是小账本")
    }

    @Test fun `拒绝必要字段缺失和错误数值类型`() {
        invalid("""{"transactions":[{"catId":"e1","at":100}]}""", "字段")
        invalid("""{"transactions":[{"catId":"e1","at":100,"amount":1.5}]}""", "字段")
        invalid("""{"transactions":[{"catId":"e1","at":100,"amount":9223372036854775808}]}""", "字段")
    }

    @Test fun `拒绝非正数金额和金额总和溢出`() {
        invalid(valid(tx.copy(amount = 0)), "金额")
        invalid(valid(tx.copy(amount = -100)), "金额")
        invalid(Backup(transactions = listOf(tx.copy(amount = Long.MAX_VALUE), tx)), "总金额")
    }

    @Test fun `拒绝非法时间类型与来源`() {
        listOf(tx.copy(at = 0), tx.copy(at = Long.MAX_VALUE), tx.copy(created = -1), tx.copy(updated = -1),
            tx.copy(type = 2), tx.copy(src = -1)).forEach { invalid(valid(it)) }
    }

    @Test fun `历史收入类型来源和时间保持原样`() {
        val backup = valid(tx.copy(catId = "i1", type = 1, src = 1, created = 100, updated = 200))
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)))
    }

    @Test fun `拒绝异常标识过长备注和重复分类`() {
        invalid(valid(tx.copy(catId = "")), "分类标识")
        invalid(valid(tx.copy(uid = "bad\nuid")), "唯一标识")
        invalid(valid(tx.copy(note = "x".repeat(32_769))), "备注")
        invalid(valid().copy(categories = listOf(category, category)), "重复")
        invalid(valid().copy(categories = listOf(category.copy(name = " "))), "名称")
        invalid(valid().copy(categories = listOf(category.copy(kind = 2))), "类型")
    }

    @Test fun `解析前拒绝过深嵌套并正确忽略备注的括号和转义`() {
        invalid("[".repeat(33) + "]".repeat(33), "嵌套")
        val backup = valid(tx.copy(note = "[".repeat(100) + "\\\"" + "}".repeat(100)))
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)))
    }

    @Test fun `字节限制按UTF8而非字符数计算`() {
        invalid("中".repeat(BackupCodec.MAX_BYTES / 3 + 1), "10 MB")
    }

    @Test fun `记录和分类数量上限在解码内容前检查`() {
        invalid("{\"transactions\":[" + List(BackupCodec.MAX_TRANSACTIONS + 1) { "{}" }.joinToString(",") + "]}", "50000")
        invalid("{\"categories\":[" + List(BackupCodec.MAX_CATEGORIES + 1) { "{}" }.joinToString(",") + "]}", "2000")
    }
}
