package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ExpensePeriodTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private fun day(date: String) = LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun yesterdayAcrossNewYear() {
        val p = expensePeriod(day("2026-01-01"), PeriodUnit.DAY, -1, zone)
        assertEquals("2025年12月31日", p.label)
        assertEquals(day("2025-12-31") until day("2026-01-01"), p.window)
    }

    @Test fun monthEndAndLeapDay() {
        val now = day("2024-03-31")
        assertEquals(day("2024-02-01") until day("2024-03-01"), expensePeriod(now, PeriodUnit.MONTH, -1, zone).window)
        assertEquals("2023年12月", expensePeriod(now, PeriodUnit.MONTH, -3, zone).label)
    }

    @Test fun lastYearAndNoFuturePeriod() {
        val now = day("2025-01-02")
        assertEquals(day("2024-01-01") until day("2025-01-01"), expensePeriod(now, PeriodUnit.YEAR, -1, zone).window)
        for (unit in PeriodUnit.entries) {
            val current = expensePeriod(now, unit, 0, zone)
            assertEquals(day("2025-01-03") - 1, current.window.last)
            assertEquals(current, expensePeriod(now, unit, 1, zone))
        }
        assertEquals("2025年12月", expensePeriod(day("2025-12-15"), PeriodUnit.MONTH, 1, zone).label)
    }

    @Test fun daylightSavingIsCalendarBased() {
        val ny = ZoneId.of("America/New_York")
        val p = expensePeriod(day("2026-03-10"), PeriodUnit.DAY, -1, ny)
        assertEquals(23 * 3600000L, p.window.last + 1 - p.window.first)
    }

    @Test fun sumOnlyWithinWindowAndOnlyExpenses() {
        fun tx(id: String, at: Long, cents: Long, type: Int = 0) =
            Tx(catId = id, at = at, amount = cents, type = type, created = 0L, note = "")
        val all = listOf(tx("a", 0, 499), tx("a", 1, 15), tx("b", 2, 200), tx("a", 3, 186),
            tx("b", 1, 999, 1), tx("c", 4, 42))
        val summary = summarizeExpenses(all, 1L..3L)
        assertEquals(401L, summary.total)
        assertEquals(3, summary.expenses.size)
        assertEquals(listOf(LegendRow("a", 201), LegendRow("b", 200)), summary.rows)
        assertTrue(summarizeExpenses(all, 6L..9L).rows.isEmpty())
    }

    @Test fun densePieLabelsStayOutsideRing() {
        val anchors = listOf(-90f, -89f, -88f, -2f, 2f, 85f, 89f, 90f)
        val ys = labelPositions(anchors, 14f)
        assertTrue(ys.zip(anchors).all { (y, origin) -> if (origin < 0f) y <= origin else y >= origin })
        assertTrue(ys.zipWithNext().all { (a, b) -> b - a >= 14f })
        assertEquals(listOf(50f), labelPositions(listOf(50f), 14f))
    }

    @Test fun swipeDirectionAlwaysMatchesFinger() {
        // 从左往右扫（delta>0）查看更晚/当前周期，最多停在 0；从右往左扫回看更早历史。
        assertEquals(0, periodShiftAfterSwipe(0, -1f))
        assertEquals(-1, periodShiftAfterSwipe(0, 1f))
        assertEquals(0, periodShiftAfterSwipe(-1, -1f))
        assertEquals(-2, periodShiftAfterSwipe(-1, 1f))
    }

    @Test fun ringSplitsCrowdedSide() {
        assertEquals(0, ringStart(listOf(360f)))
        assertEquals(0, ringStart(listOf(180f, 180f)))
        val sweeps = listOf(160f, 80f, 60f, 20f, 15f, 10f, 10f, 5f)
        val start = ringStart(sweeps)
        var angle = 0f
        val right = sweeps.indices.count { i ->
            val sweep = sweeps[(i + start) % sweeps.size]
            val isRight = angle + sweep / 2 < 180f
            angle += sweep
            isRight
        }
        assertEquals(sweeps.size / 2, right)
    }
}
