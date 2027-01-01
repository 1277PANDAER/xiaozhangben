package com.catjiang.xiaozhangben.ui

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

internal data class ExpenseHeatMonth(
    val year: Int, val month: Int, val days: List<Long>, val firstOffset: Int, val totalCents: Long
) {
    val label: String get() = "${year}年${month}月"
}

/** 月标题、热力格与总额使用同一个本地日历；不混入相邻月、未来日或上方独立的统计筛选。 */
internal fun expenseHeatMonth(
    totals: Map<Long, Long>, today: Long, page: Int, zone: ZoneId = ZoneId.systemDefault()
): ExpenseHeatMonth {
    val date = Instant.ofEpochMilli(today).atZone(zone).toLocalDate()
    val month = YearMonth.from(date).plusMonths((page.coerceIn(0, 36) - 36).toLong())
    val days = (1..month.lengthOfMonth()).map { month.atDay(it).atStartOfDay(zone).toInstant().toEpochMilli() }
    val total = days.asSequence().filter { it <= today }.sumOf { totals[it] ?: 0L }
    return ExpenseHeatMonth(month.year, month.monthValue, days, month.atDay(1).dayOfWeek.value - 1, total)
}
