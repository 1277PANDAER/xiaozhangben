package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 默认风格支持浅色和深色；插画与纸票风格使用各自的皮肤。 */
enum class UiStyle(val key: String, val label: String) {
    DEFAULT("default", "默认"),
    PUPPY("puppy", "线条小狗"),
    POCKET("pocket", "哆啦A梦"),
    RECEIPT("receipt", "纸间小票");

    companion object {
        fun of(key: String?): UiStyle = entries.firstOrNull { it.key == key } ?: DEFAULT
    }

    val illustrated: Boolean get() = this == PUPPY || this == POCKET

    val animatedLayers: Boolean get() = this == PUPPY
}

/** 图标外框：不同皮肤下底部导航/按钮图标的外形不同 */
enum class IconBadge { NONE, CIRCLE, RING }

data class Skin(
    val style: UiStyle,
    val cardShape: Shape,
    val cardBorder: BorderStroke?,
    val cardElevation: Dp,
    val iconBadge: IconBadge,
    val titleFamily: FontFamily,
    val navBg: Color,
    val navFg: Color,
    val navIndicator: Color,
    val chart: List<Color>
)

val LocalSkin = staticCompositionLocalOf {
    Skin(
        style = UiStyle.DEFAULT,
        cardShape = RoundedCornerShape(18.dp),
        cardBorder = null,
        cardElevation = 0.dp,
        iconBadge = IconBadge.NONE,
        titleFamily = FontFamily.Default,
        navBg = Color.White,
        navFg = Color.Black,
        navIndicator = Color.Transparent,
        chart = emptyList()
    )
}

/** 统一使用当前主题的卡片形状、边框和阴影。 */
@Composable
fun SkinCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val skin = LocalSkin.current
    Surface(
        modifier = modifier,
        shape = skin.cardShape,
        color = MaterialTheme.colorScheme.surface,
        border = skin.cardBorder,
        shadowElevation = skin.cardElevation
    ) { content() }
}

/** 图标外面套的装饰框（跟着皮肤走） */
@Composable
fun BadgedIcon(on: Boolean, modifier: Modifier = Modifier, icon: @Composable (Color) -> Unit) {
    val skin = LocalSkin.current
    val s = MaterialTheme.colorScheme
    val tint = if (on) s.primary else s.onSurfaceVariant
    when (skin.iconBadge) {
        IconBadge.NONE -> Box(modifier) { icon(tint) }
        IconBadge.CIRCLE -> Box(
            modifier.size(30.dp).clip(CircleShape)
                .background(if (on) s.primary.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) { icon(tint) }
        IconBadge.RING -> Box(
            modifier.size(28.dp).clip(CircleShape)
                .border(1.5.dp, if (on) s.primary else s.onSurfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) { icon(tint) }
    }
}
