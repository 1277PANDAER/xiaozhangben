package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.capture.Rules
import com.catjiang.xiaozhangben.capture.suspectIds
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Pending
import com.catjiang.xiaozhangben.data.Tx
import com.catjiang.xiaozhangben.data.emo
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun PendingScreen(
    vm: AppViewModel,
    cats: List<Category>,
    onAdd: () -> Unit,
    onBack: () -> Unit
) {
    val pendings by vm.pendings.collectAsStateWithLifecycle()
    val txs by vm.txs.collectAsStateWithLifecycle()
    val expenses = remember(cats) { cats.filter { it.kind == 0 && it.deletedAt == null } }
    val catMap = remember(expenses) { expenses.associateBy { it.id } }
    val fallback = expenses.firstOrNull { it.locked }
    val suspects = remember(pendings, txs) { suspectIds(pendings, txs) }
    val eligible = remember(pendings, suspects) { pendings.filterNot { it.id in suspects } }
    val groups = remember(pendings) { pendings.groupBy { dayStart(it.at) } }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Pending?>(null) }
    var batch by remember { mutableStateOf<List<Pending>?>(null) }
    fun discard(p: Pending) {
        vm.discardPending(p)
        scope.launch {
            val result = snackbar.showSnackbar("已丢弃 " + money(p.amount), "撤销", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.restorePending(p)
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                Text("自动记账", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    fontFamily = LocalSkin.current.titleFamily, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.weight(1f))
                if (pendings.size > 1 && eligible.isNotEmpty()) {
                    TextButton(onClick = { batch = eligible }) { Text("批量确认") }
                }
            }
            // 文件选择器不能随队列滚出屏幕而离开组合。
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CaptureHealth(vm)
                PendingActions(vm, onAdd) { text -> scope.launch { snackbar.showSnackbar(text) } }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (pendings.isEmpty()) {
                    item(key = "empty") {
                        Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            LedgerArt(LocalSkin.current.style, Modifier.width(152.dp).height(100.dp), Scene.MAIL)
                            Text("暂无待确认的支出", modifier = Modifier.padding(top = 12.dp),
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("识别到的支付通知会显示在这里。", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    item(key = "summary") {
                        Column(Modifier.padding(horizontal = 4.dp)) {
                            Text("${pendings.size} 笔待确认", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            if (suspects.isNotEmpty()) {
                                Text("${suspects.size} 笔疑似重复，需逐笔核对，批量确认会跳过。",
                                    fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.error)
                            }
                            Text("点按可修改金额、时间、分类和备注，左滑可确认或丢弃。",
                                fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                groups.forEach { (day, list) ->
                    item(key = "day$day", contentType = "date") {
                        Text(if (day < yearStart()) fmtDateCN(day) else dayLabel(day),
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp), fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(list, key = { it.id }, contentType = { "payment" }) { p ->
                        val suspect = p.id in suspects
                        val category = catMap[p.catId] ?: fallback
                        SkinCard {
                            SwipeRow(
                                rowKey = p.id,
                                onClick = { editing = p },
                                onEdit = {
                                    if (suspect || category == null) editing = p
                                    else vm.confirmPending(p, category.id, p.amount, p.merchant, p.at)
                                },
                                onDelete = { discard(p) },
                                editLabel = if (suspect) "核对" else "确认",
                                deleteLabel = "丢弃"
                            ) { PendingRow(p, category, suspect) }
                        }
                    }
                }
            }
        }
    }

    editing?.let { p ->
        PendingConfirmDialog(
            p = p,
            cats = expenses,
            match = remember(p, pendings, txs) {
                if (p.id in suspects) nearestPayment(p, pendings, txs) else null
            },
            onDiscard = { editing = null; discard(p) },
            onDismiss = { editing = null },
            onConfirm = { catId, amount, note, at ->
                vm.confirmPending(p, catId, amount, note, at)
                editing = null
            }
        )
    }
    batch?.let { snapshot ->
        // 新到的通知不能混进已经展示笔数和总额的批次。如果已有候选变成疑似重复，则重新核对。
        val stale = remember(snapshot, eligible) { !eligible.toHashSet().containsAll(snapshot) }
        val total = remember(snapshot) { snapshot.sumOf { it.amount } }
        AlertDialog(
            onDismissRequest = { batch = null },
            title = { Text("批量确认支出") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("${snapshot.size} 笔，共 ${moneyAligned(total)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (stale) "部分记录已变化，请返回列表重新核对。"
                        else "按当前金额、时间和分类入账。疑似重复的记录及之后收到的新记录会留在待确认中。",
                        Modifier.padding(top = 8.dp), color = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = !stale, onClick = {
                    vm.confirmAllPendings(snapshot)
                    batch = null
                }) { Text("确认入账") }
            },
            dismissButton = { TextButton(onClick = { batch = null }) { Text("返回核对") } }
        )
    }
}

// 仅在打开疑似重复的详情时寻找参照记录，列表渲染仍共用按金额分组的索引。
private fun nearestPayment(p: Pending, pendings: List<Pending>, txs: List<Tx>): String? {
    val booked = txs.asSequence().filter { it.type == 0 && it.deletedAt == null && it.amount == p.amount }
        .minByOrNull { abs(it.at - p.at) }
    val queued = pendings.asSequence().filter { it.id != p.id && it.amount == p.amount }
        .minByOrNull { abs(it.at - p.at) }
    return when {
        booked != null && (queued == null || abs(booked.at - p.at) <= abs(queued.at - p.at)) ->
            "已入账 · " + fmtDateTime(booked.at) + " · " + booked.note.ifBlank { "无备注" }
        queued != null -> "待确认 · " + fmtDateTime(queued.at) + " · " +
            queued.merchant.ifBlank { Rules.channelLabel[queued.channel] ?: "无备注" }
        else -> null
    }
}

@Composable
private fun PendingRow(p: Pending, category: Category?, suspect: Boolean) {
    val label = Rules.channelLabel[p.channel] ?: "其他来源"
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),
            contentAlignment = Alignment.Center) { Text(category?.icon ?: emo(0x1F4E6), fontSize = 18.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.merchant.ifBlank { label + "支出" }, Modifier.weight(1f).padding(end = 6.dp),
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("-" + moneyAligned(p.amount), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.error)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label + " · " + (category?.name ?: "其他"), Modifier.weight(1f), fontSize = 12.sp,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val late = p.created - p.at > 90_000L
                Text(fmtHMS(p.at) + if (late) " 补录" else "", fontSize = 11.sp,
                    color = if (late) colors.tertiary else colors.onSurfaceVariant)
            }
            if (suspect) Text("疑似重复 · 点按核对", fontSize = 12.sp, color = colors.error)
        }
    }
}

@Composable
private fun PendingConfirmDialog(
    p: Pending,
    cats: List<Category>,
    match: String?,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, String, Long) -> Unit
) {
    var amountStr by remember { mutableStateOf(amountText(p.amount)) }
    var catId by remember { mutableStateOf(if (cats.any { it.id == p.catId }) p.catId else (cats.firstOrNull { it.locked }?.id ?: "")) }
    var note by remember { mutableStateOf(p.merchant) }
    var at by remember { mutableStateOf(p.at) }
    var err by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认这笔支出") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (match != null) {
                    Text("疑似重复，请核对下面这笔同额支出", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                    Text(match, modifier = Modifier.padding(vertical = 6.dp), fontSize = 13.sp,
                        lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onDiscard) { Text("丢弃当前待确认记录") }
                }
                Text("来源 · " + (Rules.channelLabel[p.channel] ?: "其他"), fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; err = "" },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("金额") },
                    prefix = { Text("¥") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (err.isNotEmpty()) {
                    Text(err, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(10.dp))
                CaptureTimeEditor(at) { at = it; err = "" }
                Spacer(Modifier.height(10.dp))
                Text("分类 · " + (cats.firstOrNull { it.id == catId }?.name ?: "请选择"), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cats.forEach { c ->
                        val on = c.id == catId
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .border(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                                .clickable { catId = c.id; err = "" }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.icon, fontSize = 13.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                c.name, fontSize = 13.sp,
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cents = Rules.parseYuanToCents(amountStr)
                if (cents == null) {
                    err = "金额格式不对（如 12.50）"
                } else if (at > System.currentTimeMillis()) {
                    err = "支付时间不能在未来"
                } else if (cats.none { it.id == catId }) {
                    err = "请选择分类"
                } else {
                    onConfirm(catId, cents, note.trim(), at)
                }
            }) { Text(if (match != null) "仍要入账" else "入账") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
