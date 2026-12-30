package com.catjiang.xiaozhangben.ui

import android.graphics.Paint
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import com.catjiang.xiaozhangben.data.Category
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlin.math.*

/** 手指从右往左扫（delta<0）= 查看更晚/当前周期，最多停在当前周期；手指从左往右扫（delta>0）= 回看更早历史。 */
internal fun periodShiftAfterSwipe(current: Int, dragDeltaX: Float): Int =
    if (dragDeltaX < 0f) (current + 1).coerceAtMost(0) else current - 1

@Composable
internal fun rememberExpensePeriod(now: Long, onChange: () -> Unit): Pair<ExpensePeriod, (PeriodUnit, Int) -> Unit> {
    var unit by rememberSaveable { mutableStateOf(PeriodUnit.MONTH) }
    var shift by rememberSaveable { mutableIntStateOf(0) }
    val period = remember(now, unit, shift) { expensePeriod(now, unit, shift) }
    return period to { next: PeriodUnit, steps: Int ->
        if (next != unit || steps != shift) {
            unit = next
            shift = steps.coerceAtMost(0)
            onChange()
        }
    }
}

internal fun visibleLegendRows(rows: List<LegendRow>, expanded: Boolean, selected: String): List<LegendRow> {
    if (expanded || rows.size <= 3) return rows
    val first = rows.take(3)
    val active = rows.firstOrNull { it.catId == selected }
    return if (active != null && active !in first) first.take(2) + active else first
}

private fun share(amount: Long, total: Long): String {
    val percent = if (total > 0) amount * 100.0 / total else 0.0
    return when {
        percent == 100.0 -> "100%"
        percent > 0 && percent < 0.1 -> "<0.1%"
        else -> String.format(Locale.CHINA, "%.1f%%", percent)
    }
}

@Composable
internal fun ExpenseCard(
    period: ExpensePeriod, changePeriod: (PeriodUnit, Int) -> Unit, summary: ExpenseSummary,
    cats: List<Category>, catMap: Map<String, Category>, selected: String, select: (String) -> Unit,
    ring: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val change by rememberUpdatedState(changePeriod)
    val toggle = { id: String -> select(if (id == selected) "" else id) }
    val scope = rememberCoroutineScope()
    var cardOffset by remember { mutableFloatStateOf(0f) }
    var cardWidth by remember { mutableIntStateOf(0) }
    val periodShift = period.shift
    val periodUnit = period.unit

    var motion by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun settleCard(target: Float) {
        motion?.cancel()
        motion = scope.launch {
            val animation = Animatable(cardOffset)
            animation.animateTo(target, tween(180)) { cardOffset = value }
            cardOffset = 0f
        }
    }

    fun changeWithSlide(direction: Int) {
        // 卡片向右翻（direction=-1）：查看更晚/当前周期；卡片向左翻（direction=1）：回看更早历史。
        val nextShift = periodShiftAfterSwipe(periodShift, direction.toFloat())
        if (nextShift == periodShift) {
            settleCard(0f)
            return
        }
        val width = cardWidth.coerceAtLeast(1).toFloat()
        val exit = if (direction < 0) -width else width
        motion?.cancel()
        motion = scope.launch {
            val outgoing = Animatable(cardOffset)
            outgoing.animateTo(exit, tween(180)) { cardOffset = value }
            change(periodUnit, nextShift)
            cardOffset = -exit
            val incoming = Animatable(-exit)
            incoming.animateTo(0f, tween(220)) { cardOffset = value }
        }
    }

    SkinCard(
        modifier = Modifier.fillMaxWidth()
            .offset { IntOffset(cardOffset.roundToInt(), 0) }
            .onSizeChanged { cardWidth = it.width }
            .pointerInput(period.unit, period.shift) {
                // 只在横向手势结束后翻一期，手指移动期间卡片同步跟手。
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { motion?.cancel(); dx = 0f },
                    onDragEnd = {
                        val threshold = 32.dp.toPx()
                        when {
                            dx < -threshold -> changeWithSlide(-1)
                            dx > threshold -> changeWithSlide(1)
                            else -> settleCard(0f)
                        }
                    },
                    onDragCancel = { settleCard(0f) }
                ) { _, delta ->
                    dx += delta
                    cardOffset = (cardOffset + delta).coerceIn(-size.width.toFloat() * 1.15f, size.width.toFloat() * 1.15f)
                }
            }
    ) {
        Box(Modifier.fillMaxWidth()) {
        ThemeWatermark(Modifier.width(180.dp).height(80.dp).align(Alignment.TopEnd))
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(period.label, color = colors.onSurface, fontWeight = FontWeight.Bold,
                    fontSize = 15.sp, modifier = Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(50)).background(colors.surfaceVariant).padding(2.dp)) {
                    PeriodUnit.entries.forEach { unit ->
                        val active = unit == period.unit
                        Text(unit.label, textAlign = TextAlign.Center, fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.width(42.dp).clip(RoundedCornerShape(50))
                                .background(if (active) colors.surface else Color.Transparent)
                                .selectable(active, role = Role.Tab) { motion?.cancel(); cardOffset = 0f; changePeriod(unit, 0) }
                                .padding(vertical = 6.dp))
                    }
                }
            }
            if (period.shift != 0) {
                val label = when (period.unit) {
                    PeriodUnit.DAY -> "回到今天"
                    PeriodUnit.MONTH -> "回到本月"
                    PeriodUnit.YEAR -> "回到今年"
                }
                Text(label, fontSize = 13.sp, color = colors.primary, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { motion?.cancel(); cardOffset = 0f; changePeriod(period.unit, 0) }.padding(vertical = 8.dp))
            }
            if (summary.rows.isEmpty() || summary.total <= 0L) {
                Column(Modifier.fillMaxWidth().heightIn(min = 130.dp).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    LedgerArt(LocalSkin.current.style, Modifier.width(148.dp).height(94.dp), Scene.SLEEP)
                    Text("这段时间暂无支出", fontSize = 14.sp, color = colors.onSurfaceVariant)
                    if (period.shift == 0 && !ring) Text("点下方 ＋ 记一笔", fontSize = 12.sp, color = colors.onSurfaceVariant)
                }
            } else if (ring) {
                ExpenseRing(summary, catMap, selected, toggle)
            } else {
                ExpenseBars(period, summary, cats, catMap, selected, toggle)
            }
        }
        }
    }
}

