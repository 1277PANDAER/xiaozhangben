package com.catjiang.xiaozhangben.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catjiang.xiaozhangben.capture.*
import com.catjiang.xiaozhangben.data.AppViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Calendar

@Composable
fun CaptureTimeEditor(at: Long, onChange: (Long) -> Unit) {
    val context = LocalContext.current
    val date = Calendar.getInstance().apply { timeInMillis = at }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            DatePickerDialog(context, { _, y, m, d ->
                date.set(y, m, d)
                onChange(date.timeInMillis)
            }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.maxDate = System.currentTimeMillis()
                show()
            }
        }) { Text(fmtDateCN(at), fontSize = 13.sp) }
        TextButton(onClick = {
            TimePickerDialog(context, { _, h, m -> onChange(combine(at, h, m, 0)) },
                hourOf(at), minuteOf(at), true).show()
        }) { Text(fmtHMS(at), fontSize = 13.sp) }
    }
}

private fun readBillFile(ctx: android.content.Context, uri: Uri): BillCsvResult {
    require(uri.scheme == "content") { "请使用系统文件选择器打开账单" }
    val output = ByteArrayOutputStream()
    ctx.contentResolver.openInputStream(uri)?.use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(output.size() + n <= BillCsv.MAX_BYTES) { "账单超过 4 MB，请缩短导出时间范围" }
            output.write(buffer, 0, n)
        }
    } ?: error("无法打开文件")
    return BillCsv.parse(output.toByteArray())
}

@Composable
internal fun PendingActions(vm: AppViewModel, onAdd: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf<ReviewBatch?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { readBillFile(ctx, uri) }
                    review = vm.previewBills(result)
                } catch (e: CancellationException) { throw e }
                catch (e: IllegalArgumentException) { error = e.message ?: "无法识别账单格式" }
                catch (_: Exception) { error = "无法读取账单，请先将明细保存在手机上再选择。" }
                finally { importing = false }
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onAdd, enabled = !importing, modifier = Modifier.weight(1f)) {
                Text("记一笔")
            }
            FilledTonalButton(onClick = {
                runCatching { picker.launch(arrayOf("*/*")) }.onFailure { error = "无法打开系统文件选择器" }
            }, enabled = !importing, modifier = Modifier.weight(1f)) { Text(if (importing) "处理中…" else "导入账单") }
        }
        Text("支持微信、支付宝 CSV 或单表 XLSX，压缩包请先解压。",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
    }
    review?.let { batch ->
        ReviewDialog(batch, importing, close = { review = null }) { selected ->
            if (!importing) {
                importing = true
                scope.launch {
                    try {
                        val added = vm.enqueueBills(selected)
                        review = null
                        onMessage(if (added == 0) "这些记录已处理，无需重复添加" else "已加入 $added 笔待确认，核对后再入账")
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = "未能加入待确认，请重试。" }
                    finally { importing = false }
                }
            }
        }
    }
    error?.let { message ->
        AlertDialog(onDismissRequest = { error = null }, title = { Text("补录未完成") },
            text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("知道了") } })
    }
}

@Composable
private fun ReviewDialog(batch: ReviewBatch, busy: Boolean, close: () -> Unit, accept: (List<ReviewItem>) -> Unit) {
    val safe = remember(batch) { batch.items.filterNot { it.suspect }.map { it.key }.toSet() }
    var checked by remember(batch) { mutableStateOf(safe) }
    val selected = remember(checked) { batch.items.filter { it.key in checked } }
    val total = selected.sumOf { it.pending.amount }
    AlertDialog(onDismissRequest = { if (!busy) close() }, title = { Text("补录预览") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text("可选 " + batch.items.size + " 笔 · 已处理或重复 " + batch.repeats + " 笔", fontSize = 13.sp)
                if (batch.skipped > 0) Text("已跳过 " + batch.skipped + " 笔非支出、退款或无效明细。", fontSize = 12.sp)
                if (batch.items.isEmpty()) Text("没有新的支出可补录。", Modifier.padding(top = 12.dp))
                if (safe.size < batch.items.size) Text("2 分钟内有同额记录，已默认取消勾选，请逐笔核对。",
                    fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.error)
                if (batch.items.size > 1 && (safe.isNotEmpty() || checked.isNotEmpty())) {
                    TextButton(enabled = !busy, onClick = { checked = if (checked.isEmpty()) safe else emptySet() }) {
                        Text(if (checked.isEmpty()) "选中无重复项" else "取消全选")
                    }
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(batch.items, key = { it.key }) { item ->
                        val p = item.pending
                        val on = item.key in checked
                        Row(Modifier.fillMaxWidth().toggleable(on, !busy, Role.Checkbox) { value ->
                            checked = if (value) checked + item.key else checked - item.key
                        }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = on, onCheckedChange = null, enabled = !busy)
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(p.merchant.ifBlank { Rules.channelLabel[p.channel].orEmpty() }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text(fmtDateTime(p.at), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (item.suspect) Text("疑似重复", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                            Text(moneyAligned(p.amount), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
                if (batch.items.isNotEmpty()) Text("已选 " + selected.size + " 笔，合计 " + moneyAligned(total),
                    Modifier.padding(top = 10.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }, confirmButton = {
            if (batch.items.isNotEmpty()) TextButton(enabled = !busy && selected.isNotEmpty(), onClick = { accept(selected) }) { Text("加入待确认") }
        }, dismissButton = { TextButton(enabled = !busy, onClick = close) { Text(if (batch.items.isEmpty()) "完成" else "取消") } })
}
