package com.catjiang.xiaozhangben.ui

import org.junit.Assert.*
import org.junit.Test

class ReceiptPopupMotionTest {
    private val target = ReceiptPopupBounds(40f, 200f, 1000f, 1600f)
    private val anchor = ReceiptPopupAnchor(120f, 340f, 80f, 90f)

    @Test fun firstFrameStartsAtActualTouchNotTargetOrCellCenter() {
        val frame = receiptPopupFrame(anchor, target, 0f)
        assertEquals(anchor.x, frame.centerX, .0001f)
        assertEquals(anchor.y, frame.centerY, .0001f)
        assertEquals(.05625f, frame.scale, .0001f)
        assertEquals(.25f, frame.alpha, .0001f)
        val another = receiptPopupFrame(anchor.copy(x = 680f, y = 710f), target, 0f)
        assertEquals(680f, another.centerX, .0001f)
        assertEquals(710f, another.centerY, .0001f)
    }

    @Test fun finalFrameHasNoRemainingTranslationScaleOrTransparency() {
        val frame = receiptPopupFrame(anchor, target, 1f)
        assertEquals(ReceiptPopupFrame(target.centerX, target.centerY, 1f, 1f), frame)
    }

    @Test fun frameMovesAndScalesAsOneFlatSheet() {
        val first = receiptPopupFrame(anchor, target, 0f)
        val halfway = receiptPopupFrame(anchor, target, .5f)
        assertEquals((first.centerX + target.centerX) / 2f, halfway.centerX, .0001f)
        assertEquals((first.centerY + target.centerY) / 2f, halfway.centerY, .0001f)
        assertEquals((first.scale + 1f) / 2f, halfway.scale, .0001f)
        assertEquals(.625f, halfway.alpha, .0001f)
    }

    @Test fun progressAndInitialScaleAreBounded() {
        assertEquals(receiptPopupFrame(anchor, target, 0f), receiptPopupFrame(anchor, target, -2f))
        assertEquals(receiptPopupFrame(anchor, target, 1f), receiptPopupFrame(anchor, target, 3f))
        assertEquals(.025f, receiptPopupFrame(anchor.copy(cellWidth = 0f, cellHeight = -2f), target, 0f).scale, .0001f)
        assertEquals(.16f, receiptPopupFrame(anchor.copy(cellWidth = 10000f, cellHeight = 10000f), target, 0f).scale, .0001f)
    }

    @Test fun accessibleClickWithoutTouchFallsBackToTargetCenter() {
        val frame = receiptPopupFrame(null, target, 0f)
        assertEquals(target.centerX, frame.centerX, .0001f)
        assertEquals(target.centerY, frame.centerY, .0001f)
        assertEquals(.08f, frame.scale, .0001f)
    }

    @Test fun inverseTransformMatchesAnimatedDrawing() {
        for (progress in listOf(0f, .1f, .5f, 1f)) {
            val frame = receiptPopupFrame(anchor, target, progress)
            for ((x, y) in listOf(0f to 0f, 120f to 1300f, 999f to 1599f)) {
                val screenX = frame.centerX + (x - target.width / 2) * frame.scale
                val screenY = frame.centerY + (y - target.height / 2) * frame.scale
                val local = frame.localPoint(screenX, screenY, target)
                assertEquals(x, local.first, .002f)
                assertEquals(y, local.second, .002f)
            }
        }
    }

    @Test fun settledHitTestExcludesTransparentMarginsAndOutsideBounds() {
        val frame = receiptPopupFrame(anchor, target, 1f)
        fun contains(x: Float, y: Float) = receiptPopupContains(frame, target, x, y, 30f, 40f)
        assertTrue(contains(target.left + 30f, target.top))
        assertTrue(contains(target.centerX, target.centerY))
        assertFalse(contains(target.left + 29f, target.centerY))
        assertFalse(contains(target.left + target.width - 40f, target.centerY))
        assertFalse(contains(target.centerX, target.top - 1f))
        assertFalse(contains(target.centerX, target.top + target.height))
    }

    @Test fun animatedHitTestUsesVisiblePaperNotItsFinalLayoutRectangle() {
        val frame = receiptPopupFrame(anchor, target, 0f)
        assertTrue(receiptPopupContains(frame, target, anchor.x, anchor.y, 30f, 40f))
        assertFalse(receiptPopupContains(frame, target, target.centerX, target.centerY, 30f, 40f))
        val marginX = frame.centerX + (10f - target.width / 2) * frame.scale
        assertFalse(receiptPopupContains(frame, target, marginX, anchor.y, 30f, 40f))
    }
}
