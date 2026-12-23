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

/** 默认风格支持浅色和深色；插画风格使用独立的配色与图形 */
enum class UiStyle(val key: String, val label: String) {
    DEFAULT("default", "默认"),
    FLAT("flat", "扁平插画"),
    FRESH("fresh", "清新"),
    RETRO("retro", "复古"),
    PUPPY("puppy", "线条小狗"),
    POCKET("pocket", "哆啦A梦");

    companion object {
        fun of(key: String?): UiStyle = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/** 图标外框：不同皮肤下底部导航/按钮图标的外形不同 */
enum class IconBadge { NONE, SQUARE, CIRCLE, RING }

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

/** 按当前皮肤画卡片：扁平=描边+硬阴影，清新=大圆角轻阴影，复古=细描边方角 */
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
        IconBadge.SQUARE -> Box(
            modifier.size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (on) s.primary else Color.Transparent)
                .border(1.6.dp, if (on) s.primary else s.onSurfaceVariant, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) { icon(if (on) Color.White else tint) }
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
