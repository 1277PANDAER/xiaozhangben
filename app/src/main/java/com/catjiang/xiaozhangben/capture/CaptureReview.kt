package com.catjiang.xiaozhangben.capture

import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Pending
import com.catjiang.xiaozhangben.data.Tx
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.DateTimeException

/** 近时同额只提示，不按时间窗直接吞单。按金额建时间索引，批量账单无需两两遍历。 */
private const val NEAR_MS = 120_000L

private class Nearby(pendings: List<Pending>, txs: List<Tx>) {
    private val times = buildList {
        pendings.forEach { add(it.amount to it.at) }
        txs.forEach { if (it.type == 0 && it.deletedAt == null) add(it.amount to it.at) }
    }.groupBy({ it.first }, { it.second }).mapValues { it.value.sorted() }

    fun hasNeighbor(amount: Long, at: Long): Boolean {
        val list = times[amount] ?: return false
        val i = list.binarySearch(at)
        // 索引包含待核对项本身，只需检查时间相邻的两项。
        check(i >= 0)
        return (i > 0 && at - list[i - 1] <= NEAR_MS) ||
            (i < list.lastIndex && list[i + 1] - at <= NEAR_MS)
    }
}

fun suspectIds(pendings: List<Pending>, txs: List<Tx>): Set<Long> {
    val index = Nearby(pendings, txs)
    return pendings.filter { index.hasNeighbor(it.amount, it.at) }.mapTo(HashSet()) { it.id }
}

/** 只有最近两笔同名备注都用相同的有效支出分类时，才沿用用户的选择。 */
class CategorySuggestion(cats: List<Category>, history: List<Tx>) {
    private val expenses = cats.filter { it.kind == 0 && it.deletedAt == null }
    private val valid = expenses.map { it.id }.toSet()
    private val byMerchant = history.asSequence()
        .filter { it.type == 0 && it.deletedAt == null && it.note.isNotBlank() }
        .sortedByDescending { it.at }.groupBy { it.note.trim() }
        .mapValues { (_, rows) -> rows.first().catId.takeIf { it in valid && it == rows.getOrNull(1)?.catId } }

    fun suggest(merchant: String, detail: String = ""): String =
        byMerchant[merchant.trim()] ?: Rules.suggest(expenses, merchant + " " + detail)
}

/** 通知和文件共用交易单号摘要，原始单号和通知正文不入库。 */
private fun fingerprint(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

private val orderPattern = Regex("""(?:交易单号|交易订单号|交易号|支付单号|微信支付订单号)\s*[:：]?\s*([a-zA-Z0-9_-]{8,128})(?![a-zA-Z0-9_-])""")
fun paymentId(text: String): String = orderPattern.find(text)?.groupValues?.get(1).orEmpty()
fun orderSignal(channel: String, orderId: String): String = "bill:" + fingerprint("order|$channel|$orderId")

fun BillRow.identity(): String = if (orderId.isNotBlank()) orderSignal(channel, orderId)
    else "bill:" + fingerprint("row|$channel|$at|$amount|$merchant")

private val paidTime = Regex("""(?:(\d{4})[-年/.])?(\d{1,2})[-月/.](\d{1,2})(?:日|T|\s)\s*(\d{1,2})[:：](\d{2})(?:[:：](\d{2}))?(?!\d)""")

/** 通知中缺年份的时间允许跨年，无法解析时由调用方使用通知时间。 */
fun receiptTime(text: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    val localNow = java.time.Instant.ofEpochMilli(now).atZone(zone)
    val labeled = Regex("(?:支付|付款|消费|交易|扣款)时间\\s*[:：]?\\s*").find(text)
    val date = if (labeled != null) paidTime.matchAt(text, labeled.range.last + 1) else paidTime.find(text)
    val f = date?.groupValues ?: return null
    return try {
        val year = f[1].toIntOrNull() ?: localNow.year
        var time = LocalDateTime.of(year, f[2].toInt(), f[3].toInt(), f[4].toInt(), f[5].toInt(), f[6].toIntOrNull() ?: 0).atZone(zone)
        if (f[1].isEmpty() && time.isAfter(localNow.plusDays(1))) time = time.minusYears(1)
        time.toInstant().toEpochMilli().takeIf { it in 1L..now }
    } catch (_: DateTimeException) { null }
}

data class ReviewItem(val pending: Pending, val key: String, val suspect: Boolean)
data class ReviewBatch(val items: List<ReviewItem>, val skipped: Int, val repeats: Int)

fun prepareReview(
    source: BillCsvResult, cats: List<Category>, pending: List<Pending>, txs: List<Tx>,
    knownKeys: Set<String>, now: Long
): ReviewBatch {
    val seen = knownKeys.toMutableSet()
    var repeats = 0
    var skipped = source.skipped
    val suggestion = CategorySuggestion(cats, txs)
    val candidates = source.rows.mapNotNull { row ->
        if (row.at !in 1L..now || row.amount !in 1L..200_000_000L) { skipped++; return@mapNotNull null }
        val key = row.identity()
        if (!seen.add(key)) { repeats++; return@mapNotNull null }
        val item = Pending(channel = row.channel, amount = row.amount, merchant = row.merchant,
            catId = suggestion.suggest(row.merchant), at = row.at, created = now)
        ReviewItem(item, key, false)
    }
    val index = Nearby(pending + candidates.map { it.pending }, txs)
    return ReviewBatch(candidates.map { it.copy(suspect = index.hasNeighbor(it.pending.amount, it.pending.at)) }, skipped, repeats)
}
