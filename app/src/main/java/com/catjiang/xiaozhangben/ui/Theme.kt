package com.catjiang.xiaozhangben.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Shapes

private val InkBlack = Color(0xFF22263A)
private val RetroInk = Color(0xFF2E2A25)
private val RetroPaper = Color(0xFFF2E7D0)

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

@Composable
fun XzbTheme(
    mode: String,
    accent: String,
    style: String = "default",
    content: @Composable () -> Unit
) {
    val dark = mode == "dark"
    val a = accentColor(accent)
    val ui = UiStyle.of(style)

    val scheme: ColorScheme
    val skin: Skin
    when (ui) {
        UiStyle.FLAT -> {
            scheme = lightColorScheme(
                primary = Color(0xFFFF6B57), onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE1D9), onPrimaryContainer = InkBlack,
                background = Color(0xFFFFF7EC), onBackground = InkBlack,
                surface = Color(0xFFFFEEDF), onSurface = InkBlack,
                surfaceVariant = Color(0xFFFFE2CB), onSurfaceVariant = Color(0xFF6B7086),
                outline = Color(0xFFEDE1CE), outlineVariant = Color(0xFFEDE1CE),
                error = RedExpense
            )
            skin = Skin(ui, RoundedCornerShape(18.dp), BorderStroke(2.dp, InkBlack), 0.dp,
                IconBadge.SQUARE, FontFamily.Default, Color.White, InkBlack, Color(0x22FF6B57),
                listOf(Color(0xFFFF6B57), Color(0xFF2FB9A8), Color(0xFFFFC24B), Color(0xFF7C6BFF), Color(0xFF6FA8FF), Color(0xFFFF8FA3)))
        }
        UiStyle.FRESH -> {
            scheme = lightColorScheme(
                primary = Color(0xFF57C2AE), onPrimary = Color.White,
                primaryContainer = Color(0xFFDDF3EE), onPrimaryContainer = Color(0xFF2F8F7C),
                background = Color(0xFFF3FBF8), onBackground = Color(0xFF2F3E46),
                surface = Color(0xFFECF8F4), onSurface = Color(0xFF2F3E46),
                surfaceVariant = Color(0xFFE1F3EE), onSurfaceVariant = Color(0xFF7F949B),
                outline = Color(0xFFE7F1EE), outlineVariant = Color(0xFFE7F1EE),
                error = Color(0xFFE2646A)
            )
            skin = Skin(ui, RoundedCornerShape(24.dp), null, 2.dp,
                IconBadge.CIRCLE, FontFamily.Default, Color.White, Color(0xFF2F3E46), Color(0x2257C2AE),
                listOf(Color(0xFF7FD1C1), Color(0xFFA8C8FF), Color(0xFFFFD9C0), Color(0xFFC9B8F5), Color(0xFFFFE9A8), Color(0xFFB7E4C7)))
        }
        UiStyle.RETRO -> {
            scheme = lightColorScheme(
                primary = Color(0xFFB5533C), onPrimary = RetroPaper,
                primaryContainer = Color(0xFFEBD9BC), onPrimaryContainer = RetroInk,
                background = RetroPaper, onBackground = RetroInk,
                surface = Color(0xFFFCF5E6), onSurface = RetroInk,
                surfaceVariant = Color(0xFFEDDFC2), onSurfaceVariant = Color(0xFF6B6252),
                outline = Color(0xFFDCCBA8), outlineVariant = Color(0xFFDCCBA8),
                error = Color(0xFFB5533C)
            )
            skin = Skin(ui, RoundedCornerShape(6.dp), BorderStroke(1.5.dp, RetroInk), 0.dp,
                IconBadge.RING, FontFamily.Serif, RetroInk, RetroPaper, Color(0x33D9A441),
                listOf(Color(0xFFB5533C), Color(0xFF6B7A4F), Color(0xFFD9A441), Color(0xFF4F7C74), Color(0xFFA98A6B), Color(0xFF8C6A4A)))
        }
        else -> {
            scheme = if (dark) darkColorScheme(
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
                background = Color(0xFFF2F3F7), onBackground = Color(0xFF17181A),
                surface = Color.White, onSurface = Color(0xFF17181A),
                surfaceVariant = Color(0xFFF5F6F9), onSurfaceVariant = Color(0xFF7A7F8A),
                outline = Color(0xFFECEDF0), outlineVariant = Color(0xFFECEDF0),
                error = RedExpense
            )
            skin = Skin(ui, RoundedCornerShape(18.dp), null, 0.dp,
                IconBadge.NONE, FontFamily.Default, scheme.surface, scheme.onSurface, a.copy(alpha = 0.14f),
                listOf(Color(0xFF4C6FFF), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6),
                       Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFF97316), Color(0xFF84CC16)))
        }
    }

    val shapes = when (ui) {
        UiStyle.RETRO -> Shapes(
            extraSmall = RoundedCornerShape(3.dp), small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(6.dp), large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(10.dp)
        )
        UiStyle.FRESH -> Shapes(
            extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
        else -> Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(24.dp)
        )
    }

    CompositionLocalProvider(LocalSkin provides skin) {
        MaterialTheme(colorScheme = scheme, shapes = shapes, content = content)
    }
}
