package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/**
 * M3 的 surfaceContainer* 系列是 v1.2 之后新增的角色，lightColorScheme/darkColorScheme 默认会填成
 * Material 的紫色调。项目只覆盖了 surface/surfaceVariant，导致 DropdownMenu、AlertDialog、
 * DatePicker 这些内部用 surfaceContainer 的组件在四套皮肤下都会露出淡紫色。
 * 这里按「卡片色 / 页面背景」推导，保证所有弹层都跟着皮肤走。
 */
fun ColorScheme.withSkinContainers(): ColorScheme = copy(
    surfaceContainerLowest = surface,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = surfaceVariant
)

fun accentColor(name: String): Color = when (name) {
    "green" -> Color(0xFF10B981)
    "purple" -> Color(0xFF8B5CF6)
    "orange" -> Color(0xFFF59E0B)
    "pink" -> Color(0xFFEC4899)
    else -> Color(0xFF4C6FFF)
}

val accentChoices = listOf("blue" to "蓝", "green" to "绿", "purple" to "紫", "orange" to "橙", "pink" to "粉")

val RedExpense = Color(0xFFE5484D)
val RedExpenseDark = Color(0xFFFF6B6B)
val SuccessGreen = Color(0xFF14A37F)
val WarningAmber = Color(0xFFD98A1C)

@Composable
fun XzbTheme(
    mode: String,
    accent: String,
    style: String = "default",
    content: @Composable () -> Unit
) {
    val ui = UiStyle.of(style)

    val scheme: ColorScheme
    val skin: Skin
    when (ui) {
        UiStyle.PUPPY, UiStyle.POCKET -> {
            val warm = ui == UiStyle.PUPPY
            val ink = if (warm) Color(0xFF402F29) else Color(0xFF163956)
            val primary = if (warm) Color(0xFFA84C2A) else Color(0xFF006DAC)
            val paper = if (warm) Color(0xFFFFF5E8) else Color(0xFFE8F6FF)
            val panel = if (warm) Color(0xFFFFFDFA) else Color.White
            val muted = if (warm) Color(0xFF786256) else Color(0xFF506C84)
            val soft = if (warm) Color(0xFFFAEBD9) else Color(0xFFE1F1FD)
            val edge = if (warm) Color(0xFFEAD4BD) else Color(0xFFC6E5F9)
            scheme = lightColorScheme(
                primary = primary, onPrimary = Color.White, primaryContainer = soft, onPrimaryContainer = ink,
                secondary = primary, secondaryContainer = soft, onSecondaryContainer = ink,
                background = paper, onBackground = ink, surface = panel, onSurface = ink,
                surfaceVariant = soft, onSurfaceVariant = muted, outline = edge, outlineVariant = edge,
                error = if (warm) Color(0xFFBD4334) else Color(0xFFC73743)
            )
            skin = Skin(ui, RoundedCornerShape(if (warm) 18.dp else 24.dp), BorderStroke(1.dp, edge), 0.dp,
                if (warm) IconBadge.RING else IconBadge.CIRCLE, FontFamily.Default, panel, ink, soft,
                if (warm) listOf(primary, Color(0xFF619889), Color(0xFFE5A143), Color(0xFFE28175),
                    Color(0xFF9785B3), Color(0xFF698CA8), Color(0xFFBA8862), Color(0xFF90A660))
                else listOf(primary, Color(0xFFFAAB23), Color(0xFFEF6365), Color(0xFF30AAAC),
                    Color(0xFF8294D5), Color(0xFF4CB4EC), Color(0xFFAB77AD), Color(0xFF70B473)))
        }
        UiStyle.RECEIPT -> {
            // 纸、墨、印泥共用 M3 角色，弹层、图表、表单也随新主题走色。
            val ink = Color(0xFF4C4436)
            val muted = Color(0xFF847762)
            val paper = Color(0xFFFAF2DD)
            val desk = Color(0xFFE7DFCE)
            val edge = Color(0xFFD8CCB3)
            val stamp = Color(0xFFAF4338)
            val soft = Color(0xFFEFE4CB)
            scheme = lightColorScheme(
                primary = stamp, onPrimary = Color.White,
                primaryContainer = soft, onPrimaryContainer = ink,
                secondary = muted, onSecondary = Color.White,
                secondaryContainer = soft, onSecondaryContainer = ink,
                background = desk, onBackground = ink, surface = paper, onSurface = ink,
                surfaceVariant = soft, onSurfaceVariant = muted, outline = edge, outlineVariant = edge,
                error = stamp, onError = Color.White
            )
            skin = Skin(ui, RoundedCornerShape(8.dp), BorderStroke(1.dp, edge), 1.dp,
                IconBadge.NONE, FontFamily.Serif, paper, ink, soft,
                listOf(stamp, Color(0xFF7C8B68), Color(0xFFBF9456), Color(0xFF8B778B),
                    Color(0xFF698888), Color(0xFFBD8470), Color(0xFF9E9169), Color(0xFF7F87A0)))
        }
        UiStyle.DEFAULT -> {
            val a = accentColor(accent)
            scheme = if (mode == "dark") darkColorScheme(
                primary = a, onPrimary = Color.White,
                primaryContainer = a.copy(alpha = 0.22f), onPrimaryContainer = Color.White,
                background = Color(0xFF0F1115), onBackground = Color(0xFFECEDEF),
                surface = Color(0xFF1B1E24), onSurface = Color(0xFFECEDEF),
                surfaceVariant = Color(0xFF23272F), onSurfaceVariant = Color(0xFF98A0AC),
                outline = Color(0xFF2A2F38), outlineVariant = Color(0xFF2A2F38),
                error = RedExpenseDark
            ) else lightColorScheme(
                primary = a, onPrimary = Color.White,
                primaryContainer = a.copy(alpha = 0.14f), onPrimaryContainer = a,
                background = Color(0xFFF5F6FA), onBackground = Color(0xFF14171F),
                surface = Color.White, onSurface = Color(0xFF14171F),
                surfaceVariant = Color(0xFFF2F4F8), onSurfaceVariant = Color(0xFF7C8494),
                outline = Color(0xFFE9ECF2), outlineVariant = Color(0xFFE9ECF2),
                error = RedExpense
            )
            skin = Skin(ui, RoundedCornerShape(22.dp), BorderStroke(1.dp, scheme.outline), 1.dp,
                IconBadge.NONE, FontFamily.Default, scheme.surface, scheme.onSurface, a.copy(alpha = 0.12f),
                listOf(Color(0xFF4C6FFF), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6),
                       Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFF97316), Color(0xFF84CC16)))
        }
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )

    val themedScheme = scheme.withSkinContainers()
    CompositionLocalProvider(LocalSkin provides skin) {
        MaterialTheme(colorScheme = themedScheme, shapes = shapes, content = content)
    }
}
