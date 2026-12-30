package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class PeriodUnit(val label: String, val step: ChronoUnit) {
    DAY("日", ChronoUnit.DAYS), MONTH("月", ChronoUnit.MONTHS), YEAR("年", ChronoUnit.YEARS)
}

/** shift：0=当前周期（上限），负数=更早/历史周期；不允许正数（未来）。 */
internal data class ExpensePeriod(val unit: PeriodUnit, val shift: Int, val label: String, val window: LongRange)

/** 先对齐月初/年初再翻期，按本地日历取下一期零点，不能假设每天都是 24 小时。 */
internal fun expensePeriod(now: Long, unit: PeriodUnit, shift: Int, zone: ZoneId = ZoneId.systemDefault()): ExpensePeriod {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val boundedShift = shift.coerceAtMost(0)
    val base = when (unit) {
        PeriodUnit.DAY -> today
        PeriodUnit.MONTH -> today.withDayOfMonth(1)
        PeriodUnit.YEAR -> today.withDayOfYear(1)
    }
    val start = base.plus(boundedShift.toLong(), unit.step)
    val naturalEnd = start.plus(1, unit.step)
    // 当前周期只展示到今天结束；历史周期保留完整日历范围。
    val until = if (boundedShift == 0) minOf(naturalEnd, today.plusDays(1)) else naturalEnd
    val label = when (unit) {
        PeriodUnit.DAY -> "${start.year}年${start.monthValue}月${start.dayOfMonth}日"
        PeriodUnit.MONTH -> "${start.year}年${start.monthValue}月"
        PeriodUnit.YEAR -> "${start.year}年"
    }
    return ExpensePeriod(unit, boundedShift, label, start.atStartOfDay(zone).toInstant().toEpochMilli() until
        until.atStartOfDay(zone).toInstant().toEpochMilli())
}

internal data class ExpenseSummary(val expenses: List<Tx>, val rows: List<LegendRow>, val total: Long)

internal fun summarizeExpenses(txs: List<Tx>, window: LongRange): ExpenseSummary {
    val expenses = txs.filter { it.type == 0 && it.at in window }
    val rows = expenses.groupingBy { it.catId }.fold(0L) { sum, tx -> sum + tx.amount }
        .map { (id, amount) -> LegendRow(id, amount) }.sortedByDescending { it.amount }
    return ExpenseSummary(expenses, rows, rows.sumOf { it.amount })
}

internal fun daysBack(now: Long, day: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    fun date(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(date(day), date(now)).toInt().coerceAtLeast(0)
}

data class LegendRow(val catId: String, val amount: Long)

/** 热力图和趋势图共用同一份按本地日期聚合的金额；未来月/日不生成空柱。 */
internal fun expenseTrend(totals: Map<Long, Long>, now: Long, year: Int, month: Int?,
                          zone: ZoneId = ZoneId.systemDefault()): List<Pair<String, Long>> {
    fun date(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = date(now)
    val last = when {
        year > today.year -> 0
        month == null -> if (year == today.year) today.monthValue else 12
        year == today.year && month > today.monthValue -> 0
        year == today.year && month == today.monthValue -> today.dayOfMonth
        else -> java.time.YearMonth.of(year, month).lengthOfMonth()
    }
    val sums = LongArray(last)
    totals.forEach { (at, cents) ->
        val d = date(at)
        if (d.year == year && (month == null || d.monthValue == month)) {
            val index = (if (month == null) d.monthValue else d.dayOfMonth) - 1
            if (index in sums.indices) sums[index] += cents
        }
    }
    return sums.mapIndexed { i, cents -> (i + 1).toString() to cents }
}
