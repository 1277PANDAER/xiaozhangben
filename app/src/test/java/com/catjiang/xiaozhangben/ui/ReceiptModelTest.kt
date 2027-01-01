package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReceiptModelTest {
    private fun time(year: Int = 2026, month: Int = 12, day: Int, hour: Int = 12): Long =
        LocalDateTime.of(year, month, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun tx(id: Long, day: Int, amount: Long = 100, hour: Int = 12, year: Int = 2026, month: Int = 12) =
        Tx(id = id, catId = "e1", amount = amount, note = "匿名样例", at = time(year, month, day, hour), created = 0)

    @Test fun emptyResultsNeverProduceAnEmptyReceipt() {
        for (sort in 0..2) assertTrue(receiptBatches(emptyList(), sort).isEmpty())
    }

    @Test fun dailyReceiptsKeepActualDatesAndSumIntegerCents() {
        val rows = listOf(tx(1, 31, 1234, 23), tx(2, 31, 1, 0), tx(3, 30, 3_000_000_001))
        val receipts = receiptBatches(rows, 0)
        assertEquals(2, receipts.size)
        assertEquals(listOf(1L, 2L), receipts[0].rows.map { it.id })
        assertEquals(1235L, receipts[0].totalCents)
        assertEquals(3_000_000_001, receipts[1].totalCents)
        assertEquals("2026.12.31", receiptDate(receipts[0].startDay))
        assertEquals(receipts[0].startDay, receipts[0].endDay)
        assertFalse(receipts[0].showDate)
    }

    @Test fun selectedEmptyDayStillHasItsOwnStampAndZeroTotal() {
        val day = time(day = 31)
        val receipt = ReceiptBatch("day-empty", emptyList(), false, emptyDay = day)
        assertEquals("2026.12.31", receiptDate(receipt.startDay))
        assertEquals(receipt.startDay, receipt.endDay)
        assertEquals(0L, receipt.totalCents)
        assertEquals(receiptPaperProfile("2026.12.31"), receipt.paperProfile)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyReceiptCannotSilentlyStampToday() {
        ReceiptBatch("invalid", emptyList(), false)
    }

    @Test fun equalMonthAndDayAcrossYearsAreNotMerged() {
        val receipts = receiptBatches(listOf(tx(1, 31), tx(2, 31, year = 2025)), 0)
        assertEquals(2, receipts.size)
        assertEquals("2025.12.31", receiptDate(receipts[1].startDay))
        assertNotEquals(receipts[0].key, receipts[1].key)
    }

    @Test fun amountSortingStaysGlobalAndPrintedRangeUsesActualRows() {
        val rows = listOf(tx(1, 31, 100), tx(2, 1, 800), tx(3, 20, 300))
        for (sort in 1..2) {
            val sorted = sortedExpenses(rows, sort)
            val receipt = receiptBatches(sorted, sort).single()
            assertEquals(sorted.map { it.id }, receipt.rows.map { it.id })
            assertEquals("2026.12.01", receiptDate(receipt.startDay))
            assertEquals("2026.12.31", receiptDate(receipt.endDay))
            assertEquals(1200L, receipt.totalCents)
            assertTrue(receipt.showDate)
        }
    }

    @Test fun largeSortedResultStaysOneReceiptWithoutDuplicatesOrPhantomTotals() {
        val rows = (1L..143L).map { tx(it, (it % 28 + 1).toInt(), it * 10) }
        for (mode in 1..2) {
            val sorted = sortedExpenses(rows, mode)
            val receipt = receiptBatches(sorted, mode, "2026年12月").single()
            assertEquals(143, receipt.rows.size)
            assertEquals(sorted.map { it.id }, receipt.rows.map { it.id })
            assertEquals(rows.sumOf { it.amount }, receipt.totalCents)
            assertEquals("2026年12月", receipt.scopeLabel)
        }
    }

    @Test fun amountsDatesAndCategoriesNeverSplitSortedReceipt() {
        val rows = listOf(tx(1, 1, 1), tx(2, 2, 500), tx(3, 3, 500_000), tx(4, 3, 5_000_000_000))
            .mapIndexed { index, row -> row.copy(catId = "category-$index") }
        for (mode in 1..2) {
            val sorted = sortedExpenses(rows, mode)
            val receipt = receiptBatches(sorted, mode).single()
            assertEquals(sorted, receipt.rows)
            assertEquals(5_000_500_501L, receipt.totalCents)
        }
    }

    @Test fun monthScopeSortNeverIncludesAnotherMonthOrYear() {
        val now = time(day = 31)
        val month = expensePeriod(now, PeriodUnit.MONTH, 0)
        val current = listOf(tx(1, 1, 1), tx(2, 31, 1_000))
        val excluded = listOf(tx(3, 30, 900_000, month = 11), tx(4, 1, 800_000, year = 2025))
        val selected = summarizeExpenses(current + excluded, month.window).expenses
        for (mode in 1..2) {
            val receipt = receiptBatches(sortedExpenses(selected, mode), mode, month.label).single()
            assertEquals(current.map { it.id }.toSet(), receipt.rows.map { it.id }.toSet())
            assertEquals(1001L, receipt.totalCents)
            assertEquals("2026年12月", receipt.scopeLabel)
        }
    }

    @Test fun yearScopeAndCategoryFilterStillCreateOnlyOneSortedReceipt() {
        val period = expensePeriod(time(day = 31), PeriodUnit.YEAR, 0)
        val rows = listOf(tx(1, 1, 1, month = 1), tx(2, 31, 200), tx(3, 1, 30).copy(catId = "other"),
            tx(4, 1, 999_999, year = 2025))
        val selected = summarizeExpenses(rows, period.window).expenses.filter { it.catId == "e1" }
        val receipt = receiptBatches(sortedExpenses(selected, 1), 1, period.label).single()
        assertEquals(listOf(2L, 1L), receipt.rows.map { it.id })
        assertEquals(201L, receipt.totalCents)
        assertEquals("2026年", receipt.scopeLabel)
        assertEquals("2026.01.01", receiptDate(receipt.startDay))
        assertEquals("2026.12.31", receiptDate(receipt.endDay))
    }

    @Test fun singleScopeLabelDoesNotChangeDailyReceiptGrouping() {
        val rows = listOf(tx(1, 31), tx(2, 30))
        val receipts = receiptBatches(rows, 0, "2026年12月")
        assertEquals(2, receipts.size)
        assertTrue(receipts.none { it.showDate })
        assertTrue(receipts.all { it.scopeLabel.isBlank() })
    }

    @Test fun explicitSearchScopeIsPreservedWithoutImplyingOneMonth() {
        val rows = listOf(tx(1, 1, 50), tx(2, 1, 100, year = 2025))
        val receipt = receiptBatches(sortedExpenses(rows, 1), 1, "全部账单").single()
        assertEquals("全部账单", receipt.scopeLabel)
        assertEquals(150L, receipt.totalCents)
        assertEquals("2025.12.01", receiptDate(receipt.startDay))
    }

    @Test fun filteredResultCannotPullExcludedTransactionsIntoTotal() {
        val selected = listOf(tx(8, 30, 99), tx(9, 30, 1))
        val receipt = receiptBatches(selected, 0).single()
        assertEquals(selected, receipt.rows)
        assertEquals(100L, receipt.totalCents)
        assertEquals("2026.12.30", receiptDate(receipt.startDay))
    }

    @Test fun printedMoneyNeverRoundsThroughFloatingPoint() {
        assertEquals("¥0.00", receiptMoney(0))
        assertEquals("¥0.01", receiptMoney(1))
        assertEquals("¥12.30", receiptMoney(1230))
        assertEquals("-¥0.01", receiptMoney(-1))
        assertEquals("¥92233720368547758.07", receiptMoney(Long.MAX_VALUE))
        assertEquals("-¥92233720368547758.08", receiptMoney(Long.MIN_VALUE))
    }

    @Test fun animatedTotalsHaveExactEndpointsEvenForHugeAmounts() {
        for (amount in listOf(0L, 1L, 12345L, Long.MAX_VALUE, Long.MIN_VALUE)) {
            assertEquals(0L, receiptProgressCents(amount, -1))
            assertEquals(amount, receiptProgressCents(amount, 1000))
            assertEquals(amount, receiptProgressCents(amount, 1001))
        }
        assertEquals(6172L, receiptProgressCents(12345, 500))
    }
}
