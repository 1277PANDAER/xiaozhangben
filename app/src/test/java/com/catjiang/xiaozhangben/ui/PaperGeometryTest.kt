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

    @Test fun meshIsDeterministicAndCoversTheWholePaper() {
        val a = PaperUnfoldGeometry(182)
        val b = PaperUnfoldGeometry(182)
        assertEquals(a.vertices, b.vertices)
        assertEquals(a.triangles, b.triangles)
        assertNotEquals(a.vertices, PaperUnfoldGeometry(183).vertices)
        assertTrue(a.vertices.all { it.u in 0f..1f && it.v in 0f..1f })
        assertEquals(a.vertices.indices.toSet(), a.triangles.flatMap { listOf(it.a, it.b, it.c) }.toSet())
        val area = a.triangles.sumOf { face ->
            val x = a.vertices[face.a]; val y = a.vertices[face.b]; val z = a.vertices[face.c]
            (((y.u-x.u)*(z.v-x.v)-(y.v-x.v)*(z.u-x.u)) / 2).toDouble()
        }
        assertEquals(1.0, area, .00001)
    }

    @Test fun unfoldedMeshRestoresEveryPixelWithoutAResidualTransform() {
        val mesh = PaperUnfoldGeometry(17)
        val points = mesh.points(1f, 1080f, 1800f)
        mesh.vertices.zip(points).forEach { (v, p) ->
            assertEquals(v.u * 1080f, p.x, 0f)
            assertEquals(v.v * 1800f, p.y, 0f)
            assertEquals(0f, p.z, 0f)
        }
    }

    @Test fun crumpleIsCompactAndReleaseIsNotOneRigidScale() {
        val mesh = PaperUnfoldGeometry(19)
        val ball = mesh.points(0f, 1080f, 1800f)
        assertTrue(ball.maxOf { it.x } - ball.minOf { it.x } < 600f)
        assertTrue(ball.maxOf { it.y } - ball.minOf { it.y } < 600f)
        val middle = mesh.points(.55f, 1080f, 1800f)
        assertTrue(middle.maxOf { it.z } - middle.minOf { it.z } > 25f)
        val release = mesh.vertices.indices.filter { abs(mesh.vertices[it].u * 1080f-ball[it].x) > 25f }.map {
            (middle[it].x-ball[it].x)/(mesh.vertices[it].u * 1080f-ball[it].x)
        }
        assertTrue(release.max() - release.min() > .12f)
    }

    @Test fun allFramesStayFiniteAcrossNarrowTallAndLandscapeSizes() {
        val mesh = PaperUnfoldGeometry(51)
        for ((w,h) in listOf(320f to 900f, 1080f to 1800f, 1200f to 600f)) {
            for (i in 0..100) assertTrue(mesh.points(i / 100f, w, h).all { it.x.isFinite() && it.y.isFinite() && it.z.isFinite() })
        }
    }
}
