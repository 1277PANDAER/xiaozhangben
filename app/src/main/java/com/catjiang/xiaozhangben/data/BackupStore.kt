package com.catjiang.xiaozhangben.data

import androidx.room.withTransaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Room 快照、预览和确认写入共用规则。确认时重新读取数据库并在同一事务判重。 */
internal class BackupStore(private val db: AppDb) {
    private val dao = db.dao()

    suspend fun exportJson(): String {
        val backup = db.withTransaction {
            backupOf(dao.allCats(), dao.allTx(), SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date()))
        }
        return withContext(Dispatchers.Default) { BackupCodec.encode(backup) }
    }

    suspend fun preview(text: String): BackupPreview {
        val backup = withContext(Dispatchers.Default) { BackupCodec.decode(text) }
        val (categories, uids, amounts) = db.withTransaction {
            Triple(dao.allCats(), dao.txUids().toSet(), dao.activeTxAmounts())
        }
        return withContext(Dispatchers.Default) {
            val plan = planBackup(backup, categories, uids)
            checkBackupLedgerTotal(amounts, plan)
            BackupPreview(backup, plan)
        }
    }

    suspend fun merge(preview: BackupPreview): BackupImportResult = db.withTransaction {
        val categories = dao.allCats()
        val uids = dao.txUids().toSet()
        val amounts = dao.activeTxAmounts()
        val plan = withContext(Dispatchers.Default) {
            planBackup(preview.backup, categories, uids).also { checkBackupLedgerTotal(amounts, it) }
        }
        if (plan.categories.isNotEmpty()) dao.insertCats(plan.categories)
        val inserted = InsertedBills()
        var reassigned = 0
        if (plan.transactions.isNotEmpty()) dao.insertTxIgnore(plan.transactions).forEachIndexed { index, id ->
            val tx = plan.transactions[index]
            inserted.add(id, tx.amount)
            if (id != -1L && tx.uid in plan.reassignedUids) reassigned++
        }
        val saved = inserted.result()
        val added = saved?.count ?: 0
        BackupImportResult(added, preview.backup.transactions.size - added, plan.categories.size, reassigned, saved)
    }
}
