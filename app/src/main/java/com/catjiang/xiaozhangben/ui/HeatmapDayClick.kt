package com.catjiang.xiaozhangben.ui

import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role

/** Activity 与全屏 Dialog 的窗口原点可能不同，统一到真实屏幕像素，不猜测状态栏高度。 */
internal fun LayoutCoordinates.receiptScreenPosition(view: View, point: Offset = Offset.Zero): Offset {
    val screen = IntArray(2); val window = IntArray(2)
    view.getLocationOnScreen(screen); view.getLocationInWindow(window)
    return localToWindow(point) + Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
}

private class HeatmapTapLocation {
    var coordinates: LayoutCoordinates? = null
    var point: Offset? = null
}

/** 只旁听触点，不消费事件，横向翻月/纵向滚动仍交给原手势；clickable 保留读屏和键盘。 */
@Composable
internal fun Modifier.heatmapDayClick(enabled: Boolean, onClick: (ReceiptPopupAnchor?) -> Unit): Modifier {
    val view = LocalView.current
    val location = remember { HeatmapTapLocation() }
    val currentClick = rememberUpdatedState(onClick)
    return onGloballyPositioned { location.coordinates = it }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                location.point = down.position
                val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                location.point = up?.position
            }
        }.clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() },
            indication = null, role = Role.Button) {
            val coordinates = location.coordinates?.takeIf { it.isAttached }
            val localPoint = location.point
            location.point = null
            val anchor = coordinates?.let {
                val point = it.receiptScreenPosition(view, localPoint ?: Offset(it.size.width / 2f, it.size.height / 2f))
                ReceiptPopupAnchor(point.x, point.y, it.size.width.toFloat(), it.size.height.toFloat())
            }
            currentClick.value(anchor)
        }
}
