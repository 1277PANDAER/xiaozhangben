package com.catjiang.xiaozhangben.ui

import android.graphics.Region
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.catjiang.xiaozhangben.data.Category
import kotlin.math.ceil

/** 小票从所点日期的实际触点快速冒出；点击当前纸面外的任何空白即可收起。 */
@Composable
internal fun PinnedDayReceipt(
    receipt: ReceiptBatch, categories: Map<String, Category>, anchor: ReceiptPopupAnchor?,
    onAdd: () -> Unit, onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val opening = remember(receipt.key) { Animatable(0f) }
    var closing by remember(receipt.key) { mutableStateOf(false) }
    val dismiss = { closing = true }
    val currentDismiss by rememberUpdatedState(onDismiss)
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        val view = LocalView.current
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var target by remember(receipt.key) { mutableStateOf<ReceiptPopupBounds?>(null) }
        val leftInset = with(density) { (receipt.paperProfile.leftInsetDp + 4).dp.toPx() }
        val rightInset = with(density) { (receipt.paperProfile.rightInsetDp + 4).dp.toPx() }
        // 和实际绘制复用同一张纸轮廓：透明留边、撕口、折角裁切处不拦住背景点击。
        val paperRegion = remember(target, leftInset, rightInset, density, direction, receipt.paperProfile, colors) {
            target?.takeIf { it.width > leftInset + rightInset && it.height > 0f }?.let { bounds ->
                val size = Size(bounds.width - leftInset - rightInset, bounds.height)
                val outline = receiptPaperHitOutline(size, direction, density, receipt.paperProfile, colors)
                Region().apply { setPath(outline.asAndroidPath(), Region(0, 0, ceil(size.width).toInt(), ceil(size.height).toInt())) }
            }
        }
        val insidePaper by rememberUpdatedState(newValue = { point: Offset ->
            val coordinates = rootCoordinates?.takeIf { it.isAttached }
            val bounds = target
            if (coordinates == null || bounds == null || paperRegion == null) false else {
                val screen = coordinates.receiptScreenPosition(view, point)
                val frame = receiptPopupFrame(anchor, bounds, opening.value)
                val local = frame.localPoint(screen.x, screen.y, bounds)
                receiptPopupContains(frame, bounds, screen.x, screen.y, leftInset, rightInset) &&
                    paperRegion.contains((local.first - leftInset).toInt(), local.second.toInt())
            }
        })
        LaunchedEffect(target != null, closing) {
            if (closing) {
                opening.animateTo(0f, tween(150, easing = CubicBezierEasing(.4f, 0f, 1f, 1f)))
                currentDismiss()
            } else if (target != null) {
                opening.animateTo(1f, tween(300, easing = CubicBezierEasing(.2f, 0f, 0f, 1f)))
            }
        }
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.apply {
                setWindowAnimations(0)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            }
        }
        // 在唯一的全屏祖先上接收空白点击，不依赖被透明布局覆盖的底层 sibling。
        // detectTapGestures 会尊重按钮/滚动的事件消费，纸内阅读或滑动不会误关闭。
        Box(Modifier.fillMaxSize().onGloballyPositioned { rootCoordinates = it }
            .background(Color.Black.copy(alpha = .34f * opening.value))
            .pointerInput(receipt.key) { detectTapGestures { point -> if (!insidePaper(point)) dismiss() } }) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 24.dp)) {
                Box(Modifier.align(Alignment.Center).widthIn(max = 440.dp).fillMaxWidth().heightIn(max = maxHeight)
                    .onGloballyPositioned { coordinates ->
                        val screen = coordinates.receiptScreenPosition(view)
                        target = ReceiptPopupBounds(screen.x, screen.y, coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
                    }) {
                    Box(Modifier.graphicsLayer {
                        val bounds = target
                        if (bounds == null) alpha = 0f else {
                            val frame = receiptPopupFrame(anchor, bounds, opening.value)
                            transformOrigin = TransformOrigin.Center
                            translationX = frame.centerX - bounds.centerX
                            translationY = frame.centerY - bounds.centerY
                            scaleX = frame.scale
                            scaleY = frame.scale
                            alpha = frame.alpha
                        }
                    }) {
                        ReceiptPaper(Modifier.semantics { paneTitle = "当日小票" },
                            profile = receipt.paperProfile, top = true, bottom = true) {
                            Column(Modifier.fillMaxWidth()) {
                                // 固定图钉留白；页眉和明细一起滚动，避免大字体时页眉挤没正文。
                                Spacer(Modifier.height(receipt.paperProfile.safeInsetDp(top = true, minimum = 58).dp))
                                LazyColumn(Modifier.weight(1f, fill = false)) {
                                    item(key = "day-receipt-header", contentType = "day-receipt-header") {
                                        ReceiptHeader(receipt, sortMode = 0, page = 0, reservePaperTop = false)
                                    }
                                    if (receipt.rows.isEmpty()) item {
                                        Text("这一天没有支出记录", color = colors.onSurfaceVariant, fontSize = 13.sp,
                                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp))
                                    }
                                    items(receipt.rows, key = { it.id }, contentType = { "day-receipt-row" }) { tx ->
                                        ReceiptRow(tx, categories[tx.catId], showDate = false, flash = false, flashKey = 0)
                                    }
                                }
                                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                                    ReceiptRule()
                                    ReceiptTotals(receipt.totalCents, receipt.rows.size)
                                    ReceiptRule()
                                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp,
                                        bottom = receipt.paperProfile.safeInsetDp(top = false, minimum = 20).dp)) {
                                        if (maxWidth < 220.dp || LocalDensity.current.fontScale > 1.35f) {
                                            Column(Modifier.fillMaxWidth()) {
                                                Button(onClick = { if (!closing) onAdd() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("补记这一天") }
                                                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("关闭") }
                                            }
                                        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = dismiss, modifier = Modifier.widthIn(min = 64.dp).heightIn(min = 48.dp)) { Text("关闭") }
                                            Button(onClick = { if (!closing) onAdd() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("补记这一天") }
                                        }
                                    }
                                }
                            }
                        }
                        PaperPin(Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 36.dp).width(48.dp).height(58.dp),
                            progress = { 1f })
                    }
                }
            }
        }
    }
}

