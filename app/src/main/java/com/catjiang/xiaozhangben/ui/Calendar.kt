package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpenseCalendarBody(
    totals: Map<Long, Long>,
    initialStart: Long,
    initialEnd: Long,
    onApply: (Long, Long) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val today = dayStart(System.currentTimeMillis())
    var monthKey by remember { mutableStateOf(dayStart(if (initialStart > 0) initialStart else today)) }
    var selStart by remember { mutableStateOf(if (initialStart > 0) dayStart(initialStart) else 0L) }
    var selEndRaw by remember { mutableStateOf(if (initialEnd > 0) dayStart(initialEnd) else 0L) }

    val cal = remember(monthKey) { Calendar.getInstance().apply { timeInMillis = monthKey } }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val daysInMonth = remember(monthKey) {
        Calendar.getInstance().apply { set(year, month, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstOffset = remember(monthKey) {
        (Calendar.getInstance().apply { set(year, month, 1) }.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }
    val atMonthLimit = remember(monthKey) {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH)
        year > y || (year == y && month >= m)
    }

    fun dayTs(d: Int): Long =
        Calendar.getInstance().apply { set(year, month, d, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    fun applyMonth(delta: Int) {
        val c = Calendar.getInstance()
        c.timeInMillis = monthKey
        c.add(Calendar.MONTH, delta)
        monthKey = dayStart(c.timeInMillis)
    }

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { applyMonth(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上月")
            }
            Text(
                "${year}年${month + 1}月",
                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center
            )
            IconButton(onClick = { applyMonth(1) }, enabled = !atMonthLimit) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下月")
            }
        }
        Row(Modifier.fillMaxWidth()) {
            "一二三四五六日".forEach { w ->
                Text(
                    w.toString(), fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val rows = (daysInMonth + firstOffset + 6) / 7
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val idx = row * 7 + col
                    val day = idx - firstOffset + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        if (day in 1..daysInMonth) {
                            val ts = dayTs(day)
                            val total = totals[ts] ?: 0L
                            val future = ts > today
                            val isStart = selStart > 0L && ts == selStart
                            val isEnd = selEndRaw > 0L && ts == selEndRaw
                            val inMid = selStart > 0L && selEndRaw > 0L && ts > selStart && ts < selEndRaw
                            val isToday = ts == today
                            val singleDay = selStart > 0L && selEndRaw == 0L && ts == selStart
                            Box(
                                Modifier
                                    .width(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isStart || isEnd || singleDay -> MaterialTheme.colorScheme.primary
                                            inMid -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (future) Modifier
                                        else Modifier.combinedClickable(
                                            onClick = {
                                                if (selStart == 0L || selEndRaw > 0L) {
                                                    selStart = ts; selEndRaw = 0L
                                                } else {
                                                    if (ts < selStart) { selEndRaw = selStart; selStart = ts }
                                                    else selEndRaw = ts
                                                }
                                            },
                                            onDoubleClick = { onApply(ts, ts) }
                                        )
                                    )
                                    .padding(vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        day.toString(),
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            future -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            isStart || isEnd || singleDay -> Color.White
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        if (total > 0L) amountText(total) else if (isToday) "今" else " ",
                                        fontSize = 8.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        color = when {
                                            isStart || isEnd || singleDay -> Color.White
                                            else -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "单击选起止 · 双击看当天 · 数字为当日支出",
            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onCancel != null) {
                TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("取消") }
            }
            Button(
                enabled = selStart > 0L,
                onClick = { onApply(selStart, if (selEndRaw > 0L) selEndRaw else selStart) },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    if (selEndRaw > 0L) "查看区间" else "查看当天",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (selStart > 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                "已选：" + fmtDateCN(selStart) + if (selEndRaw > 0L) " — " + fmtDateCN(selEndRaw) else "",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun ExpenseCalendarDialog(
    totals: Map<Long, Long>,
    initialStart: Long,
    initialEnd: Long,
    onApply: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 18.dp,
                modifier = Modifier.padding(horizontal = 18.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    ExpenseCalendarBody(
                        totals = totals,
                        initialStart = initialStart,
                        initialEnd = initialEnd,
                        onApply = onApply,
                        onCancel = onDismiss
                    )
                }
            }
        }
    }
}
