package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx

/** 每行独立惰性组合；长日账单不会因为整张纸被放进一个 item 而一次布局所有记录。 */
internal fun LazyListScope.receiptItems(
    receipts: List<ReceiptBatch>, categories: Map<String, Category>, sortMode: Int,
    pulseKey: Int, pulseId: Long, onEdit: (Tx) -> Unit, onDelete: (Tx) -> Unit, onClick: (Tx) -> Unit
) {
    receipts.forEachIndexed { page, receipt ->
        item(key = "receipt-${receipt.key}-head", contentType = "receipt-head") {
            ReceiptPaper(top = true) { ReceiptHeader(receipt, sortMode, page) }
        }
        receipt.rows.forEach { tx ->
            item(key = "receipt-tx-${tx.id}", contentType = "receipt-row") {
                ReceiptPaper {
                    SwipeRow(rowKey = tx.id, onEdit = { onEdit(tx) }, onDelete = { onDelete(tx) },
                        onClick = { onClick(tx) }) {
                        ReceiptRow(tx, categories[tx.catId], receipt.showDate,
                            flash = pulseKey > 0 && tx.id == pulseId, flashKey = pulseKey)
                    }
                }
            }
        }
        item(key = "receipt-${receipt.key}-foot", contentType = "receipt-foot") {
            ReceiptPaper(bottom = true) { ReceiptFooter(receipt) }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 低振幅撕边，正文始终位于安全内边距；纸色从皮肤角色取，不影响其他主题。 */
private class ReceiptShape(private val top: Boolean, private val bottom: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tooth = with(density) { 8.dp.toPx() }
        val depth = with(density) { 4.dp.toPx() }
        val count = (size.width / tooth).toInt().coerceAtLeast(1)
        val step = size.width / count
        val path = Path().apply {
            moveTo(0f, if (top) depth else 0f)
            if (top) repeat(count) { i ->
                lineTo((i + .5f) * step, 0f)
                lineTo((i + 1) * step, depth)
            } else lineTo(size.width, 0f)
            lineTo(size.width, size.height - if (bottom) depth else 0f)
            if (bottom) repeat(count) { i ->
                lineTo(size.width - (i + .5f) * step, size.height)
                lineTo(size.width - (i + 1) * step, size.height - depth)
            } else lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
private fun ReceiptPaper(
    modifier: Modifier = Modifier, top: Boolean = false, bottom: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = remember(top, bottom) { ReceiptShape(top, bottom) }
    Box(modifier.fillMaxWidth().drawWithCache {
        val edge = 7.dp.toPx()
        val shadow = colors.onSurface.copy(alpha = .075f)
        val left = Brush.horizontalGradient(listOf(Color.Transparent, shadow), 0f, edge)
        val right = Brush.horizontalGradient(listOf(shadow, Color.Transparent), size.width - edge, size.width)
        onDrawBehind {
            drawRect(left, size = Size(edge, size.height))
            drawRect(right, topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height))
        }
    }.padding(horizontal = 4.dp).clip(shape).paperTexture()) {
        content()
        if (bottom) PaperCurl(Modifier.align(Alignment.BottomEnd).width(62.dp).height(18.dp))
    }
}

/** 固定种子的轻微纸纤维，不使用位图，不随重组随机闪烁。 */
@Composable
private fun Modifier.paperTexture(): Modifier {
    val colors = MaterialTheme.colorScheme
    return drawWithCache {
        val paper = Brush.horizontalGradient(listOf(
            lerp(colors.surface, colors.surfaceVariant, .28f), colors.surface,
            lerp(colors.surface, colors.surfaceVariant, .12f), lerp(colors.surface, colors.surfaceVariant, .38f)))
        val speck = colors.onSurface.copy(alpha = .045f)
        val count = (size.width * size.height / (360.dp.toPx() * 1.dp.toPx())).toInt().coerceIn(18, 480)
        onDrawBehind {
            drawRect(paper)
            repeat(count) { i ->
                val x = ((i * 73 + 19) % 997) / 997f * size.width
                val y = ((i * 137 + 41) % 991) / 991f * size.height
                drawCircle(speck, .38.dp.toPx(), Offset(x, y))
            }
        }
    }
}

@Composable
private fun ReceiptHeader(receipt: ReceiptBatch, sortMode: Int, page: Int) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 23.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 270.dp || LocalDensity.current.fontScale > 1.15f
            val heading: @Composable () -> Unit = {
                Column {
                    Text("小 账 本", color = colors.onSurface, fontFamily = LocalSkin.current.titleFamily,
                        fontWeight = FontWeight.Bold, fontSize = 23.sp, letterSpacing = 2.sp)
                    Text("DAILY RECEIPT", color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
            if (compact) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    heading()
                    DateStamp(receipt.startDay, receipt.endDay, Modifier.align(Alignment.End))
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { heading() }
                    Spacer(Modifier.width(10.dp))
                    DateStamp(receipt.startDay, receipt.endDay)
                }
            }
        }
        Spacer(Modifier.height(19.dp))
        Text(if (receipt.showDate) (if (sortMode == 1) "金额从高到低" else "金额从低到高") + " · 第 ${page + 1} 张"
            else dayLabel(receipt.startDay), color = colors.onSurfaceVariant, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        ReceiptRule()
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("项目 / 时间", color = colors.onSurfaceVariant, fontSize = 10.sp)
            Text("支出 / 元", color = colors.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

/** 印章只展示账单真实日期，不使用安装日期或当前日期伪装历史账单。 */
@Composable
private fun DateStamp(start: Long, end: Long, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val first = receiptDate(start)
    val last = receiptDate(end)
    val range = start != end
    val description = "账单日期：" + first + if (range) " 至 $last" else ""
    Column(modifier.rotate(-9f).semantics(mergeDescendants = true) { contentDescription = description }
        .border(1.4.dp, colors.primary.copy(alpha = .83f), RoundedCornerShape(3.dp))
        .padding(3.dp).border(.6.dp, colors.primary.copy(alpha = .65f), RoundedCornerShape(1.dp))
        .drawWithContent {
            drawContent()
            // 少量纸色针孔模拟印泥不均；不让纹理接管文字语义。
            repeat(22) { i ->
                drawCircle(colors.surface.copy(alpha = .6f), .45.dp.toPx(),
                    Offset(((i * 53 + 7) % 101) / 101f * size.width, ((i * 37 + 11) % 97) / 97f * size.height))
            }
        }.padding(horizontal = 9.dp, vertical = 5.dp).clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (range) "账 单 日 期 区 间" else "账 单 日 期", color = colors.primary.copy(alpha = .9f), fontSize = 8.sp)
        Text(first, color = colors.primary, fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 17.sp)
        if (range) {
            Text("至 $last", color = colors.primary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun ReceiptRow(tx: Tx, category: Category?, showDate: Boolean, flash: Boolean, flashKey: Int) {
    val colors = MaterialTheme.colorScheme
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(flash, flashKey) {
        pulse.snapTo(if (flash && flashKey > 0) .14f else 0f)
        if (pulse.value > 0) pulse.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
    }
    val amount = receiptMoney(tx.amount)
    BoxWithConstraints(Modifier.fillMaxWidth().paperTexture()
        .background(colors.primary.copy(alpha = pulse.value)).padding(horizontal = 20.dp, vertical = 10.dp)) {
        val stacked = maxWidth < 240.dp || LocalDensity.current.fontScale > 1.15f || amount.length > 15
        val title: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                Text(tx.note.ifBlank { category?.name ?: "未分类" }, color = colors.onSurface,
                    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val details = listOfNotNull(category?.name?.takeIf { tx.note.isNotBlank() },
                    if (showDate) receiptDate(tx.at) + " " + fmtHM(tx.at) else fmtHM(tx.at),
                    "自动".takeIf { tx.src == 1 }).joinToString(" · ")
                Text(details, color = colors.onSurfaceVariant, fontSize = 10.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            }
        }
        if (stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                title(Modifier.fillMaxWidth())
                ReceiptAmount(amount, Modifier.align(Alignment.End), small = amount.length > 18)
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                title(Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                ReceiptAmount(amount)
            }
        }
    }
}

@Composable
private fun ReceiptAmount(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium, fontSize = if (small) 12.sp else 16.sp, textAlign = TextAlign.End)
}

@Composable
private fun ReceiptFooter(receipt: ReceiptBatch) {
    val colors = MaterialTheme.colorScheme
    val progress = remember(receipt.key, receipt.totalCents) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
    val total = receiptProgressCents(receipt.totalCents, (progress.value * 1000).toInt())
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 26.dp)) {
        ReceiptRule()
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 14.dp)) {
            val amount = receiptMoney(total)
            val stacked = maxWidth < 240.dp || LocalDensity.current.fontScale > 1.15f || amount.length > 15
            val label: @Composable () -> Unit = {
                Column {
                    Text("合计支出", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("共 ${receipt.rows.size} 笔记录", color = colors.onSurfaceVariant, fontSize = 10.sp,
                        modifier = Modifier.padding(top = 3.dp))
                }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    label()
                    ReceiptAmount(amount, Modifier.align(Alignment.End), small = amount.length > 18)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) { label(); ReceiptAmount(amount) }
            }
        }
        ReceiptRule()
        Text("好好生活，慢慢记录", color = colors.onSurfaceVariant, fontFamily = LocalSkin.current.titleFamily,
            fontSize = 10.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp))
        ReceiptBarcode(Modifier.align(Alignment.CenterHorizontally).width(96.dp).height(16.dp))
    }
}

@Composable
private fun ReceiptRule() {
    val color = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().height(1.dp)) {
        drawLine(color, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
    }
}

@Composable
private fun ReceiptBarcode(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f)
    Canvas(modifier.clearAndSetSemantics { }) {
        var x = 0f
        var i = 0
        val unit = size.width / 115f
        while (x < size.width - unit) {
            val width = (if (i % 5 == 0) 3 else if (i % 3 == 0) 2 else 1) * unit
            drawRect(color, Offset(x, 0f), Size(width.coerceAtMost(size.width - x), size.height))
            x += width + (if (i % 4 == 0) 3 else 2) * unit
            i++
        }
    }
}

@Composable
private fun PaperCurl(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.clearAndSetSemantics { }) {
        val fold = Path().apply {
            moveTo(0f, size.height)
            cubicTo(size.width * .45f, size.height, size.width * .7f, size.height * .9f, size.width, 0f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(fold, Brush.verticalGradient(listOf(colors.surface, colors.surfaceVariant)))
    }
}

/** 主题选择器里的小票缩略图同样使用纸张、撕边、墨色和印泥角色。 */
@Composable
internal fun ReceiptThumbnail() {
    val colors = MaterialTheme.colorScheme
    ReceiptPaper(Modifier.widthIn(max = 112.dp).rotate(3f), top = true, bottom = true) {
        Column(Modifier.fillMaxWidth().height(76.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.width(29.dp).height(5.dp).background(colors.onSurface.copy(alpha = .7f)))
                Box(Modifier.width(22.dp).height(12.dp).rotate(-12f).border(1.dp, colors.primary).padding(3.dp)
                    .background(colors.primary.copy(alpha = .28f)))
            }
            ReceiptRule()
            repeat(2) { index ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.width(if (index == 0) 37.dp else 26.dp).height(3.dp).background(colors.onSurfaceVariant.copy(alpha = .55f)))
                    Box(Modifier.width(17.dp).height(3.dp).background(colors.onSurfaceVariant))
                }
            }
            ReceiptRule()
        }
    }
}
