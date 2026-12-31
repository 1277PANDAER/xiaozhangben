package com.catjiang.xiaozhangben.ui

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PaperGeometryTest {
    @Test fun curlJoinsTheUnbentSheetAtEveryPointOfItsAxis() {
        val geometry = PaperCurlGeometry(60f, 32f)
        for (along in listOf(0f, .2f, .5f, .8f, 1f)) {
            val p = geometry.point(0f, along)
            assertEquals(60f * (1f - along), p.x, .0001f)
            assertEquals(32f * along, p.y, .0001f)
            assertEquals(0f, p.z, .0001f)
            val normal = geometry.normal(0f)
            assertEquals(PaperPoint3(0f, 0f, 1f), normal)
        }
    }

    @Test fun curlHasATangentJoinInsteadOfAnAddedLeaf() {
        val geometry = PaperCurlGeometry(60f, 32f)
        val a = geometry.point(0f, .4f)
        val b = geometry.point(.001f, .4f)
        assertEquals(-36f, (b.x - a.x) / .001f, .08f)
        assertEquals(-12.8f, (b.y - a.y) / .001f, .08f)
        assertTrue(b.z / .001f < .1f)
    }

    @Test fun curlTurnsFarEnoughToRevealTheBackAndNeverDetaches() {
        val geometry = PaperCurlGeometry(60f, 32f)
        assertTrue(geometry.normal(.2f).z > 0f)
        assertTrue(geometry.normal(1f).z < 0f)
        var previousZ = -1f
        for (i in 0..100) {
            val p = geometry.point(i / 100f, .5f)
            assertTrue(p.z >= previousZ)
            previousZ = p.z
            assertTrue(p.x.isFinite() && p.y.isFinite())
        }
        assertEquals(geometry.point(1f, 0f), geometry.point(1f, 1f))
    }

}
