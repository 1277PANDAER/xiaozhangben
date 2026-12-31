package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.catjiang.xiaozhangben.R
import kotlin.math.PI
import kotlin.math.sin

internal val LocalArtMotion = compositionLocalOf { true }

internal enum class Scene(val label: String, val puppy: Int, val pocket: Int) {
    SAVED("记录成功", R.drawable.ledger_puppy_saved, R.drawable.ledger_pocket_saved),
    HOME("账单", R.drawable.ledger_puppies, R.drawable.ledger_pocket),
    WRITE("记一笔", R.drawable.ledger_puppy_write, R.drawable.ledger_pocket_write),
    EDIT("修改", R.drawable.ledger_puppy_edit, R.drawable.ledger_pocket_edit),
    STATS("统计", R.drawable.ledger_puppy_stats, R.drawable.ledger_pocket_stats),
    SLEEP("暂无支出", R.drawable.ledger_puppy_sleep, R.drawable.ledger_pocket_sleep),
    MAIL("待确认", R.drawable.ledger_puppy_mail, R.drawable.ledger_pocket_mail),
    PROFILE("我的", R.drawable.ledger_puppy_hug, R.drawable.ledger_pocket_wave)
}

internal fun Scene.drawable(style: UiStyle): Int = when (style) {
    UiStyle.PUPPY -> puppy
    UiStyle.POCKET -> pocket
    UiStyle.DEFAULT, UiStyle.RECEIPT -> 0
}

@Composable
internal fun ThemeShortcut(onClick: () -> Unit, active: Boolean, scene: Scene, trigger: Any) {
    val style = LocalSkin.current.style
    if (style.illustrated) {
        LedgerArt(style, Modifier.width(112.dp).height(48.dp).clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = "外观主题，当前${style.label}" }
            .clickable(role = Role.Button, onClick = onClick), scene, animate = active, trigger = trigger)
    } else {
        TextButton(onClick = onClick) { Text("主题") }
    }
}

/** 背景图层没有点击行为或朗读内容，信息始终绘制在其上方。 */
internal fun themeBackdrop(style: UiStyle): Int? = when (style) {
    UiStyle.PUPPY -> R.drawable.ledger_puppy_ambient
    UiStyle.POCKET -> R.drawable.ledger_pocket_ambient
    UiStyle.DEFAULT, UiStyle.RECEIPT -> null
}

@Composable
internal fun ThemeWatermark(modifier: Modifier, style: UiStyle = LocalSkin.current.style) {
    val resource = themeBackdrop(style) ?: return
    Image(painterResource(resource), contentDescription = null, modifier = modifier, alpha = .10f,
        contentScale = androidx.compose.ui.layout.ContentScale.Fit, alignment = Alignment.TopEnd)
}

private fun wave(t: Float) = sin(t.coerceIn(0f, 1f) * PI).toFloat()
private fun Float.phase(start: Float, length: Float) = ((this - start) / length).coerceIn(0f, 1f)

