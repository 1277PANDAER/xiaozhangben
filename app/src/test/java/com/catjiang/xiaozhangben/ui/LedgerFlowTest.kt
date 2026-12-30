package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class LedgerFlowTest {
    private val meal = Tx(id = 1, catId = "meal", amount = 1880L, at = 11L, created = 0L)
    private val cats = mapOf("meal" to Category("meal", "吃饭", ""))

    @Test fun strictMoney() {
        assertEquals(999999999L, parseCents("9999999.99"))
        assertEquals(10L, parseCents(".1"))
        assertEquals(5L, parseCents("0.05"))
        assertEquals(1200L, parseCents("12."))
        listOf("", ".", "-1", "1.234", "1.2.3", "12345678", "12a34", "1,5", "1e6").forEach {
            assertNull(it, parseCents(it))
        }
    }
    @Test fun signedBalance() {
        assertEquals(-1234L, parseCents("-12.34", true))
        assertEquals(0L, parseCents("0", true))
        for (value in listOf("-", "-.", "--1", "-12345678", "")) assertNull(parseCents(value, true))
    }
    @Test fun exactMoneyAndNumericNotes() {
        for (term in listOf("18.8", " 18.80 ", "¥18.80", "￥18.8", "18.8元")) assertTrue(txMatchesQuery(meal, term, null))
        assertFalse(txMatchesQuery(meal, "18", null))
        assertTrue(txMatchesQuery(meal.copy(note = "18号"), "18", null))
        assertFalse(txMatchesQuery(meal.copy(note = "18号"), "¥18", null))
        assertTrue(txMatchesQuery(meal.copy(note = "美元"), "美元", null))
    }
    @Test fun periodBoundariesAndDeletedRows() {
        val rows = listOf(meal, meal.copy(at = 12), meal.copy(type = 1), meal.copy(deletedAt = 99))
        assertEquals(2, searchExpenses(rows, "吃饭", cats, null).size)
        assertEquals(listOf(meal), searchExpenses(rows, "18.8", cats, 10L until 12L))
        assertTrue(searchExpenses(rows, " ", cats, null).isEmpty())
    }
    @Test fun newestFirstWhenAmountTies() {
        val later = meal.copy(at = 12L)
        val small = meal.copy(amount = 1, at = 10L)
        val rows = listOf(meal, small, later)
        assertEquals(listOf(small, later, meal), sortedExpenses(rows, 2))
        assertEquals(listOf(later, meal, small), sortedExpenses(rows, 1))
        assertEquals(listOf(later, meal, small), sortedExpenses(rows, 0))
    }
    @Test fun heatmapUsesLocalDaysAcrossDst() {
        val zone = ZoneId.of("America/New_York")
        fun day(n: Int) = LocalDate.of(2026, 3, n).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(1, daysBack(day(9), day(8), zone))
        assertEquals(0, daysBack(day(8), day(9), zone))
        assertTrue(day(8) in expensePeriod(day(9), PeriodUnit.DAY, -daysBack(day(9), day(8), zone), zone).window)
    }
    @Test fun styleKeysRemainUnique() {
        for (style in UiStyle.entries) assertEquals(style, UiStyle.of(style.key))
        assertEquals(UiStyle.DEFAULT, UiStyle.of("unknown"))
    }
    @Test fun illustratedThemesHaveDistinctSceneLayers() {
        assertEquals(setOf(UiStyle.PUPPY, UiStyle.POCKET),
            UiStyle.entries.filter { it.illustrated }.toSet())
        assertTrue(UiStyle.PUPPY.animatedLayers)
        assertFalse(UiStyle.POCKET.animatedLayers)
        for (scene in Scene.entries) {
            val ids = listOf(UiStyle.PUPPY, UiStyle.POCKET).map { scene.drawable(it) }
            assertEquals(2, ids.toSet().size)
            assertTrue(ids.all { it != 0 })
        }
    }
    @Test fun trendsStopAtTodayAndRespectLeapYears() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun at(s: String) = LocalDate.parse(s).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = at("2026-02-03")
        val totals = mapOf(at("2026-01-30") to 32L, at("2026-02-01") to 10L, now to 4L,
            at("2026-03-02") to 64L, at("2024-02-29") to 1L)
        assertEquals(listOf(32L, 14L), expenseTrend(totals, now, 2026, null, zone).map { it.second })
        assertEquals(listOf(10L, 0L, 4L), expenseTrend(totals, now, 2026, 2, zone).map { it.second })
        assertTrue(expenseTrend(totals, now, 2026, 3, zone).isEmpty())
        assertEquals("29" to 1L, expenseTrend(totals, now, 2024, 2, zone).last())
    }
}
