package com.catjiang.xiaozhangben.ui

import java.util.Random

internal enum class PaperCorner(val top: Boolean, val left: Boolean) {
    TOP_LEFT(true, true), TOP_RIGHT(true, false), BOTTOM_LEFT(false, true), BOTTOM_RIGHT(false, false)
}

internal enum class PaperTurnKind { FOLD, CURL }

internal data class PaperTurn(val corner: PaperCorner, val kind: PaperTurnKind, val sizeDp: Int, val depthRatio: Float)

internal data class ReceiptPaperProfile(
    val turns: List<PaperTurn>, val leftInsetDp: Int, val rightInsetDp: Int, val tearSeed: Int
) {
    /** 折起的纸背与卷曲内沿都留在留白区，不压住红章、正文或页脚。 */
    fun safeInsetDp(top: Boolean, minimum: Int): Int = turns.filter { it.corner.top == top }
        .maxOfOrNull { (it.sizeDp * it.depthRatio).toInt() + 12 }?.coerceAtLeast(minimum) ?: minimum
}

/** 仅用于视觉伪随机：同一日期稳定，不依赖交易数、当前时间、设备或全局随机状态。 */
internal fun receiptPaperProfile(dateKey: String): ReceiptPaperProfile {
    val random = Random(0x585A42L xor dateKey.hashCode().toLong())
    val first = PaperCorner.entries[random.nextInt(PaperCorner.entries.size)]
    val corners = mutableListOf(first)
    if (random.nextInt(3) != 0) {
        // 至多两个角，并分布在上、下边，避免两侧折角同时挤占标题和日期章。
        val oppositeEdge = PaperCorner.entries.filter { it.top != first.top }
        corners += oppositeEdge[random.nextInt(oppositeEdge.size)]
    }
    val turns = corners.map { corner ->
        val kind = if (random.nextBoolean()) PaperTurnKind.FOLD else PaperTurnKind.CURL
        val size = if (kind == PaperTurnKind.FOLD) 30 + random.nextInt(13) else 48 + random.nextInt(15)
        val ratio = if (kind == PaperTurnKind.FOLD) .85f + random.nextFloat() * .28f else .44f + random.nextFloat() * .18f
        PaperTurn(corner, kind, size, ratio)
    }
    return ReceiptPaperProfile(turns, 2 + random.nextInt(5), 2 + random.nextInt(5), random.nextInt())
}
