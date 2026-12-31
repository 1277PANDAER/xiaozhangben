package com.catjiang.xiaozhangben.ui

import kotlin.math.min

/** 屏幕物理像素，只存在本次弹窗内；触摸用实际落点，键盘/读屏用日期格中心。 */
internal data class ReceiptPopupAnchor(val x: Float, val y: Float, val cellWidth: Float, val cellHeight: Float)
internal data class ReceiptPopupBounds(val left: Float, val top: Float, val width: Float, val height: Float) {
    val centerX: Float get() = left + width / 2
    val centerY: Float get() = top + height / 2
}
internal data class ReceiptPopupFrame(val centerX: Float, val centerY: Float, val scale: Float, val alpha: Float) {
    /** 和屏幕上当前绘制位置使用同一逆变换，入场中也不把透明目标矩形当成纸面。 */
    fun localPoint(x: Float, y: Float, bounds: ReceiptPopupBounds): Pair<Float, Float> =
        (x - centerX) / scale + bounds.width / 2 to (y - centerY) / scale + bounds.height / 2
}

internal fun receiptPopupFrame(anchor: ReceiptPopupAnchor?, target: ReceiptPopupBounds, progress: Float): ReceiptPopupFrame {
    val p = progress.coerceIn(0f, 1f)
    val initialScale = if (anchor == null) .08f else min(
        anchor.cellWidth.coerceAtLeast(1f) / target.width.coerceAtLeast(1f),
        anchor.cellHeight.coerceAtLeast(1f) / target.height.coerceAtLeast(1f)
    ).coerceIn(.025f, .16f)
    return ReceiptPopupFrame(
        target.centerX + ((anchor?.x ?: target.centerX) - target.centerX) * (1f - p),
        target.centerY + ((anchor?.y ?: target.centerY) - target.centerY) * (1f - p),
        initialScale + (1f - initialScale) * p,
        .25f + .75f * p
    )
}

internal fun receiptPopupContains(
    frame: ReceiptPopupFrame, bounds: ReceiptPopupBounds, x: Float, y: Float,
    leftInset: Float, rightInset: Float
): Boolean {
    val (localX, localY) = frame.localPoint(x, y, bounds)
    return localX >= leftInset && localX < bounds.width - rightInset && localY >= 0f && localY < bounds.height
}