/** 针尖、针杆、塑料颈和钉帽共用同一条斜轴，投影仍朝纸面右下，不把针单独画歪。 */
@Composable
private fun PaperPin(modifier: Modifier, progress: () -> Float) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.clearAndSetSemantics { }) {
        val p = progress()
        if (p <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val tip = Offset(w * .31f, h * .87f)
        val settle = p * p * (3f - 2f * p)
        val alpha = p.coerceAtMost(1f)
        // 高处的钉帽投影更软、更远，针尖仅保留很小的接触影。
        repeat(9) { layer ->
            val blur = (9 - layer) * .48.dp.toPx()
            drawOval(colors.onSurface.copy(alpha = .016f * alpha),
                Offset(w * .35f - blur, h * .64f - blur * .35f),
                Size(w * .52f + blur * 2, h * .16f + blur * .7f))
        }
        drawCircle(colors.onSurface.copy(alpha = .32f * alpha), .95.dp.toPx(), tip)
        translate(left = (1f - settle) * 5.dp.toPx(), top = -(1f - settle) * 12.dp.toPx()) {
            rotate(degrees = 31f + (1f - settle) * 5f, pivot = tip) {
                val x = tip.x
                val headY = h * .31f
                val capWidth = w * .56f
                val capHeight = h * .17f
                drawLine(lerp(colors.onSurfaceVariant, colors.surface, .10f).copy(alpha = alpha),
                    Offset(x, h * .52f), tip, 1.65.dp.toPx(), cap = StrokeCap.Round)
                drawLine(colors.surface.copy(alpha = .9f * alpha), Offset(x - .32.dp.toPx(), h * .55f),
                    Offset(tip.x - .32.dp.toPx(), tip.y - 1.dp.toPx()), .48.dp.toPx(), cap = StrokeCap.Round)
                val base = Offset(x - w * .21f, h * .49f)
                drawOval(lerp(colors.primary, colors.onSurface, .32f).copy(alpha = alpha), base, Size(w * .42f, h * .12f))
                val neck = Path().apply {
                    moveTo(x - w * .16f, headY); lineTo(x + w * .16f, headY)
                    cubicTo(x + w * .11f, h * .42f, x + w * .12f, h * .49f, x + w * .21f, h * .53f)
                    quadraticTo(x, h * .59f, x - w * .21f, h * .53f)
                    cubicTo(x - w * .12f, h * .49f, x - w * .11f, h * .42f, x - w * .16f, headY)
                    close()
                }
                drawPath(neck, Brush.horizontalGradient(listOf(
                    lerp(colors.primary, colors.onSurface, .29f).copy(alpha = alpha),
                    lerp(colors.primary, colors.surface, .10f).copy(alpha = alpha),
                    colors.primary.copy(alpha = alpha), lerp(colors.primary, colors.onSurface, .30f).copy(alpha = alpha)),
                    x - w * .21f, x + w * .21f))
                drawOval(lerp(colors.primary, colors.onSurface, .29f).copy(alpha = alpha),
                    Offset(x - capWidth / 2, headY - capHeight * .27f), Size(capWidth, capHeight))
                drawOval(Brush.radialGradient(listOf(
                    lerp(colors.primary, colors.surface, .43f).copy(alpha = alpha),
                    colors.primary.copy(alpha = alpha), lerp(colors.primary, colors.onSurface, .24f).copy(alpha = alpha)),
                    center = Offset(x - capWidth * .13f, headY - capHeight * .12f), radius = capWidth * .68f),
                    Offset(x - capWidth / 2, headY - capHeight * .49f), Size(capWidth, capHeight * .78f))
                drawOval(colors.surface.copy(alpha = .56f * alpha), Offset(x - capWidth * .26f, headY - capHeight * .31f),
                    Size(capWidth * .24f, capHeight * .14f))
            }
        }
    }
}
