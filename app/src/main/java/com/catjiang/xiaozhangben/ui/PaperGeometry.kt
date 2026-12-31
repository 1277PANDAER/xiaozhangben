package com.catjiang.xiaozhangben.ui

import java.util.Random
import kotlin.math.*

internal data class PaperPoint3(val x: Float, val y: Float, val z: Float)

/** 沿对角切线卷成圆柱截面。t=0 的位置与一阶导数均和未卷的纸面相接。 */
internal class PaperCurlGeometry(val width: Float, val height: Float, val angle: Float = 2.35f) {
    init { require(width > 0f && height > 0f && angle > 0f && angle < PI.toFloat()) }
    private val diagonal = hypot(width, height)
    private val nx = height / diagonal
    private val ny = width / diagonal
    private val reach = width * height / diagonal
    private val radius = reach / angle

    fun point(t: Float, along: Float): PaperPoint3 {
        val s = t.coerceIn(0f, 1f)
        val x = width * (1f - s) * (1f - along)
        val y = height * (1f - s) * along
        val theta = s * angle
        val displacement = reach * s - radius * sin(theta)
        return PaperPoint3(x + nx * displacement, y + ny * displacement, radius * (1f - cos(theta)))
    }

    fun normal(t: Float): PaperPoint3 {
        val theta = t.coerceIn(0f, 1f) * angle
        return PaperPoint3(nx * sin(theta), ny * sin(theta), cos(theta))
    }
}

internal data class PaperMeshVertex(val u: Float, val v: Float, val noise: Float, val delay: Float)
internal data class PaperMeshTriangle(val a: Int, val b: Int, val c: Int)

/** 仅装饰用的确定性网格，不接触账本数据；不规则三角面避免“整张缩放”和规则百叶窗感。 */
internal class PaperUnfoldGeometry(seed: Int, columns: Int = 10, rows: Int = 14) {
    init { require(columns >= 2 && rows >= 2) }
    val vertices: List<PaperMeshVertex>
    val triangles: List<PaperMeshTriangle>

    init {
        val random = Random(seed.toLong() xor 0x5041504552L)
        vertices = (0..rows).flatMap { row -> (0..columns).map { col ->
            val u = (col + if (col == 0 || col == columns) 0f else (random.nextFloat() - .5f) * .58f) / columns
            val v = (row + if (row == 0 || row == rows) 0f else (random.nextFloat() - .5f) * .58f) / rows
            val noise = random.nextFloat() * 2f - 1f
            val edge = max(abs(u - .5f), abs(v - .5f)) * 2f
            PaperMeshVertex(u, v, noise, .015f + .16f * edge + .055f * random.nextFloat())
        } }
        triangles = buildList {
            repeat(rows) { row -> repeat(columns) { col ->
                val a = row * (columns + 1) + col
                val b = a + 1
                val c = a + columns + 1
                val d = c + 1
                if ((col + row) % 2 == 0) {
                    add(PaperMeshTriangle(a, b, d)); add(PaperMeshTriangle(a, d, c))
                } else {
                    add(PaperMeshTriangle(a, b, c)); add(PaperMeshTriangle(b, d, c))
                }
            } }
        }
    }

    fun points(progress: Float, width: Float, height: Float): List<PaperPoint3> {
        val p = progress.coerceIn(0f, 1f)
        val radius = min(width, height) * .205f
        val cx = width * .5f
        val cy = height * .47f
        return vertices.map { vertex ->
            if (p >= 1f) return@map PaperPoint3(vertex.u * width, vertex.v * height, 0f)
            val local = ((p - vertex.delay) / (.96f - vertex.delay)).coerceIn(0f, 1f)
            val release = local * local * (3f - 2f * local)
            val azimuth = (vertex.u - .5f) * 3.2f + sin(vertex.v * 12f) * .24f
            val elevation = (vertex.v - .5f) * 2.75f
            val rumple = vertex.noise * radius * .24f
            val ballX = cx + sin(azimuth) * cos(elevation) * radius + rumple
            val ballY = cy + sin(elevation) * radius + sin(vertex.u * 18f) * radius * .11f
            val ballZ = (cos(azimuth) * cos(elevation) * .65f + vertex.noise * .36f) * radius
            // 各折面不同步打开；末段仍有山折/谷折逐渐回平，不是刚体放大。
            val residual = sin(local * PI.toFloat()) * (1f - p) * radius * .44f *
                (sin(vertex.u * 19f + vertex.v * 13f) + vertex.noise * .45f)
            PaperPoint3(
                ballX + (vertex.u * width - ballX) * release,
                ballY + (vertex.v * height - ballY) * release,
                ballZ * (1f - release) + residual
            )
        }
    }
}
