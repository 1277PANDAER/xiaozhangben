package com.catjiang.xiaozhangben.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.BuildConfig
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.BackupFiles
import com.catjiang.xiaozhangben.data.BackupImportState
import com.catjiang.xiaozhangben.data.BackupPreview
import com.catjiang.xiaozhangben.data.backupFailure
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 各入口共用预览与确认，导入状态随 ViewModel 存活。 */
@Composable
internal fun BackupDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.applicationContext.contentResolver
    val scope = rememberCoroutineScope()
    val files = remember { BackupFiles() }
    val importer = vm.backupImport
    val state by importer.state.collectAsStateWithLifecycle()
    var exporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }
    val working = exporting || state is BackupImportState.Reading || state is BackupImportState.Writing
    val preview = (state as? BackupImportState.Preview)?.data ?: (state as? BackupImportState.Writing)?.data
    val result = (state as? BackupImportState.Complete)?.result
    fun dismiss() { if (!working && importer.reset()) onDismiss() }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && !working) {
            exporting = true
            exportError = null
            scope.launch {
                try {
                    files.write(vm.exportJson()) { resolver.openOutputStream(uri) }
                    Toast.makeText(context, "账本已导出，请妥善保存备份文件", Toast.LENGTH_LONG).show()
                    importer.reset()
                    onDismiss()
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { exportError = backupFailure(failure, "导出失败，请重试") }
                finally { exporting = false }
            }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !working) {
            exportError = null
            importer.inspect { files.read { resolver.openInputStream(uri) } }
        }
    }
    AlertDialog(
        onDismissRequest = { dismiss() },
        title = { Text(when {
            result != null -> "导入完成"
            preview != null -> "导入预览"
            state is BackupImportState.Reading -> "检查备份"
            else -> "账本备份"
        }) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    result != null -> {
                        BackupCount("实际新增账目", "${result.added} 笔")
                        BackupCount("跳过已有或重复账目", "${result.skipped} 笔")
                        BackupCount("实际新增分类", "${result.categories} 个")
                        if (result.reassigned > 0) Text("${result.reassigned} 笔账目的分类不可用，已归入对应的其他分类。")
                        Text("已有记录保持原样。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    preview != null -> BackupPreviewContent(preview)
                    else -> {
                        Text("导出账目和分类为 JSON 文件，换机时可以导入。导入先预览，确认后合并，已有记录不会清空。")
                        Text("支持 10 MB 以内的 JSON 备份。当前文件不包含头像、设置和待确认记录。备份含有账目明细，请保存到可信的位置。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val error = exportError ?: (state as? BackupImportState.Failed)?.message
                    ?: (state as? BackupImportState.Preview)?.error
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (working) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(when (state) {
                        is BackupImportState.Reading -> "正在检查文件，尚未写入账本"
                        is BackupImportState.Writing -> "正在合并，请稍候"
                        else -> "正在导出，请稍候"
                    })
                }
            }
        },
        confirmButton = {
            when {
                result != null -> Button(onClick = { dismiss() }) { Text("完成") }
                preview != null -> Button(enabled = !working, onClick = { importer.confirm() }) { Text("确认合并") }
                else -> Button(enabled = !working, onClick = { export.launch("xiaozhangben-${BuildConfig.VERSION_NAME}.json") }) { Text("导出备份") }
            }
        },
        dismissButton = {
            when {
                result != null -> Unit
                preview != null -> TextButton(enabled = !working, onClick = { importer.reset() }) { Text("取消导入") }
                else -> TextButton(enabled = !working, onClick = { restore.launch(arrayOf("application/json", "text/*", "*/*")) }) { Text("导入备份") }
            }
        }
    )
}

@Composable
private fun BackupPreviewContent(preview: BackupPreview) {
    val backup = preview.backup
    val plan = preview.plan
    Text("文件包含 ${backup.transactions.size} 笔账目、${backup.categories.size} 个分类。当前尚未写入账本。")
    if (backup.transactions.isNotEmpty()) {
        val range = remember(backup) {
            val format = SimpleDateFormat("yyyy.MM.dd", Locale.CHINA)
            val first = backup.transactions.minOf { it.at }
            val last = backup.transactions.maxOf { it.at }
            val start = format.format(Date(first))
            val end = format.format(Date(last))
            if (start == end) start else "$start 至 $end"
        }
        Text(range, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    BackupCount("预计新增账目", "${plan.transactions.size} 笔")
    BackupCount("已有或文件内重复", "${plan.skipped} 笔")
    BackupCount("预计新增分类", "${plan.categories.size} 个")
    if (plan.reassigned > 0) Text("${plan.reassigned} 笔账目的分类已删除、缺失或类型不匹配，将归入对应的其他分类。")
    val income = backup.transactions.count { it.type == 1 }
    if (income > 0) Text("含 $income 笔历史收入，导入时会保留，首页支出统计不包含这些记录。",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("已有及已删除账目会跳过，同标识分类保留本机内容。确认时会重新核对，最终数量以导入结果为准。",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BackupCount(label: String, count: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Text(count, color = MaterialTheme.colorScheme.primary)
    }
}
