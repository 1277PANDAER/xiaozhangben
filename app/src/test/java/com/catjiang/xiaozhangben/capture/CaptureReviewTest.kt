package com.catjiang.xiaozhangben.capture

import com.catjiang.xiaozhangben.data.Defaults
import com.catjiang.xiaozhangben.data.Pending
import com.catjiang.xiaozhangben.data.Tx
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class CaptureReviewTest {
    private val now = Instant.parse("2026-01-01T02:00:00Z").toEpochMilli()
    private val shop = "星河书店"
    private val row = BillRow("wechat", 2450L, shop, now - 500_000, "T202520250123")
    private val pending = Pending(5, row.channel, row.amount, shop, "e2", row.at, now)
    private val saved = Tx(catId = "e3", amount = row.amount, note = shop, at = row.at, created = now)

    @Test fun timeAndYearRollover() {
        assertEquals(Instant.parse("2025-12-31T22:12:00Z").toEpochMilli(),
            receiptTime("尾号1234卡12月31日22:12消费人民币24.50元", now, ZoneOffset.UTC))
        assertEquals(Instant.parse("2025-12-01T11:30:09Z").toEpochMilli(),
            receiptTime("下单 2025/12/01 11:20:00 支付时间：2025-12-01 11:30:09", now, ZoneOffset.UTC))
        assertNull(receiptTime("2025-02-29 08:08", now, ZoneOffset.UTC))
        assertNull(receiptTime("2027-12-01 08:08", now, ZoneOffset.UTC))
        assertNull(receiptTime("支付成功 24.50元", now, ZoneOffset.UTC))
        assertEquals(now - 1, noticeTime(now + 90_000L, now - 1, now))
    }

    @Test fun splitFieldsAndExpandedTitle() {
        val notice = paymentNotices("微信", "微信支付", "", listOf("消费提醒", "消费提醒", "已支付￥24.50", "商户名称：星河书店"),
            emptyList(), now, now).single()
        assertEquals("消费提醒\n已支付￥24.50\n商户名称：星河书店", notice.body)
        assertEquals(Captured("wechat", 2450L, shop), Rules.parse(Rules.PKG_WX, notice.title, notice.body))
    }

    @Test fun messagingStyleKeepsSeparateTimesAndFiltersOldHistory() {
        val msgs = listOf(NoticeMessage("微信支付", "消费 5元", now - 13 * 3600_000L),
            NoticeMessage("微信支付", "消费 5元", now - 500L), NoticeMessage("好友", "消费 5元", now - 300L),
            NoticeMessage("微信支付", "消费 5元", now))
        val notices = paymentNotices("微信", "", "", listOf("4条消息"), msgs, now, now)
        assertEquals(listOf(now - 500L, now), notices.filter { Rules.parse(Rules.PKG_WX, it.title, it.body) != null }.map { it.at })
    }

    @Test fun crossChannelAndSamePriceAreReviewableNotDiscarded() {
        val input = listOf(row, row.copy(at = row.at + 1, orderId = "T202520250124"))
        val batch = prepareReview(BillCsvResult(input, 0), Defaults.categories, emptyList(), emptyList(), emptySet(), now)
        assertEquals(2, batch.items.size)
        assertTrue(batch.items.all { it.suspect })
        assertEquals(setOf(5L, 6L), suspectIds(listOf(pending, pending.copy(id = 6L, channel = "alipay", at = row.at + 120_000L)), emptyList()))
        assertTrue(suspectIds(listOf(pending), listOf(saved.copy(at = row.at + 120_001L))).isEmpty())
        assertTrue(suspectIds(listOf(pending), listOf(saved.copy(type = 1), saved.copy(deletedAt = now))).isEmpty())
        assertEquals(setOf(5L), suspectIds(listOf(pending), listOf(saved)))
    }

    @Test fun orderAndFileKeysAreStableAndPrivate() {
        val key = row.identity()
        assertEquals(key, orderSignal(row.channel, paymentId("微信支付 交易单号：T202520250123")))
        assertFalse(key.contains(row.orderId))
        assertFalse(key.contains(shop))
        assertNotEquals(key, row.copy(channel = "alipay").identity())
        val noId = row.copy(orderId = "")
        val input = listOf(row, row.copy(at = now), noId, noId.copy(), noId.copy(at = now + 1))
        val batch = prepareReview(BillCsvResult(input, 2), Defaults.categories, emptyList(), listOf(saved), setOf(key), now)
        assertTrue(batch.items.single().suspect)
        assertEquals(3, batch.repeats)
        assertEquals(3, batch.skipped)
    }

    @Test fun classificationLearnsOnlyConsistentExpenseChoices() {
        fun suggest(history: List<Tx>) = CategorySuggestion(Defaults.categories + Defaults.incomeCategories, history).suggest(shop)
        assertEquals("e2", suggest(listOf(saved)))
        assertEquals("e3", suggest(listOf(saved, saved.copy(at = now))))
        assertEquals("e2", suggest(listOf(saved, saved.copy(catId = "e1", at = now))))
        assertEquals("e2", suggest(listOf(saved, saved.copy(type = 1))))
        assertEquals("e2", suggest(listOf(saved.copy(catId = "i1"), saved.copy(catId = "i1"))))
    }
}
