package com.catjiang.xiaozhangben.data

import org.junit.Assert.*
import org.junit.Test

class BackupPlanTest {
    private val expenseOther = Category("e8", "其他", "", locked = true)
    private val incomeOther = Category("i9", "其他收入", "", locked = true, kind = 1)
    private val food = Category("e1", "本机分类", "")
    private val local = listOf(food, expenseOther, incomeOther)
    private val tx = BackupTx(catId = "e1", amount = 1234, at = 1_700_000_000_000L, uid = "test-uid")

    @Test fun `预览同时计算新增重复与分类而不更改输入`() {
        val backup = Backup(categories = listOf(BackupCat("new", "新增分类", "")),
            transactions = listOf(tx, tx, tx.copy(uid = "existing"), tx.copy(uid = "new", catId = "new")))
        val before = backup.copy()
        val uids = setOf("existing")
        val plan = planBackup(backup, local, uids)
        assertEquals(2, plan.transactions.size)
        assertEquals(2, plan.skipped)
        assertEquals("new", plan.categories.single().id)
        assertEquals(before, backup)
        assertEquals(setOf("existing"), uids)
    }

    @Test fun `已有分类内容不会被备份覆盖`() {
        val backup = Backup(categories = listOf(BackupCat("e1", "文件分类", "", kind = 1)))
        assertTrue(planBackup(backup, local, emptySet()).categories.isEmpty())
        assertEquals("本机分类", food.name)
    }

    @Test fun `删除分类不复活且新账目明确归入其他`() {
        val gone = Category("gone", "旧分类", "", deletedAt = 10)
        val backup = Backup(categories = listOf(BackupCat("gone", "旧分类", "")),
            transactions = listOf(tx.copy(catId = "gone")))
        val plan = planBackup(backup, local + gone, emptySet())
        assertTrue(plan.categories.isEmpty())
        assertEquals("e8", plan.transactions.single().catId)
        assertEquals(setOf("test-uid"), plan.reassignedUids)
        assertEquals(1, plan.reassigned)
        assertEquals(10L, gone.deletedAt)
    }

    @Test fun `删除账目墓碑参与去重不恢复`() {
        val plan = planBackup(Backup(transactions = listOf(tx)), local, setOf(tx.uid))
        assertTrue(plan.transactions.isEmpty())
        assertEquals(1, plan.skipped)
    }

    @Test fun `缺失和类型不匹配的分类按支出收入分别回退`() {
        val plan = planBackup(Backup(transactions = listOf(tx.copy(catId = "missing"),
            tx.copy(uid = "income", type = 1))), local, emptySet())
        assertEquals(listOf("e8", "i9"), plan.transactions.map { it.catId })
        assertEquals(listOf(0, 1), plan.transactions.map { it.type })
        assertEquals(2, plan.reassigned)
    }

    @Test fun `没有任何可用的其他分类时失败`() {
        try {
            planBackup(Backup(transactions = listOf(tx.copy(catId = "missing"))), listOf(food), emptySet())
            fail("expected BackupProblem")
        } catch (_: BackupProblem) { }
    }

    @Test fun `预览后的数据库变化需要重新计划`() {
        val backup = Backup(transactions = listOf(tx), categories = listOf(BackupCat("new", "新分类", "")))
        val first = planBackup(backup, local, emptySet())
        val current = planBackup(backup, local + Category("new", "当前分类", ""), setOf(tx.uid))
        assertEquals(1, first.transactions.size)
        assertEquals(1, first.categories.size)
        assertTrue(current.transactions.isEmpty())
        assertTrue(current.categories.isEmpty())
        assertEquals(1, current.skipped)
    }

    @Test fun `旧账目改分类回退后稳定身份仍与文件相同`() {
        val legacy = tx.copy(uid = "", catId = "missing")
        val first = planBackup(Backup(transactions = listOf(legacy)), local, emptySet())
        assertEquals(legacyUidOf(legacy), first.transactions.single().uid)
        val second = planBackup(Backup(transactions = listOf(legacy)), local, first.transactions.map { it.uid }.toSet())
        assertTrue(second.transactions.isEmpty())
        assertEquals(1, second.skipped)
    }

    @Test fun `合并后总金额溢出在写入前明确失败`() {
        val plan = planBackup(Backup(transactions = listOf(tx.copy(amount = Long.MAX_VALUE))), local, emptySet())
        try {
            checkBackupLedgerTotal(listOf(1L), plan)
            fail("expected BackupProblem")
        } catch (failure: BackupProblem) { assertTrue(failure.message.orEmpty().contains("合并后")) }
    }

    @Test fun `合并总金额校验只计入实际新增部分`() {
        val backup = Backup(transactions = listOf(tx.copy(amount = Long.MAX_VALUE)))
        checkBackupLedgerTotal(listOf(Long.MAX_VALUE), planBackup(backup, local, setOf(tx.uid)))
        checkBackupLedgerTotal(emptyList(), planBackup(backup, local, emptySet()))
    }

}
