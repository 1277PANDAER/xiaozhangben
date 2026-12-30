package com.catjiang.xiaozhangben.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

internal data class HeatCellColors(val background: Color, val foreground: Color)

/** 日期交互不参与着色，色阶仅由当天支出和当月最大支出决定。 */
internal fun expenseHeatCellColors(amount: Long, maxAmount: Long, future: Boolean, colors: ColorScheme): HeatCellColors {
    if (future) return HeatCellColors(
        colors.surfaceVariant.copy(alpha = 0.25f), colors.onSurfaceVariant.copy(alpha = 0.3f)
    )
    if (amount <= 0L) return HeatCellColors(colors.surfaceVariant.copy(alpha = 0.55f), colors.onSurface)
    val ratio = (amount.toDouble() / maxAmount.coerceAtLeast(1L).toDouble()).coerceIn(0.0, 1.0).toFloat()
    return HeatCellColors(
        colors.primary.copy(alpha = (0.16f + ratio * 0.78f).coerceIn(0.16f, 0.92f)),
        if (ratio > 0.5f) Color.White else colors.onSurface
    )
}
