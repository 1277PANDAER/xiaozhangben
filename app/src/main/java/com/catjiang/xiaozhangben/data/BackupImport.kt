package com.catjiang.xiaozhangben.data

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class BackupPlan(
    val categories: List<Category>,
    val transactions: List<Tx>,
    val skipped: Int,
    val reassignedUids: Set<String>
) {
    val reassigned: Int get() = reassignedUids.size
}

internal data class BackupPreview(val backup: Backup, val plan: BackupPlan)

internal data class BackupImportResult(
    val added: Int,
    val skipped: Int,
    val categories: Int,
    val reassigned: Int,
    val receipt: ExpenseSave.Saved? = null
)

/** 所有本机分类（含墓碑）和交易 uid 都参与合并，不复活已删除记录。 */
internal fun planBackup(backup: Backup, existingCategories: List<Category>, existingUids: Set<String>): BackupPlan {
    val existingIds = existingCategories.map { it.id }.toHashSet()
    val categories = backup.categories.filter { it.id !in existingIds }.map {
        Category(it.id, it.name, it.icon, it.locked, it.sort, kind = it.kind)
    }
    val active = (existingCategories.filter { it.deletedAt == null } + categories).associateBy { it.id }
    val (incoming, skipped) = mergeBackup(existingUids, backup.transactions)
    val reassigned = HashSet<String>()
    val transactions = incoming.map { tx ->
        if (active[tx.catId]?.kind == tx.type) tx else {
            val fallbackId = if (tx.type == 0) "e8" else "i9"
            val fallback = active[fallbackId]?.takeIf { it.kind == tx.type }
                ?: active.values.firstOrNull { it.kind == tx.type && it.locked }
                ?: throw BackupProblem("部分账目缺少可用分类，请先检查分类或重新导出备份")
            reassigned.add(tx.uid)
            tx.copy(catId = fallback.id)
        }
    }
    return BackupPlan(categories, transactions, skipped, reassigned)
}

/** 本机与新增记录合计也必须可由 Long 分表示，避免合并后统计回绕。 */
internal fun checkBackupLedgerTotal(existingAmounts: List<Long>, plan: BackupPlan) {
    var total = 0L
    try {
        existingAmounts.forEach { total = Math.addExact(total, it) }
        plan.transactions.forEach { total = Math.addExact(total, it.amount) }
    } catch (_: ArithmeticException) {
        throw BackupProblem("合并后账本总金额超出可处理范围，请检查文件")
    }
}

internal sealed interface BackupImportState {
    data object Idle : BackupImportState
    data object Reading : BackupImportState
    data class Preview(val data: BackupPreview, val error: String? = null) : BackupImportState
    data class Writing(val data: BackupPreview) : BackupImportState
    data class Complete(val result: BackupImportResult) : BackupImportState
    data class Failed(val message: String) : BackupImportState
}

/** 由 ViewModel 持有，旋转和重组不会重复确认，也不会丢失已经读取的预览。 */
internal class BackupImportSession(
    private val scope: CoroutineScope,
    private val prepare: suspend (String) -> BackupPreview,
    private val merge: suspend (BackupPreview) -> BackupImportResult
) {
    private val current = MutableStateFlow<BackupImportState>(BackupImportState.Idle)
    val state = current.asStateFlow()

    fun inspect(read: suspend () -> String) {
        if (busy()) return
        current.value = BackupImportState.Reading
        scope.launch {
            try { current.value = BackupImportState.Preview(prepare(read())) }
            catch (cancelled: CancellationException) { current.value = BackupImportState.Idle; throw cancelled }
            catch (failure: Exception) {
                current.value = BackupImportState.Failed(backupFailure(failure, "读取备份失败，请重新选择文件"))
            }
        }
    }

    fun confirm() {
        val preview = (current.value as? BackupImportState.Preview)?.data ?: return
        current.value = BackupImportState.Writing(preview)
        scope.launch {
            try { current.value = BackupImportState.Complete(merge(preview)) }
            catch (cancelled: CancellationException) {
                current.value = BackupImportState.Preview(preview)
                throw cancelled
            } catch (failure: Exception) {
                current.value = BackupImportState.Preview(preview,
                    backupFailure(failure, "合并失败，本次变更未保存，可以重试"))
            }
        }
    }

    fun reset(): Boolean {
        if (busy()) return false
        current.value = BackupImportState.Idle
        return true
    }

    private fun busy() = current.value is BackupImportState.Reading || current.value is BackupImportState.Writing
}

internal fun backupFailure(failure: Exception, fallback: String): String = when (failure) {
    is BackupProblem -> failure.message ?: fallback
    is IOException, is SecurityException -> "无法读写所选文件，请检查文件位置或访问权限"
    else -> fallback
}
