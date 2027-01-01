package com.catjiang.xiaozhangben.ui

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ExpenseHeatMonthTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private fun day(value: String, zone: ZoneId = this.zone) =
        LocalDate.parse(value).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun totalIsTheSumOfVisibleMonthCellsNotOtherMonthsOrYears() {
        val totals = mapOf(day("2026-12-01") to 1234L, day("2026-12-31") to 1L,
            day("2026-11-30") to 500_000L, day("2025-12-31") to 600_000L)
        val month = expenseHeatMonth(totals, day("2026-12-31"), 36, zone)
        assertEquals("2026年12月", month.label)
        assertEquals(1235L, month.totalCents)
        assertEquals(31, month.days.size)
        assertEquals(1, month.firstOffset)
        assertEquals(month.days.sumOf { totals[it] ?: 0L }, month.totalCents)
    }

    @Test fun flippingFromJanuaryToDecemberUpdatesTitleAndTotalAcrossYears() {
        val totals = mapOf(day("2027-01-01") to 7L, day("2026-12-31") to 99L)
        val today = day("2027-01-01")
        assertEquals(7L, expenseHeatMonth(totals, today, 36, zone).totalCents)
        val previous = expenseHeatMonth(totals, today, 35, zone)
        assertEquals("2026年12月", previous.label)
        assertEquals(99L, previous.totalCents)
    }

    @Test fun futureDaysInCurrentMonthDoNotInflateTotal() {
        val totals = mapOf(day("2027-01-01") to 11L, day("2027-01-02") to 15L,
            day("2027-01-03") to 999_999L)
        val month = expenseHeatMonth(totals, day("2027-01-02"), 36, zone)
        assertEquals(26L, month.totalCents)
        assertEquals(31, month.days.size)
    }

    @Test fun emptyMonthStillDisplaysItsOwnCalendarAndZeroTotal() {
        val month = expenseHeatMonth(emptyMap(), day("2026-03-01"), 35, zone)
        assertEquals("2026年2月", month.label)
        assertEquals(28, month.days.size)
        assertEquals(0L, month.totalCents)
    }

    @Test fun leapDayBelongsToFebruaryAndUsesExactLongCents() {
        val totals = mapOf(day("2024-02-01") to 3_000_000_001L, day("2024-02-29") to 12L,
            day("2024-03-01") to 99L)
        val month = expenseHeatMonth(totals, day("2024-03-31"), 35, zone)
        assertEquals(29, month.days.size)
        assertEquals(day("2024-02-29"), month.days.last())
        assertEquals(3_000_000_013L, month.totalCents)
    }

    @Test fun daylightSavingMonthUsesLocalMidnightsNotFixedDayDurations() {
        val ny = ZoneId.of("America/New_York")
        val totals = mapOf(day("2026-03-08", ny) to 5L, day("2026-03-09", ny) to 6L)
        val month = expenseHeatMonth(totals, day("2026-03-31", ny), 36, ny)
        assertEquals(11L, month.totalCents)
        assertEquals(23 * 3_600_000L, month.days[8] - month.days[7])
        assertEquals(6, month.firstOffset)
    }

    @Test fun monthScopeIsClampedToTheSameThirtySevenPagesAsThePager() {
        val today = day("2027-01-01")
        assertEquals(expenseHeatMonth(emptyMap(), today, 36, zone), expenseHeatMonth(emptyMap(), today, 99, zone))
        val first = expenseHeatMonth(emptyMap(), today, 0, zone)
        assertEquals("2024年1月", first.label)
        assertEquals(first, expenseHeatMonth(emptyMap(), today, -9, zone))
    }
}
