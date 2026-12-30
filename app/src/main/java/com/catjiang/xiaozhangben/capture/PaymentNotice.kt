package com.catjiang.xiaozhangben.capture

/** 保留各字段的边界。折叠版和展开版常描述同一笔，消息历史则必须逐条识别。 */
data class NoticeMessage(val sender: String?, val body: String, val time: Long)
data class PaymentNotice(val title: String, val body: String, val at: Long) {
    val orderId get() = paymentId(body)
}

fun noticeTime(stated: Long, posted: Long, now: Long): Long = when {
    stated in 1..now + 60_000L -> stated
    posted in 1..now + 60_000L -> posted
    else -> now
}

fun paymentNotices(
    title: String, expandedTitle: String, conversation: String, parts: List<String>,
    messages: List<NoticeMessage>, timestamp: Long, now: Long
): List<PaymentNotice> {
    val heads = listOf(title, expandedTitle, conversation).map(String::trim).filter(String::isNotEmpty).distinct()
    val heading = heads.firstOrNull { Rules.titleOk(it) } ?: heads.firstOrNull().orEmpty()
    // MessagingStyle 的历史与摘要常包含同一条信息。以带发送者及时间的消息为准，避免重放整个历史。
    if (messages.isNotEmpty()) {
        return messages.mapIndexedNotNull { i, message ->
            val sender = message.sender?.trim().orEmpty()
            val validTime = message.time in 1..now + 60_000L
            if (!validTime && i != messages.lastIndex) return@mapIndexedNotNull null
            val at = if (validTime) message.time else timestamp
            if (now - at > 12 * 3600_000L) return@mapIndexedNotNull null
            PaymentNotice(sender.ifBlank { heading }, message.body, at)
        }.distinct()
    }
    val fields = parts.map(String::trim).filter { it.isNotBlank() && it != heading }.distinct()
    val extraTitles = heads.filter { it != heading && Rules.titleOk(it) }
    return listOf(PaymentNotice(heading, (fields + extraTitles).distinct().joinToString("\n"), timestamp))
}