@Composable
private fun ExpenseBars(
    period: ExpensePeriod, summary: ExpenseSummary, cats: List<Category>, catMap: Map<String, Category>,
    selected: String, toggle: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val rows = summary.rows
    var expanded by rememberSaveable(period) { mutableStateOf(false) }
    val progress = remember(period) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(340)) }
    Row(Modifier.padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(money(if (progress.value == 1f) summary.total else (summary.total * progress.value.toDouble()).roundToLong()),
            fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        Spacer(Modifier.width(10.dp))
        Text("${summary.expenses.size} 笔支出", fontSize = 12.sp, color = colors.onSurfaceVariant)
    }
    Column(Modifier.animateContentSize(tween(200))) {
        val visible = visibleLegendRows(rows, expanded, selected)
        visible.forEach { row ->
            key(row.catId) {
                val active = selected == row.catId
                val color = palFor(cats, row.catId)
                val ratio by animateFloatAsState(row.amount.toFloat() / rows.first().amount, tween(240), label = "bar")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (active) colors.primary.copy(alpha = 0.10f) else Color.Transparent)
                    .selectable(active) { toggle(row.catId) }.padding(horizontal = 3.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(catMap[row.catId]?.name ?: "未知", fontSize = 13.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.width(68.dp),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colors.primary else colors.onSurface)
                    Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(50))
                        .background(colors.onSurface.copy(alpha = 0.055f))) {
                        Box(Modifier.fillMaxWidth((ratio * progress.value).coerceIn(0f, 1f)).fillMaxHeight()
                            .clip(RoundedCornerShape(50)).background(color))
                    }
                    Text(moneyAligned(row.amount), fontSize = 13.sp, color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(min = 81.dp).padding(start = 5.dp))
                    Text(share(row.amount, summary.total), fontSize = 12.sp, color = colors.onSurfaceVariant,
                        textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 52.dp))
                }
            }
        }
    }
    if (rows.size > 3) {
        Text(if (expanded) "收起" else "查看全部 ${rows.size} 个分类", fontSize = 12.sp,
            color = colors.primary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).wrapContentHeight()
                .clickable { expanded = !expanded }.padding(vertical = 10.dp))
    }
}

private data class Slice(val rank: Int, val row: LegendRow, val name: String, val percent: String, val start: Float, val sweep: Float) {
    private val angle = Math.toRadians((start + sweep / 2 - 90).toDouble())
    val x = cos(angle).toFloat()
    val y = sin(angle).toFloat()
}

/** 保持金额顺序，让小扇区分布在十二点的两侧，避免标注挤在同一边。 */
internal fun ringStart(sweeps: List<Float>): Int {
    if (sweeps.size < 3) return 0
    var start = 0
    var right = 0
    var angle = 0f
    for ((i, sweep) in sweeps.withIndex()) {
        if (angle + sweep / 2 < 180f) right = i + 1
        angle += sweep
    }
    // 移动顶部的分界线；跨过六点的扇区从右侧移到左侧。
    var shift = 0f
    var end = right
    var last = sweeps.take(right).sum()
    for (i in sweeps.lastIndex downTo 1) {
        if (right >= sweeps.size / 2) break
        shift += sweeps[i]
        right++
        while (end > 0 && last + shift - sweeps[end - 1] / 2 >= 180f) {
            last -= sweeps[--end]
            right--
        }
        start = i
    }
    return start
}

/** 从水平中线向上、向下排开；标注只向圆外移动，折线就不会穿过扇区。 */
internal fun labelPositions(anchors: List<Float>, gap: Float): List<Float> {
    val ys = anchors.toMutableList()
    val middle = anchors.count { it < 0f }
    for (i in middle - 2 downTo 0) ys[i] = min(ys[i], ys[i + 1] - gap)
    for (i in max(middle, 1)..ys.lastIndex) ys[i] = max(ys[i], ys[i - 1] + gap)
    return ys
}

