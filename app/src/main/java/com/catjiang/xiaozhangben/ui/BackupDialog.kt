package com.catjiang.xiaozhangben.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.catjiang.xiaozhangben.BuildConfig
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.BackupFiles
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 活跃的抽屉入口共用一套传输状态，失败时保留界面供重试。 */
@Composable
internal fun BackupDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files = remember { BackupFiles() }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun transfer(failure: String, action: suspend () -> String) {
        if (working) return
        working = true
        error = null
        scope.launch {
            try {
                val message = action()
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onDismiss()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                error = "无法读写所选文件，请检查文件位置或访问权限"
            } catch (_: Exception) {
                error = failure
            } finally {
                working = false
            }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) transfer("导出失败，请重试") {
            files.write(vm.exportJson()) { context.contentResolver.openOutputStream(uri) }
            "账本已导出，请妥善保存备份文件"
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) transfer("导入失败，请选择小账本导出的 JSON 账本") {
            val text = files.read { context.contentResolver.openInputStream(uri) }
            val (added, skipped) = vm.importJson(text)
            "导入完成，新增 $added 笔，跳过 $skipped 笔"
        }
    }
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text("账本备份") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("导出账目和分类为 JSON 文件，换机时可以导入。导入会合并账目，已有记录不会清空。")
                Text("当前文件不包含头像、设置和待确认记录。备份含有账目明细，请保存到可信的位置。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (working) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在处理，请稍候")
                }
            }
        },
        confirmButton = {
            Button(enabled = !working, onClick = { export.launch("xiaozhangben-${BuildConfig.VERSION_NAME}.json") }) { Text("导出备份") }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = { restore.launch(arrayOf("application/json", "text/*", "*/*")) }) { Text("导入备份") }
        }
    )
}
