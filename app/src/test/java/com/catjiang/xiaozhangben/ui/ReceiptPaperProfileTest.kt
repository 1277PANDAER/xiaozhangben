package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReceiptPaperProfileTest {
    private val days = (0L..364L).map { LocalDate.of(2026, 1, 1).plusDays(it).toString() }

    @Test fun sameDayAlwaysRestoresExactlyTheSamePaper() {
        for (day in days) assertEquals(receiptPaperProfile(day), receiptPaperProfile(day))
    }

    @Test fun differentDaysAreNotUniformAndCoverAllFourCorners() {
        val profiles = days.map(::receiptPaperProfile)
        assertTrue(profiles.distinct().size > 350)
        assertEquals(PaperCorner.entries.toSet(), profiles.flatMap { it.turns }.map { it.corner }.toSet())
        assertEquals(PaperTurnKind.entries.toSet(), profiles.flatMap { it.turns }.map { it.kind }.toSet())
    }

    @Test fun oneOrTwoDistinctTurnsNeverCrowdTheSameEdge() {
        for (day in days) {
            val turns = receiptPaperProfile(day).turns
            assertTrue(turns.size in 1..2)
            assertEquals(turns.size, turns.map { it.corner }.distinct().size)
            if (turns.size == 2) assertNotEquals(turns[0].corner.top, turns[1].corner.top)
        }
        assertEquals(setOf(1, 2), days.map { receiptPaperProfile(it).turns.size }.toSet())
    }

    @Test fun allExtentsAndOffsetsStayWithinReservedMargins() {
        for (day in days) {
            val profile = receiptPaperProfile(day)
            assertTrue(profile.leftInsetDp in 2..6)
            assertTrue(profile.rightInsetDp in 2..6)
            for (turn in profile.turns) {
                assertTrue(turn.sizeDp in 30..62)
                assertTrue(turn.depthRatio in .44f..1.14f)
                assertTrue(profile.safeInsetDp(turn.corner.top, 23) >= (turn.sizeDp * turn.depthRatio).toInt() + 12)
            }
            assertTrue(profile.safeInsetDp(true, 23) in 23..64)
            assertTrue(profile.safeInsetDp(false, 26) in 26..64)
        }
    }

    @Test fun emptyEdgeKeepsItsNormalPadding() {
        val profile = ReceiptPaperProfile(listOf(PaperTurn(PaperCorner.TOP_LEFT, PaperTurnKind.FOLD, 40, 1f)), 2, 3, 5)
        assertEquals(52, profile.safeInsetDp(true, 23))
        assertEquals(26, profile.safeInsetDp(false, 26))
    }

    @Test fun editingOrFilteringOneDayDoesNotChangeItsPaper() {
        val at = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val a = Tx(id = 1, catId = "e1", amount = 100, note = "匿名样例", at = at, created = at)
        val b = a.copy(id = 2, amount = 200, at = at + 3_600_000)
        val original = ReceiptBatch("day-1", listOf(b, a), false).paperProfile
        assertEquals(original, ReceiptBatch("day-1", listOf(a), false).paperProfile)
        assertEquals(original, ReceiptBatch("day-1", listOf(b.copy(note = "更正备注", amount = 999), a), false).paperProfile)
        assertEquals(original, ReceiptBatch("ignored-key", listOf(a), false).paperProfile)
    }

    @Test fun sortedReceiptUsesRangeAndPageButNotAmountOrder() {
        val at = LocalDate.of(2026, 12, 31).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val a = Tx(id = 1, catId = "e1", amount = 100, note = "匿名样例", at = at, created = at)
        val b = a.copy(id = 2, at = at - 86_400_000)
        val original = ReceiptBatch("sorted-0", listOf(a, b), true).paperProfile
        assertEquals(original, ReceiptBatch("sorted-0", listOf(b, a), true).paperProfile)
        assertNotEquals(original, ReceiptBatch("sorted-1", listOf(a, b), true).paperProfile)
    }
}