@Composable
private fun ExpenseRing(summary: ExpenseSummary, catMap: Map<String, Category>, selected: String, toggle: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val base = LocalSkin.current.chart.firstOrNull() ?: colors.primary
    val slices = remember(summary, catMap) {
        val rows = summary.rows.filter { it.amount > 0 }
        val sweeps = rows.map { (it.amount * 360.0 / summary.total).toFloat() }
        val first = ringStart(sweeps)
        var start = 0f
        rows.indices.map { index ->
            val rank = (first + index) % rows.size
            val row = rows[rank]
            Slice(rank, row, catMap[row.catId]?.name ?: "未知", share(row.amount, summary.total), start, sweeps[rank])
                .also { start += it.sweep }
        }
    }
    val sides = remember(slices) { slices.groupBy { it.x >= 0 }.mapValues { (_, list) -> list.sortedBy { it.y } } }
    val active = slices.find { it.row.catId == selected }
    val density = LocalDensity.current
    val paint = remember(density) { TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = with(density) { 11.5.sp.toPx() }
    } }
    val gap = with(density) { 21.sp.toPx() }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
        val radius = minOf(94.dp, maxWidth * 0.22f)
        val spread = with(density) { (radius + 10.dp).toPx() }
        val positions = remember(sides, spread, gap) {
            sides.mapValues { (_, side) -> labelPositions(side.map { it.y * spread }, gap) }
        }
        val above = max(spread, -positions.values.minOf { it.first() }) + gap
        val below = max(spread, positions.values.maxOf { it.last() }) + gap * 0.5f
        val height = with(density) { (above + below).toDp() }
        val centerShift = with(density) { ((above - below) / 2).toDp() }
        val info = slices.joinToString("，") { "${it.name} ${it.percent}" }
        Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = info }
            .pointerInput(slices, selected, radius, above) {
                detectTapGestures { point ->
                    val diff = point - Offset(size.width / 2f, above)
                    val r = radius.toPx()
                    val angle = ((Math.toDegrees(atan2(diff.y.toDouble(), diff.x.toDouble())) + 450) % 360).toFloat()
                    val hit = if (diff.getDistance() in r * 0.60f..r + 4.dp.toPx())
                        slices.firstOrNull { angle < it.start + it.sweep } else null
                    toggle(hit?.row?.catId.orEmpty())
                }
            }) {
            val center = Offset(size.width / 2, above)
            val r = radius.toPx()
            val stroke = r * 0.38f
            val line = colors.onSurfaceVariant.copy(alpha = 0.58f)
            slices.forEach { s ->
                val tint = lerp(base, colors.surface, 0.74f * s.rank / max(1, slices.lastIndex))
                val extra = if (s == active) 3.dp.toPx() else 0f
                val mid = r - stroke / 2 + extra / 2
                val separator = if (slices.size == 1) 0f else min(s.sweep * 0.18f, 1.1.dp.toPx() / r * 57.3f)
                drawArc(tint, s.start - 90 + separator / 2, s.sweep - separator, false,
                    topLeft = center - Offset(mid, mid), size = Size(mid * 2, mid * 2), style = Stroke(stroke + extra))
            }
            sides.forEach { (right, side) ->
                val sign = if (right) 1 else -1
                val ys = positions.getValue(right)
                side.forEachIndexed { i, s ->
                    val y = center.y + ys[i]
                    val start = center + Offset(s.x, s.y) * (r + 5.dp.toPx())
                    val elbow = Offset(start.x + sign * 5.dp.toPx(), y)
                    val edge = if (right) size.width else 0f
                    drawLine(line, start, elbow, 0.8.dp.toPx())
                    drawLine(line, elbow, Offset(edge, y), 0.8.dp.toPx())
                    paint.color = (if (active == s) colors.primary else lerp(colors.onSurfaceVariant, colors.onSurface, 0.30f)).toArgb()
                    paint.isFakeBoldText = active == s
                    val suffix = " ${s.percent}"
                    paint.textSize = 11.5.sp.toPx()
                    val labelWidth = abs(edge - elbow.x) - 3.dp.toPx()
                    val fit = labelWidth / paint.measureText(s.name + suffix)
                    paint.textSize *= fit.coerceIn(0.88f, 1f)
                    val name = TextUtils.ellipsize(s.name, paint, (labelWidth - paint.measureText(suffix)).coerceAtLeast(0f), TextUtils.TruncateAt.END)
                    paint.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
                    drawContext.canvas.nativeCanvas.drawText("$name$suffix", edge, y - 3.dp.toPx(), paint)
                }
            }
        }
        Column(Modifier.offset(y = centerShift).width(radius * 1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val amount = money(active?.row?.amount ?: summary.total)
            Text(amount, fontWeight = FontWeight.Bold, fontSize = (16 - (amount.length - 7).coerceIn(0, 6)).sp,
                color = colors.onSurface, textAlign = TextAlign.Center, maxLines = 1)
            Text(active?.name ?: "${summary.expenses.size} 笔支出", fontSize = 11.sp,
                color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
