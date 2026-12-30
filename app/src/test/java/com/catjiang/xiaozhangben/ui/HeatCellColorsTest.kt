package com.catjiang.xiaozhangben.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class HeatCellColorsTest {
    private val colors = lightColorScheme(primary = Color(0xFF3478C6))

    @Test fun `同一金额反复读取颜色一致且不受日期点击状态影响`() {
        val before = expenseHeatCellColors(2500, 10000, false, colors)
        repeat(5) {
            expenseHeatCellColors(9000, 10000, false, colors)
            assertEquals(before, expenseHeatCellColors(2500, 10000, false, colors))
        }
        assertNotEquals(colors.primary, before.background)
    }

    @Test fun `金额增加时色阶加深并保留原有上下界`() {
        val low = expenseHeatCellColors(1, 10000, false, colors)
        val medium = expenseHeatCellColors(5000, 10000, false, colors)
        val high = expenseHeatCellColors(10000, 10000, false, colors)
        assertTrue(low.background.alpha < medium.background.alpha)
        assertTrue(medium.background.alpha < high.background.alpha)
        assertEquals(0.16f, low.background.alpha, 0.005f)
        assertEquals(0.92f, high.background.alpha, 0.005f)
        assertEquals(Color.White, high.foreground)
    }

    @Test fun `无支出日期保持空白色阶`() {
        assertEquals(HeatCellColors(colors.surfaceVariant.copy(alpha = 0.55f), colors.onSurface),
            expenseHeatCellColors(0, 10000, false, colors))
    }

    @Test fun `未来日期保持禁用色阶`() {
        val expected = HeatCellColors(colors.surfaceVariant.copy(alpha = 0.25f), colors.onSurfaceVariant.copy(alpha = 0.3f))
        assertEquals(expected, expenseHeatCellColors(0, 10000, true, colors))
        assertEquals(expected, expenseHeatCellColors(10000, 10000, true, colors))
    }

    @Test fun `深色主题使用当前主题色且极值不溢出`() {
        val dark = darkColorScheme(primary = Color(0xFF79A9EB))
        assertEquals(dark.primary.copy(alpha = 0.92f), expenseHeatCellColors(Long.MAX_VALUE, 0, false, dark).background)
        assertEquals(expenseHeatCellColors(0, 1, false, dark), expenseHeatCellColors(-1, 1, false, dark))
    }
}
