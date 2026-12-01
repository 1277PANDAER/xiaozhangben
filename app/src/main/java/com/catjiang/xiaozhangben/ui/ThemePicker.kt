package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class ThemeOption(
    val style: String,
    val mode: String,
    val label: String,
    val bg: Color,
    val card: Color,
    val accent: Color
)

private val themeOptions = listOf(
    ThemeOption("default", "light", "默认 · 浅色", Color(0xFFF2F3F7), Color.White, Color(0xFF4C6FFF)),
    ThemeOption("default", "dark", "默认 · 深色", Color(0xFF0F1115), Color(0xFF1B1E24), Color(0xFF6E8BFF)),
    ThemeOption("flat", "light", "扁平插画", Color(0xFFFFF7EC), Color(0xFFFFEEDF), Color(0xFFFF6B57)),
    ThemeOption("fresh", "light", "清新", Color(0xFFF3FBF8), Color(0xFFECF8F4), Color(0xFF57C2AE)),
    ThemeOption("retro", "light", "复古", Color(0xFFF2E7D0), Color(0xFFFCF5E6), Color(0xFFB5533C))
)

private const val PAGES = 1000

/**
 * 长按唤出的主题浮层：两横排直接浮在模糊背景上，无外框。
 * 第一排是 3D 柱体（圆周滚动）的主题卡。
 * 手势：**全屏任意位置左右滑都能翻页**；点卡片以外的空白关闭。
 */
@Composable
fun ThemePickerOverlay(
    style: String,
    mode: String,
    onPickStyle: (style: String, mode: String) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIndex = themeOptions.indexOfFirst { it.style == style && (it.style != "default" || it.mode == mode) }
        .coerceAtLeast(0)
    val screenW = LocalConfiguration.current.screenWidthDp.dp
    val cardW = screenW * 0.44f
    val pagerState = rememberPagerState(initialPage = PAGES / 2 + selectedIndex) { PAGES }
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val thresholdPx = with(dens) { 48.dp.toPx() }
    val bandHalf = with(dens) { 130.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.30f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dx = 0f
                    var dy = 0f
                    var released = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        dx += c.positionChange().x
                        dy += c.positionChange().y
                        if (!c.pressed) { released = true; break }
                    }
                    val midY = size.height / 2f
                    val inBand = down.position.y > midY - bandHalf && down.position.y < midY + bandHalf
                    if (released && abs(dx) < thresholdPx && abs(dy) < thresholdPx) {
                        if (!inBand) onDismiss()
                    } else if (!inBand) {
                        // 卡片区外：由这里负责翻页
                        if (dx <= -thresholdPx) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else if (dx >= thresholdPx) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    }
                }
            }
    ) {
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "主 题",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(bottom = 10.dp)
            )

            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = screenW * 0.28f),
                pageSpacing = 0.dp,
                modifier = Modifier.fillMaxWidth().height(210.dp)
            ) { page ->
                val opt = themeOptions[page % themeOptions.size]
                val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val dist = abs(offset)
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = offset * 58f
                            cameraDistance = 14f * density
                            transformOrigin = TransformOrigin.Center
                            val s = (1.32f - dist * 0.64f).coerceIn(0.42f, 1.32f)
                            scaleX = s
                            scaleY = s
                            alpha = (1f - dist * 0.40f).coerceIn(0.12f, 1f)
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (page == pagerState.currentPage) {
                                onPickStyle(opt.style, opt.mode)
                            } else {
                                scope.launch { pagerState.animateScrollToPage(page) }
                                onPickStyle(opt.style, opt.mode)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ThemeCard(opt, cardW, selected = opt.style == style && (opt.style != "default" || opt.mode == mode))
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "左右滑动切换 · 点空白处完成",
                fontSize = 10.sp, color = Color.White.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun ThemeCard(opt: ThemeOption, width: androidx.compose.ui.unit.Dp, selected: Boolean) {
    Column(
        Modifier
            .width(width)
            .clip(RoundedCornerShape(20.dp))
            .background(opt.bg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) opt.accent else Color(0x33000000),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(opt.card)
                    .border(1.dp, Color(0x1A000000), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(opt.accent.copy(alpha = 0.9f)))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Box(Modifier.width(46.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(opt.accent.copy(alpha = 0.5f)))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(30.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33000000)))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            opt.label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (opt.bg.luminance() < 0.4f) Color(0xFFECEDEF) else Color(0xFF1B1E24)
        )
        if (selected) {
            Spacer(Modifier.height(2.dp))
            Text("当前", fontSize = 11.sp, color = opt.accent)
        }
    }
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
