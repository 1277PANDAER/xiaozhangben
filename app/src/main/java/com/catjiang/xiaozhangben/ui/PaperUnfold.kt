package com.catjiang.xiaozhangben.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import kotlin.math.*
import kotlinx.coroutines.CompletableDeferred

/**
 * 只在弹出时记录一帧纸票，按三维三角面展开纸团。结束后立即回到原生 Compose 内容，
 * 明细滚动、读屏和点击仍由原控件处理，不用常驻位图或对整张纸做 scale 动画。
 */
@Composable
internal fun rememberPaperUnfold(seed: Int, opening: Animatable<Float, AnimationVector1D>): Modifier {
    val colors = MaterialTheme.colorScheme
    val layer = rememberGraphicsLayer()
    // 不以“是否已画”作为 LaunchedEffect 的可变 key，避免首帧与重组竞态而截图两次。
    val recorded = remember(seed) { CompletableDeferred<Unit>() }
    var bitmap by remember(seed) { mutableStateOf<Bitmap?>(null) }
    val renderer = remember(seed, colors.surface, colors.onSurface) { PaperUnfoldRenderer(seed, colors.surface.toArgb(), colors.onSurface.toArgb()) }
    LaunchedEffect(seed) {
        recorded.await()
        withFrameNanos { }
        try {
            bitmap = layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        } catch (_: IllegalStateException) {
            // 极少数不支持离屏截图的渲染环境直接展示原控件，不影响查看账单。
            opening.snapTo(1f)
            return@LaunchedEffect
        }
        opening.animateTo(1f, tween(1120, easing = LinearEasing))
        bitmap = null
    }
    return Modifier.drawWithContent {
        if (opening.value >= 1f) {
            drawContent()
        } else {
            if (!recorded.isCompleted) {
                layer.record { this@drawWithContent.drawContent() }
                recorded.complete(Unit)
            }
            // 截图就绪前先显示无字纸团，不让首次打开留下空白等待。
            renderer.draw(this, bitmap, opening.value)
        }
    }
}

private class PaperUnfoldRenderer(seed: Int, private val paper: Int, private val ink: Int) {
    private val geometry = PaperUnfoldGeometry(seed)
    private val frontPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val backPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val transform = Matrix()
    private val xy = FloatArray(6)
    private val uv = FloatArray(6)
    private val trianglePath = android.graphics.Path()

    fun draw(scope: DrawScope, bitmap: Bitmap?, progress: Float) = with(scope) {
        val points = geometry.points(progress, size.width, size.height)
        val camera = max(size.width, size.height) * 3.8f
        val projected = points.map { point ->
            val perspective = camera / (camera - point.z)
            (size.width * .5f + (point.x - size.width * .5f) * perspective + point.z * .06f) to
                (size.height * .47f + (point.y - size.height * .47f) * perspective - point.z * .24f)
        }
        val ordered = geometry.triangles.sortedBy { (points[it.a].z + points[it.b].z + points[it.c].z) / 3f }
        drawIntoCanvas { composeCanvas ->
            val canvas = composeCanvas.nativeCanvas
            for (face in ordered) {
                val indices = intArrayOf(face.a, face.b, face.c)
                indices.forEachIndexed { index, vertex ->
                    xy[index * 2] = projected[vertex].first
                    xy[index * 2 + 1] = projected[vertex].second
                    uv[index * 2] = geometry.vertices[vertex].u * (bitmap?.width ?: 0)
                    uv[index * 2 + 1] = geometry.vertices[vertex].v * (bitmap?.height ?: 0)
                }
                val a = points[face.a]; val b = points[face.b]; val c = points[face.c]
                val ax = b.x - a.x; val ay = b.y - a.y; val az = b.z - a.z
                val bx = c.x - a.x; val by = c.y - a.y; val bz = c.z - a.z
                val nx = ay * bz - az * by
                val ny = az * bx - ax * bz
                val nz = ax * by - ay * bx
                val length = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(.001f)
                val back = nz < 0f
                val light = (nx * -.32f + ny * -.44f + nz * .84f) / length * if (back) -1f else 1f
                val darkness = ((.84f - light) * .46f).coerceIn(0f, .46f) * (1f - progress.pow(5))
                if (back || bitmap == null) {
                    backPaint.color = paper
                    canvas.drawVertices(Canvas.VertexMode.TRIANGLES, 6, xy, 0, null, 0, null, 0, null, 0, 0, backPaint)
                } else {
                    trianglePath.rewind()
                    trianglePath.moveTo(xy[0], xy[1]); trianglePath.lineTo(xy[2], xy[3]); trianglePath.lineTo(xy[4], xy[5]); trianglePath.close()
                    transform.setPolyToPoly(uv, 0, xy, 0, 3)
                    val saved = canvas.save()
                    canvas.clipPath(trianglePath)
                    canvas.concat(transform)
                    canvas.drawBitmap(bitmap, 0f, 0f, frontPaint)
                    canvas.restoreToCount(saved)
                }
                if (darkness > .002f) {
                    trianglePath.rewind()
                    trianglePath.moveTo(xy[0], xy[1]); trianglePath.lineTo(xy[2], xy[3]); trianglePath.lineTo(xy[4], xy[5]); trianglePath.close()
                    shadePaint.color = (ink and 0x00ffffff) or ((darkness * 255).roundToInt() shl 24)
                    canvas.drawPath(trianglePath, shadePaint)
                }
            }
        }
    }
}