/** 图层共用一个时钟；只在场景或操作变更时播放，不随重组、滚动或输入的每个字符重启。 */
@Composable
internal fun LedgerArt(
    style: UiStyle, modifier: Modifier, scene: Scene, animate: Boolean = true, trigger: Any = Unit
) {
    val dog = style == UiStyle.PUPPY
    if (!style.illustrated && scene != Scene.SAVED) return
    val play = LocalArtMotion.current && animate
    val clock = remember(style, scene, play, trigger) { Animatable(if (play) 0f else 1f) }
    if (play) LaunchedEffect(clock) {
        clock.animateTo(1f, tween(if (scene == Scene.SLEEP) 2100 else 1160, easing = LinearEasing))
    }
    val ink = MaterialTheme.colorScheme.primary
    val accent = if (dog) Color(0xFFFA726D) else Color(0xFFFFB324)
    val mark = remember(style) { ornament(style) }
    Box(modifier, contentAlignment = Alignment.Center) {
        // 对勾在爪子后面。所有同场景的图层按同一 viewport 居中等比缩放。
        if (scene == Scene.SAVED) Canvas(Modifier.fillMaxSize()) {
            viewport(180f, 140f) { successTick(style, ink, clock.value) }
        }
        if (!style.illustrated) return@Box
        val layer = if (!style.animatedLayers) Modifier else Modifier.graphicsLayer {
            val t = clock.value
            when (scene) {
                Scene.SAVED -> {
                    translationY = size.height * (-0.23f * (1f - t.phase(0.08f, .28f)) + .045f * wave(t.phase(.36f, .18f)))
                    rotationZ = -9f * wave(t.phase(.08f, .36f))
                }
                Scene.SLEEP -> scaleY = 1f + .05f * wave(t * 2) + .04f * wave(t * 2 - 1)
                Scene.STATS -> rotationZ = 9f * wave(t)
                Scene.WRITE, Scene.EDIT -> rotationZ = 4f * sin(4 * PI * t).toFloat() * wave(t)
                Scene.MAIL -> rotationZ = 12f * sin(5 * PI * t).toFloat() * wave(t)
                Scene.HOME -> translationY = -size.height * .08f * wave(t * 2)
                Scene.PROFILE -> {
                    scaleX = 1f + .07f * wave(t)
                    scaleY = scaleX
                }
            }
        }
        Box(Modifier.fillMaxSize().then(layer)) {
            Image(painterResource(scene.drawable(style)), null, Modifier.fillMaxSize())
            if (style == UiStyle.POCKET && scene == Scene.HOME && play) Canvas(Modifier.fillMaxSize()) {
                viewport(208f, 115f) {
                    val closed = wave(clock.value.phase(.28f, .20f))
                    if (closed > .05f) for (x in listOf(92f, 116f)) {
                        drawOval(Color.White.copy(alpha = closed), Offset(x - 8, 13f), Size(16f, 27f))
                        drawLine(Color(0xFF192534).copy(alpha = closed), Offset(x - 5, 29f), Offset(x + 5, 29f),
                            2.2f, StrokeCap.Round)
                    }
                }
            }
            if (dog && scene == Scene.HOME && play) Canvas(Modifier.fillMaxSize()) {
                viewport(196f, 92f) {
                    val t = clock.value
                    // 两只小狗轮流眨眼，眼睛坐标沿用 ledger_puppies 的局部坐标。
                    blink(64f, 41f, 4f, Color(0xFFE7C996), wave(t.phase(.18f, .19f)))
                    blink(130f, 46f, -4f, Color.White, wave(t.phase(.50f, .19f)))
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            when (scene) {
                Scene.WRITE, Scene.EDIT -> viewport(200f, 110f) { notebook(t, scene == Scene.EDIT) }
                Scene.STATS -> viewport(214f, 110f) {
                    for (i in 0..2) {
                        val h = (24f + 16f * i) * (.2f + .8f * t.phase(i * .15f, .38f))
                        val x = 150f + i * 20f
                        drawLine(if (i == 1) accent else ink, Offset(x, 88f), Offset(x, 88 - h), 13f, StrokeCap.Round)
                    }
                }
                Scene.SLEEP -> viewport(200f, 110f) {
                    for (i in 0..1) {
                        val q = t.phase(.23f * i, .72f)
                        translate(143f + 25 * i + q * 6, 44f - 16 * i - 16 * q) {
                            rotate(-8f, Offset.Zero) {
                                val r = 10f + 4 * i
                                drawPath(Path().apply { moveTo(0f, 0f); lineTo(r, 0f); lineTo(0f, r); lineTo(r, r) },
                                    ink, style = Stroke(3.7f, cap = StrokeCap.Round))
                            }
                        }
                    }
                }
                Scene.SAVED -> viewport(180f, 140f) {
                    val q = t.phase(.24f, .65f)
                    for (i in 0..5) {
                        val x = if (i % 2 == 0) 28f - 16 * q else 132f + 31 * q
                        val y = 46f + 21 * (i / 2) - q * (if (i < 2) 30 else 14)
                        stamp(mark, accent, x, y, 6 * wave(q) + if (i < 2) 5f else 0f)
                    }
                }
                Scene.HOME, Scene.PROFILE, Scene.MAIL -> {
                    val q = if (scene == Scene.MAIL) t.phase(.15f, .65f) else t
                    val inset = if (scene == Scene.PROFILE) .12f else .07f
                    stamp(mark, accent, size.width * inset, size.height * (.52f - .30f * q), size.minDimension * (.07f + .05f * wave(q)))
                    stamp(mark, accent, size.width * (1 - inset), size.height * (.71f - .22f * q), size.minDimension * (.08f + .05f * wave(q)))
                }
            }
        }
    }
}

private inline fun DrawScope.viewport(w: Float, h: Float, draw: DrawScope.() -> Unit) {
    val factor = minOf(size.width / w, size.height / h)
    translate((size.width - w * factor) / 2, (size.height - h * factor) / 2) {
        scale(factor, factor, Offset.Zero) { draw() }
    }
}

private fun DrawScope.blink(x: Float, y: Float, angle: Float, fur: Color, closed: Float) {
    if (closed <= .05f) return
    translate(x, y) {
        rotate(angle, Offset.Zero) {
            for (eye in -14..14 step 28) {
                drawCircle(fur, 3.4f, Offset(eye.toFloat(), 0f))
                val w = closed * 2.7f
                drawLine(Color(0xFF151313), Offset(eye - w, 0f), Offset(eye + w, 0f), 4.9f - closed * 2f, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.successTick(style: UiStyle, ink: Color, t: Float) {
    val dog = style == UiStyle.PUPPY
    val blue = style == UiStyle.POCKET
    val color = if (dog) Color(0xFFF87665) else if (blue) Color(0xFF009EE5) else ink
    val start = Offset(17f, 81f)
    val elbow = Offset(60f, 121f)
    val end = Offset(164f, 39f)
    val tick = Path().apply {
        moveTo(start.x, start.y)
        val first = start + (elbow - start) * t.phase(0f, .12f)
        lineTo(first.x, first.y)
        if (t > .12f) {
            val second = elbow + (end - elbow) * t.phase(.12f, .27f)
            lineTo(second.x, second.y)
        }
    }
    fun stroke(width: Float, tint: Color) {
        drawPath(tick, tint, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    if (style.illustrated) stroke(21f, if (dog) Color(0xFF492A25) else Color(0xFF133F63))
    stroke(if (style.illustrated) 14f else 18f, color)
    if (blue && t > .12f) {
        val tip = elbow + (end - elbow) * t.phase(.12f, .27f)
        drawCircle(Color(0xFFFFD432), 6.8f, tip)
    }
    if (dog) {
        drawCircle(Color.White, 3f, start + Offset(1f, 1f))
        for (i in -1..1) drawCircle(Color.White, 1.45f, start + Offset(4f * i, -3.6f))
    }
}

private fun DrawScope.notebook(t: Float, edit: Boolean) {
    val line = Color(0xFF283342)
    val progress = if (edit) t.phase(.40f, .50f) else t.phase(.08f, .78f)
    if (edit && t < .40f) {
        val x = 138f - 40f * t.phase(.02f, .36f)
        drawLine(line, Offset(98f, 94f), Offset(x, 94f), 3f, StrokeCap.Round)
        translate(x, 90f) {
            rotate(25f, Offset.Zero) {
                drawRect(line, Offset(-9f, -20f), Size(18f, 28f))
                drawRect(Color(0xFFFF938A), Offset(-6f, -17f), Size(12f, 22f))
                drawRect(Color.White, Offset(-6f, -11f), Size(12f, 8f))
            }
        }
        return
    }
    val tip = Offset(98 + progress * 40, 93f - 5 * wave(progress * 3))
    drawLine(line, Offset(98f, 94f), Offset(tip.x, 94f), 3f, StrokeCap.Round)
    translate(tip.x, tip.y) {
        rotate(30f + 9 * sin(4 * PI * progress).toFloat(), Offset.Zero) {
            drawPath(Path().apply {
                moveTo(0f, 0f); lineTo(-8f, -16f); lineTo(-8f, -70f); lineTo(8f, -70f); lineTo(8f, -16f); close()
            }, line)
            drawRect(if (edit) Color(0xFF71C8B5) else Color(0xFFFFC943), Offset(-5f, -56f), Size(10f, 38f))
            drawRect(Color(0xFFFF817A), Offset(-5f, -67f), Size(10f, 8f))
            drawPath(Path().apply { moveTo(-5f, -15f); lineTo(5f, -15f); lineTo(0f, -5f); close() }, Color(0xFFFFE1AE))
        }
    }
}

private fun DrawScope.stamp(mark: Path, tint: Color, x: Float, y: Float, radius: Float) {
    if (radius > .01f) translate(x, y) { scale(radius, radius, Offset.Zero) { drawPath(mark, tint) } }
}

private fun ornament(style: UiStyle) = Path().apply {
    if (style == UiStyle.PUPPY) {
        moveTo(0f, 1f)
        cubicTo(-2.1f, -.4f, -.8f, -1.6f, 0f, -.65f)
        cubicTo(.8f, -1.6f, 2.1f, -.4f, 0f, 1f)
    } else {
        moveTo(0f, -1.2f)
        quadraticTo(.12f, -.1f, 1f, 0f); quadraticTo(.12f, .1f, 0f, 1.2f)
        quadraticTo(-.12f, .1f, -1f, 0f); quadraticTo(-.12f, -.1f, 0f, -1.2f)
    }
    close()
}
