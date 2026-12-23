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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.catjiang.xiaozhangben.capture.CaptureService
import com.catjiang.xiaozhangben.capture.Rules
import com.catjiang.xiaozhangben.data.AppViewModel
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Pending
import com.catjiang.xiaozhangben.data.emo
import kotlinx.coroutines.launch

@Composable
fun PendingScreen(vm: AppViewModel, cats: List<Category>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pendings by vm.pendings.collectAsStateWithLifecycle()
    val catMap = cats.associateBy { it.id }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Pending?>(null) }
    var permOn by remember { mutableStateOf(CaptureService.listenerEnabled(ctx)) }

    val groups = remember(pendings) {
        val map = LinkedHashMap<Long, MutableList<Pending>>()
        pendings.forEach { p -> map.getOrPut(dayStart(p.at)) { mutableListOf() }.add(p) }
        map.entries.map { it.key to it.value }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                Text("待确认", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.weight(1f))
                if (pendings.size > 1) {
                    TextButton(onClick = { vm.confirmAllPendings() }) { Text("全部确认") }
                }
            }

            if (!permOn) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(emo(0x26A0, 0xFE0F), fontSize = 17.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("通知使用权未开启", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("开启后才会收到新的微信/支付宝扣费", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { CaptureService.openListenerSettings(ctx) }) { Text("去开启") }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (pendings.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LedgerArt(LocalSkin.current.style, Modifier.width(152.dp).height(100.dp), full = true)
                    Text(
                        "暂无待确认的扣费\n支付后抓到通知会自动出现在这里",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp)
            ) {
                groups.forEach { (day, list) ->
                    item(key = "dp$day") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                            Text(dayLabel(day), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item(key = "cp$day") {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                            Column {
                                list.forEachIndexed { i, p ->
                                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                    SwipeRow(
                                        onEdit = {
                                            vm.confirmPending(p, p.catId, p.amount, if (p.merchant.isNotBlank()) p.merchant else Rules.channelLabel[p.channel] ?: "")
                                        },
                                        onDelete = {
                                            vm.discardPending(p)
                                            scope.launch {
                                                val r = snackbar.showSnackbar("已丢弃 " + money(p.amount), "撤销")
                                                if (r == SnackbarResult.ActionPerformed) vm.restorePending(p)
                                            }
                                        },
                                        editLabel = "确认",
                                        deleteLabel = "丢弃",
                                        content = {
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(64.dp)
                                                    .clickable { editing = p }
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) { Text(catMap[p.catId]?.icon ?: emo(0x1F4E6), fontSize = 19.sp) }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        if (p.merchant.isNotBlank()) p.merchant else (Rules.channelLabel[p.channel] ?: "未知") + "支出",
                                                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        (Rules.channelLabel[p.channel] ?: "") + " · " + (catMap[p.catId]?.name ?: "其他"),
                                                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text("-" + moneyAligned(p.amount), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                                    // 时间始终显示「支付时间」(at = 通知自带时间戳)；
                                                    // 进程被冻结导致的延迟送达只加「补录」角标，绝不替换成入队时间。
                                                    val late = p.created - p.at > 90_000L
                                                    Text(
                                                        fmtHMS(p.at) + if (late) " 补录" else "",
                                                        fontSize = 11.sp,
                                                        color = if (late) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
                if (pendings.isNotEmpty()) {
                    item {
                        Text(
                            "点一行可修改金额/分类/备注后入账；左滑「确认」按建议直接入账，「丢弃」不记账（可用撤销）。",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    editing?.let { p ->
        PendingConfirmDialog(
            p = p,
            cats = cats,
            onDismiss = { editing = null },
            onConfirm = { catId, amount, note ->
                vm.confirmPending(p, catId, amount, note)
                editing = null
            }
        )
    }
}

@Composable
private fun PendingConfirmDialog(p: Pending, cats: List<Category>, onDismiss: () -> Unit, onConfirm: (String, Long, String) -> Unit) {
    var amountStr by remember { mutableStateOf(amountText(p.amount)) }
    var catId by remember { mutableStateOf(if (cats.any { it.id == p.catId }) p.catId else (cats.firstOrNull { it.locked }?.id ?: "")) }
    var note by remember { mutableStateOf(p.merchant) }
    var err by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认这笔支出") },
        text = {
            Column {
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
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
                Text("分类", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                .clickable { catId = c.id }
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
                } else if (catId.isEmpty()) {
                    err = "请选择分类"
                } else {
                    onConfirm(catId, cents, note.trim())
                }
            }) { Text("入账") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
