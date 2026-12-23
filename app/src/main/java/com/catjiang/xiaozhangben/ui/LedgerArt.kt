package com.catjiang.xiaozhangben.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.catjiang.xiaozhangben.R
import kotlin.math.sin

internal val LocalArtMotion = compositionLocalOf { true }

@Composable
internal fun ThemeShortcut(onClick: () -> Unit, active: Boolean, pulse: Int) {
    val style = LocalSkin.current.style
    if (style == UiStyle.PUPPY || style == UiStyle.POCKET) {
        LedgerArt(style, Modifier.width(112.dp).height(48.dp).clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = "外观主题，当前${style.label}" }
            .clickable(role = Role.Button, onClick = onClick), animate = active, pulse = pulse)
    } else {
        TextButton(onClick = onClick) { Text("主题") }
    }
}

/** 小图趴在页边，大图用于主题预览和空状态。只在入场、保存成功时播放一次。 */
@Composable
internal fun LedgerArt(
    style: UiStyle, modifier: Modifier, full: Boolean = false, animate: Boolean = true, pulse: Int = 0
) {
    val image = when (style) {
        UiStyle.PUPPY -> if (full) R.drawable.ledger_puppy_hug else R.drawable.ledger_puppies
        UiStyle.POCKET -> if (full) R.drawable.ledger_pocket_wave else R.drawable.ledger_pocket
        else -> return
    }
    val puppy = style == UiStyle.PUPPY
    val play = LocalArtMotion.current && animate
    val time = remember(image, play, pulse) { Animatable(if (play) 0f else 1f) }
    if (play) LaunchedEffect(time) { time.animateTo(1f, tween(940, easing = LinearEasing)) }
    val mark = remember(puppy) {
        Path().apply {
            if (puppy) {
                moveTo(0f, 1f)
                cubicTo(-2.1f, -0.4f, -0.8f, -1.6f, 0f, -0.65f)
                cubicTo(0.8f, -1.6f, 2.1f, -0.4f, 0f, 1f)
            } else {
                moveTo(0f, -1.2f)
                quadraticTo(0.12f, -0.1f, 1f, 0f)
                quadraticTo(0.12f, 0.1f, 0f, 1.2f)
                quadraticTo(-0.12f, 0.1f, -1f, 0f)
                quadraticTo(-0.12f, -0.1f, 0f, -1.2f)
            }
            close()
        }
    }
    Box(modifier) {
        val layer = if (puppy) Modifier.graphicsLayer {
            val t = time.value
            translationY = -size.height * 0.075f * sin((t * 2f).coerceAtMost(1f) * Math.PI).toFloat()
        } else Modifier
        Image(painterResource(image), contentDescription = null, modifier = Modifier.fillMaxSize().then(layer))
        Canvas(Modifier.fillMaxSize()) {
            val tint = if (puppy) Color(0xFFFA726D) else Color(0xFFFFB324)
            val t = time.value
            // 装饰与插画分层，避开眼睛和金额，结束后保留两个小图案。
            fun stamp(x: Float, y: Float, r: Float, delay: Float) {
                val progress = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
                val wave = sin(progress * Math.PI).toFloat()
                val radius = size.minDimension * r * (1f + wave * 0.70f)
                translate(size.width * x, size.height * (y + (1f - progress) * 0.32f)) {
                    scale(radius, radius, androidx.compose.ui.geometry.Offset.Zero) { drawPath(mark, tint) }
                }
            }
            if (play && t < 1f) {
                val wave = sin(t * Math.PI).toFloat()
                val radius = size.minDimension * wave * 0.065f
                if (radius > 0f) {
                    for (side in -1..1 step 2) {
                        val x = size.width * (0.5f + side * (0.28f + t * 0.16f))
                        translate(x, size.height * (0.62f - 0.53f * t)) {
                            scale(radius, radius, androidx.compose.ui.geometry.Offset.Zero) {
                                drawPath(mark, tint, alpha = wave)
                            }
                        }
                    }
                }
            }
            stamp(if (full) 0.12f else 0.07f, 0.22f, 0.063f, 0f)
            stamp(if (full) 0.89f else 0.94f, 0.56f, 0.074f, 0.18f)
        }
    }
}
