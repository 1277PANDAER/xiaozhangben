package com.catjiang.xiaozhangben.ui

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
