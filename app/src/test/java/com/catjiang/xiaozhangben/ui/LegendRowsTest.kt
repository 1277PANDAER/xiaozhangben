package com.catjiang.xiaozhangben.ui

import org.junit.Assert.*
import org.junit.Test

class LegendRowsTest {
    private val rows = (1..7).map { LegendRow("c$it", 100L - it) }
    @Test fun `首页默认仅展示前三个分类`() { assertEquals(rows.take(3), visibleLegendRows(rows, false, "")) }
    @Test fun `展开保留全部分类顺序`() { assertEquals(rows, visibleLegendRows(rows, true, "c7")) }
    @Test fun `收起后仍保留当前选中分类`() {
        assertEquals(listOf(rows[0], rows[1], rows[6]), visibleLegendRows(rows, false, "c7"))
        assertEquals(rows.take(3), visibleLegendRows(rows, false, "missing"))
    }
    @Test fun `空数据和不足三个分类保持不变`() {
        assertTrue(visibleLegendRows(emptyList(), false, "").isEmpty())
        assertEquals(rows.take(2), visibleLegendRows(rows.take(2), false, ""))
    }
    @Test fun `两个插画背景独立而基础主题没有背景资源`() {
        assertNotEquals(themeBackdrop(UiStyle.PUPPY), themeBackdrop(UiStyle.POCKET))
        assertNotNull(themeBackdrop(UiStyle.PUPPY)); assertNull(themeBackdrop(UiStyle.DEFAULT))
    }
}
