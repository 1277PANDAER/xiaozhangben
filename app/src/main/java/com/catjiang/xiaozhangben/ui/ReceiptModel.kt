package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** 只接收首页已筛选、已排序的结果，不重新查询或改变账单顺序。 */
internal data class ReceiptBatch(
    val key: String, val rows: List<Tx>, val showDate: Boolean, val emptyDay: Long? = null,
    val scopeLabel: String = ""
) {
    val startDay: Long = dayStart(rows.minOfOrNull { it.at } ?: requireNotNull(emptyDay))
    val endDay: Long = dayStart(rows.maxOfOrNull { it.at } ?: requireNotNull(emptyDay))
    val totalCents: Long = rows.sumOf { it.amount }
    // 日票只用日期作种子；新增、编辑、筛选和重组不会重新抽取纸角。
    val paperProfile: ReceiptPaperProfile = receiptPaperProfile(
        receiptDate(startDay) + if (showDate) "|${receiptDate(endDay)}|$key" else "")
}

internal fun receiptBatches(sorted: List<Tx>, sortMode: Int, scopeLabel: String = ""): List<ReceiptBatch> =
    if (sortMode == 0) {
        sorted.groupBy { dayStart(it.at) }.map { (day, rows) -> ReceiptBatch("day-$day", rows, false) }
    } else {
        // 当前筛选结果就是一张完整账单；逐行惰性布局，不按笔数、金额或分类拆票。
        if (sorted.isEmpty()) emptyList() else listOf(ReceiptBatch("sorted", sorted, true, scopeLabel = scopeLabel))
    }

internal fun receiptDate(at: Long): String = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.ROOT)
    .format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))

/** 打印金额始终使用整数分，包含极大金额时也不经 Double 丢失分位。 */
internal fun receiptMoney(cents: Long): String =
    (if (cents < 0) "-" else "") + "¥" + abs(cents / 100) + "." + abs(cents % 100).toString().padStart(2, '0')

/** 只用于数字滚动；整数插值避免动画期间超大金额溢出，终点精确到分。 */
internal fun receiptProgressCents(cents: Long, progress: Int): Long {
    val step = progress.coerceIn(0, 1000).toLong()
    return (cents / 1000) * step + (cents % 1000) * step / 1000
}
