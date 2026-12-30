package com.catjiang.xiaozhangben.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergeTest {

    private fun tx(id: Long, amount: Long, at: Long, note: String = "", uid: String = "") =
        BackupTx(id = id, catId = "e1", amount = amount, note = note, at = at, src = 0, uid = uid)

    @Test
    fun `重复导入同一份备份不新增`() {
        val backup = listOf(tx(1, 1200, 1_700_000_000_000), tx(2, 880, 1_700_000_100_000))
        val (first, skip1) = mergeBackup(emptySet(), backup)
        assertEquals(2, first.size)
        assertEquals(0, skip1)

        // 第二次导入同一份：全部被识别为已存在
        val (second, skip2) = mergeBackup(first.map { it.uid }.toSet(), backup)
        assertEquals(0, second.size)
        assertEquals(2, skip2)
    }

    @Test
    fun `换机导入不会因自增id重叠而丢单`() {
        // 本机已有 id=1，备份里也有 id=1 但其实是另一笔（不同时间/金额）
        val local = listOf(tx(1, 500, 1_700_000_000_000))
        val backup = listOf(tx(1, 9999, 1_700_000_900_000, note = "换机前的老账"))
        val (merged, skipped) = mergeBackup(local.map { it.uid }.toSet(), backup)
        assertEquals(1, merged.size)
        assertEquals(0, skipped)
        assertEquals(9999L, merged[0].amount)
    }

    @Test
    fun `旧备份没有uid时用稳定指纹去重`() {
        val legacy = listOf(tx(1, 1234, 1_700_000_000_000, "食堂"), tx(2, 1234, 1_700_000_000_000, "食堂"))
        // 同一内容出现两次（旧备份里 id 不同）→ 只保留一条
        val (merged, skipped) = mergeBackup(emptySet(), legacy)
        assertEquals(1, merged.size)
        assertEquals(1, skipped)
        assertEquals(32, merged[0].uid.length)
    }

    @Test
    fun `同金额同时间但备注不同属于两笔合法交易`() {
        val a = tx(1, 300, 1_700_000_000_000, "豆浆")
        val b = tx(2, 300, 1_700_000_000_000, "包子")
        val (merged, skipped) = mergeBackup(emptySet(), listOf(a, b))
        assertEquals(2, merged.size)
        assertEquals(0, skipped)
    }

    @Test
    fun `已有数据的设备再导入自己的备份不会翻倍`() {
        val own = listOf(tx(7, 456, 1_700_000_500_000, "奶茶", uid = "abc123abc123abc123abc123abc12345"))
        val (merged, skipped) = mergeBackup(setOf("abc123abc123abc123abc123abc12345"), own)
        assertTrue(merged.isEmpty())
        assertEquals(1, skipped)
    }

    @Test fun `历史收入在导入时保留类型且不和同内容支出合并`() {
        val expense = tx(1, 1234, 1_700_000_000_000)
        val income = expense.copy(type = 1)
        val (merged, skipped) = mergeBackup(emptySet(), listOf(expense, income))
        assertEquals(listOf(0, 1), merged.map { it.type })
        assertEquals(2, merged.map { it.uid }.distinct().size)
        assertEquals(0, skipped)
    }

    @Test fun `导出保留分类和交易类型同时过滤软删除记录`() {
        val categories = listOf(Category("e1", "餐饮", ""), Category("i1", "旧收入", "", kind = 1),
            Category("gone", "已删除", "", deletedAt = 3L))
        val expense = Tx(catId = "e1", amount = 100, at = 1, created = 1)
        val income = expense.copy(catId = "i1", type = 1)
        val backup = backupOf(categories, listOf(expense, income, expense.copy(deletedAt = 3)), "test")
        assertEquals(listOf(0, 1), backup.categories.map { it.kind })
        assertEquals(listOf(0, 1), backup.transactions.map { it.type })
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val restored = json.decodeFromString(Backup.serializer(), json.encodeToString(Backup.serializer(), backup))
        assertEquals(backup, restored)
    }

    @Test fun `旧分类字段缺少kind时仍默认为支出`() {
        val json = kotlinx.serialization.json.Json
        val backup = json.decodeFromString(Backup.serializer(),
            """{"categories":[{"id":"e1","name":"餐饮","icon":""}],"transactions":[]}""")
        assertEquals(0, backup.categories.single().kind)
    }
}
