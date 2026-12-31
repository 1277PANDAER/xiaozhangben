package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.*
import kotlin.math.min

private val previewPaper = receiptPaperProfile("theme-preview")

private fun PaperTurn.extent(size: Size, density: Density): Size {
    val width = min(with(density) { sizeDp.dp.toPx() }, size.width * .22f)
    return Size(width, min(width * depthRatio, size.height * .44f))
}

/** 折角会真正改变纸张外轮廓，不是把三角形贴在完整矩形上。 */
private class ReceiptShape(
    private val top: Boolean, private val bottom: Boolean, private val profile: ReceiptPaperProfile
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val visible = profile.turns.filter { if (it.corner.top) top else bottom }
        fun turn(corner: PaperCorner) = visible.firstOrNull { it.corner == corner }
        fun extent(corner: PaperCorner) = turn(corner)?.extent(size, density) ?: Size.Zero
        val tl = extent(PaperCorner.TOP_LEFT)
        val tr = extent(PaperCorner.TOP_RIGHT)
        val bl = extent(PaperCorner.BOTTOM_LEFT)
        val br = extent(PaperCorner.BOTTOM_RIGHT)
        val w = size.width
        val h = size.height
        val tooth = with(density) { 7.dp.toPx() }
        val depth = with(density) { 3.5.dp.toPx() }
        val path = Path().apply {
            moveTo(0f, tl.height)
            lineTo(tl.width, 0f)
            if (top) roughEdge(tl.width, w - tr.width, 0f, tooth, depth, profile.tearSeed)
            else lineTo(w, 0f)
            lineTo(w, tr.height)
            lineTo(w, h - br.height)
            lineTo(w - br.width, h)
            if (bottom) roughEdge(w - br.width, bl.width, h, tooth, -depth, profile.tearSeed xor 0x7251)
            else lineTo(0f, h)
            lineTo(0f, h - bl.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/** 纸面及可见卷边的并集；纸背仍属于小票，只有真正透明的角才交给背景关闭。 */
internal fun receiptPaperHitOutline(
    size: Size, layoutDirection: LayoutDirection, density: Density,
    profile: ReceiptPaperProfile, colors: ColorScheme
): Path {
    val outline = (ReceiptShape(top = true, bottom = true, profile)
        .createOutline(size, layoutDirection, density) as Outline.Generic).path
    for (turn in profile.turns.filter { it.kind == PaperTurnKind.CURL }) {
        val extent = turn.extent(size, density)
        val curl = android.graphics.Path(buildCurlArt(turn, extent, colors).outline.asAndroidPath())
        val transform = android.graphics.Matrix().apply {
            setScale(if (turn.corner.left) 1f else -1f, if (turn.corner.top) 1f else -1f)
            postTranslate(if (turn.corner.left) 0f else size.width, if (turn.corner.top) 0f else size.height)
        }
        curl.transform(transform)
        outline.asAndroidPath().op(curl, android.graphics.Path.Op.UNION)
    }
    return outline
}

private fun Path.roughEdge(from: Float, to: Float, y: Float, tooth: Float, depth: Float, seed: Int) {
    val count = (kotlin.math.abs(to - from) / tooth).toInt().coerceAtLeast(1)
    val step = (to - from) / count
    repeat(count) { index ->
        val uneven = .58f + ((seed ushr (index % 24)) and 7) / 7f * .42f
        lineTo(from + (index + .48f) * step, y + depth * uneven)
        lineTo(from + (index + 1) * step, y)
    }
}

/** 页眉、正文、页脚共用相同的横向错位与轮廓参数，保持逐行惰性布局且没有接缝。 */
@Composable
internal fun ReceiptPaper(
    modifier: Modifier = Modifier, profile: ReceiptPaperProfile = previewPaper,
    top: Boolean = false, bottom: Boolean = false, content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = remember(top, bottom, profile) { ReceiptShape(top, bottom, profile) }
    val turns = remember(top, bottom, profile) { profile.turns.filter { if (it.corner.top) top else bottom } }
    Box(modifier.fillMaxWidth().padding(start = (profile.leftInsetDp + 4).dp, end = (profile.rightInsetDp + 4).dp)
        .drawWithCache {
            val outline = (shape.createOutline(size, layoutDirection, this) as Outline.Generic).path
            val spreadUnit = .85.dp.toPx()
            val lift = 2.dp.toPx()
            val margin = 14.dp.toPx()
            val dimensions = turns.map { it to it.extent(size, this) }
            val curls = dimensions.filter { it.first.kind == PaperTurnKind.CURL }
                .associate { (turn, extent) -> turn to buildCurlArt(turn, extent, colors) }
            onDrawWithContent {
                if (size.width > 0 && size.height > 0) {
                    // 内部分段只投侧影；不在交易行之间画出横向阴影接缝。
                    clipRect(left = -margin, top = if (top) -margin else 0f,
                        right = size.width + margin, bottom = size.height + if (bottom) margin else 0f) {
                        repeat(6) { layer ->
                            val spread = (layer + 1) * spreadUnit
                            withTransform({
                                translate(top = lift)
                                scale(1 + spread * 2 / size.width, 1 + spread * 2 / size.height)
                            }) { drawPath(outline, colors.onSurface.copy(alpha = .014f)) }
                        }
                    }
                }
                drawContent()
                dimensions.forEach { (turn, extent) -> paperTurn(turn, extent, colors, curls[turn]) }
            }
        }.clip(shape).paperTexture(), content = content)
}

/** 四角共用一套局部坐标绘制并镜像；折痕、纸背和接触阴影随日期稳定变化。 */
private fun DrawScope.paperTurn(turn: PaperTurn, extent: Size, colors: ColorScheme, curl: CurlArt?) {
    val origin = Offset(if (turn.corner.left) 0f else size.width, if (turn.corner.top) 0f else size.height)
    translate(origin.x, origin.y) {
        scale(if (turn.corner.left) 1f else -1f, if (turn.corner.top) 1f else -1f, pivot = Offset.Zero) {
            if (turn.kind == PaperTurnKind.FOLD) foldedCorner(extent, colors)
            else curl?.let { curledCorner(it, colors) }
        }
    }
}

private fun DrawScope.foldedCorner(extent: Size, colors: ColorScheme) {
    val w = extent.width
    val h = extent.height
    val flap = Path().apply {
        moveTo(0f, h)
        lineTo(w, 0f)
        lineTo(w * .94f, h * .94f)
        close()
    }
    // 投在纸面上的阴影与纸背分开画，折起的角不再像平面贴纸。
    repeat(6) { layer ->
        val spread = (6 - layer) * .65.dp.toPx()
        translate(spread, spread) { drawPath(flap, colors.onSurface.copy(alpha = .025f)) }
    }
    val underside = Brush.linearGradient(
        0f to lerp(colors.surfaceVariant, colors.onSurface, .16f),
        .20f to colors.surfaceVariant,
        .63f to lerp(colors.surface, colors.surfaceVariant, .20f),
        1f to lerp(colors.surfaceVariant, colors.background, .30f),
        start = Offset(w * .2f, h * .2f), end = Offset(w, h))
    drawPath(flap, underside)
    drawLine(colors.onSurface.copy(alpha = .18f), Offset(0f, h), Offset(w, 0f), .7.dp.toPx())
    val edge = Path().apply { moveTo(0f, h); lineTo(w * .94f, h * .94f); lineTo(w, 0f) }
    drawPath(edge, colors.surface.copy(alpha = .88f), style = androidx.compose.ui.graphics.drawscope.Stroke(.7.dp.toPx()))
}

private data class CurlBand(val path: Path, val brush: Brush)
private data class CurlArt(val bands: List<CurlBand>, val shadow: Path, val outline: Path, val rim: Path)

/** 截面真实卷过 90 度：连续纸面 -> 卷曲脊线 -> 可见纸背，不画闭合的叶片。 */
private fun buildCurlArt(turn: PaperTurn, extent: Size, colors: ColorScheme): CurlArt {
    val geometry = PaperCurlGeometry(extent.width, extent.height)
    val sx = if (turn.corner.left) 1f else -1f
    val sy = if (turn.corner.top) 1f else -1f
    fun point(t: Float, along: Float, shadow: Boolean = false): Offset {
        val p = geometry.point(t, along)
        return if (shadow) Offset(p.x + p.z * .38f * sx, p.y + p.z * .58f * sy)
        else Offset(p.x - p.z * .12f * sx, p.y - p.z * .32f * sy)
    }
    fun color(t: Float): Color {
        val n = geometry.normal(t)
        val back = n.z < 0f
        val light = (n.z * .83f - n.x * sx * .32f - n.y * sy * .44f) * if (back) -1f else 1f
        val shade = (.17f - light * .15f).coerceIn(0f, .32f) * (t / .18f).coerceAtMost(1f)
        val paper = if (back) lerp(colors.surface, colors.surfaceVariant, .30f) else colors.surface
        return lerp(paper, colors.onSurface, shade)
    }
    val count = 48
    val bands = (0 until count).map { index ->
        // 极小重叠消除抗锯齿裂缝；平接的一端不画接缝线。
        val t0 = (index.toFloat() / count - .001f).coerceAtLeast(0f)
        val t1 = (index + 1f) / count
        val a = point(t0, 0f); val b = point(t0, 1f)
        val c = point(t1, 1f); val d = point(t1, 0f)
        val path = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
        val start = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
        val end = Offset((c.x + d.x) / 2, (c.y + d.y) / 2)
        CurlBand(path, Brush.linearGradient(listOf(color(t0), color(t1)), start, end))
    }
    fun boundary(shadow: Boolean) = Path().apply {
        val a = point(0f, 0f, shadow)
        moveTo(a.x, a.y)
        for (i in 1..count) { val p = point(i.toFloat() / count, 0f, shadow); lineTo(p.x, p.y) }
        for (i in count - 1 downTo 0) { val p = point(i.toFloat() / count, 1f, shadow); lineTo(p.x, p.y) }
    }
    // 卷过来的面会在投影中重叠，轮廓必须取各条带的并集，不能用自相交边界裁出缺口。
    val silhouette = bands.fold(Path()) { outline, band -> Path.combine(PathOperation.Union, outline, band.path) }
    val lip = Path().apply {
        val from = ((kotlin.math.PI.toFloat() / 2 / geometry.angle) * count).toInt()
        val start = point(from.toFloat() / count, 0f)
        moveTo(start.x, start.y)
        for (i in from + 1..count) { val p = point(i.toFloat() / count, 0f); lineTo(p.x, p.y) }
        for (i in count - 1 downTo from) { val p = point(i.toFloat() / count, 1f); lineTo(p.x, p.y) }
    }
    return CurlArt(bands, boundary(true).apply { close() }, silhouette, lip)
}

private fun DrawScope.curledCorner(art: CurlArt, colors: ColorScheme) {
    // 影子来自抬高的纸面在底面上的投射，不是给一片三角形加等宽描边。
    val shadowUnit = 80.dp.toPx()
    repeat(8) { layer ->
        val spread = (8 - layer) * .32.dp.toPx()
        withTransform({ scale(1f + spread / shadowUnit, 1f + spread / shadowUnit, pivot = Offset.Zero) }) {
            drawPath(art.shadow, colors.onSurface.copy(alpha = .018f))
        }
    }
    drawPath(art.outline, colors.surface)
    clipPath(art.outline) {
        // 外轮廓单独抗锯齿；曲面内部的相邻色带不重复抗锯齿，避免出现扇骨状细缝。
        val paint = Paint().apply { isAntiAlias = false }
        drawIntoCanvas { canvas ->
            art.bands.forEach { band ->
                band.brush.applyTo(size, paint, 1f)
                canvas.drawPath(band.path, paint)
            }
        }
    }
    drawPath(art.rim, colors.surface.copy(alpha = .72f), style = androidx.compose.ui.graphics.drawscope.Stroke(.45.dp.toPx()))
}

/** 固定种子的轻微纸纤维，不使用位图，不随重组随机闪烁。 */
@Composable
internal fun Modifier.paperTexture(): Modifier {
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
