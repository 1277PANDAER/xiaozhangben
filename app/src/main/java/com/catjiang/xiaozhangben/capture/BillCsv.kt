package com.catjiang.xiaozhangben.capture

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class BillRow(val channel: String, val amount: Long, val merchant: String, val at: Long, val orderId: String)
data class BillCsvResult(val rows: List<BillRow>, val skipped: Int)

/** 只读导出明细。CSV 和工作表共享同一组表头、方向、状态和金额校验。 */
object BillCsv {
    const val MAX_BYTES = 4 * 1024 * 1024
    const val MAX_ROWS = 5000
    internal const val MAX_COLUMNS = 64
    internal const val MAX_FIELD = 32_768
    internal const val MAX_PREAMBLE = 100
    internal const val TOO_MANY = "明细超过 5000 行，请缩短导出时间范围"
    private const val BAD_HEADER = "未找到微信或支付宝交易明细表头，请选择原始 CSV 或 XLSX 账单"
    private const val BAD_CSV = "CSV 格式不完整，请重新导出原始明细"
    private const val BAD_ENCODING = "无法读取编码，请选择 UTF-8 或 GB18030 编码的账单"

    fun parse(bytes: ByteArray): BillCsvResult {
        require(bytes.isNotEmpty()) { "文件为空，请重新选择账单" }
        require(bytes.size <= MAX_BYTES) { "账单超过 4 MB，请缩短导出时间范围" }
        val reader = Reader()
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte()) {
            BillXlsx.read(bytes, reader::accept)
        } else {
            require(0.toByte() !in bytes) { "请先解压账单，再选择 CSV 或 XLSX 文件" }
            val text = try {
                Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
            } catch (_: CharacterCodingException) {
                try {
                    Charset.forName("GB18030").newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
                } catch (_: Exception) {
                    throw IllegalArgumentException(BAD_ENCODING)
                }
            }
            val lines = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
            // 说明区可含逗号、单独的双引号等非 CSV 文本，仅从表头开始做严格解析。
            var start = 0
            val header = lines.lineSequence().take(MAX_PREAMBLE).firstOrNull { line ->
                val match = (line.contains("交易时间") || line.contains("交易创建时间")) &&
                    line.contains("金额") && line.contains("状态") && (',' in line || '\t' in line)
                if (!match) start += line.length + 1
                match
            } ?: throw IllegalArgumentException(BAD_HEADER)
            val delimiter = if (',' in header) ',' else '\t'
            readCsv(lines, start, delimiter, reader::accept)
        }
        return reader.result()
    }

    private fun readCsv(text: String, start: Int, delimiter: Char, accept: (List<String>) -> Unit) {
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        var i = start
        while (i <= text.length) {
            val ch = text.getOrElse(i++) { '\n' }
            when {
                quoted && ch == '"' && text.getOrNull(i) == '"' -> { field.append('"'); i++ }
                quoted && ch == '"' -> { quoted = false; closed = true }
                quoted -> field.append(ch)
                ch == delimiter || ch == '\n' -> {
                    require(row.size < MAX_COLUMNS) { BAD_CSV }
                    row += field.toString().trim()
                    field.clear()
                    closed = false
                    if (ch == '\n') {
                        accept(row)
                        row.clear()
                    }
                }
                closed -> require(ch.isWhitespace()) { BAD_CSV }
                ch == '"' && field.isBlank() -> { field.clear(); quoted = true }
                else -> field.append(ch)
            }
            require(field.length <= MAX_FIELD) { BAD_CSV }
        }
        require(!quoted) { BAD_CSV }
    }

    private class Reader {
        private val rows = mutableListOf<BillRow>()
        private val zone = ZoneId.systemDefault()
        private var skipped = 0
        private var header: Header? = null

        fun accept(fields: List<String>) {
            if (fields.all { it.isBlank() }) return
            val current = header
            if (current == null) {
                if (fields.size >= 5 && fields.any { it == "交易时间" || it == "交易创建时间" }) header = Header(fields)
                return
            }
            require(rows.size + skipped < MAX_ROWS) { TOO_MANY }
            val row = current.parse(fields, zone)
            if (row != null) rows += row else skipped++
        }

        fun result(): BillCsvResult {
            require(header != null) { BAD_HEADER }
            return BillCsvResult(rows, skipped)
        }
    }

    private val dateFormat = DateTimeFormatter.ofPattern("uuuu-M-d H:mm[:ss]", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)
    private val success = setOf("支付成功", "交易成功", "已付款", "已支付", "扣款成功", "对方已收钱", "对方已收款", "转账成功")
    private val excluded = Regex("退款|退回|退还|撤销|取消|失败|还款|提现|充值到余额|转入余额宝|零钱通转入")
    private val money = Regex("[¥￥]?\\s*([0-9]{1,7}|[0-9]{1,3}(?:,[0-9]{3}){1,2})(?:\\.([0-9]{1,2}))?元?")
    private val space = Regex("\\s+")

    private fun cents(value: String): Long? {
        val match = money.matchEntire(value) ?: return null
        val whole = match.groupValues[1].replace(",", "").toLong()
        return whole * 100 + match.groupValues[2].padEnd(2, '0').toLong()
    }

    private class Header(columns: List<String>) {
        private val names = columns.map { it.replace('（', '(').replace('）', ')').replace(" ", "") }
        private fun index(vararg options: String): Int {
            val matches = names.indices.filter { names[it] in options }
            require(matches.size <= 1) { BAD_HEADER }
            return matches.firstOrNull() ?: -1
        }
        private val time = index("交易时间", "交易创建时间")
        private val paid = index("付款时间")
        private val direction = index("收/支", "收支", "收支类型")
        private val status = index("当前状态", "交易状态")
        private val amount = index("金额(元)", "金额", "交易金额(元)", "交易金额")
        private val merchant = index("交易对方", "商户名称")
        private val kind = index("交易类型", "交易分类", "类型")
        private val refund = index("成功退款(元)", "退款金额(元)", "退款金额")
        private val orderId = index("交易单号", "交易号", "交易订单号")
        private val channel = when (names.getOrNull(status)) {
            "当前状态" -> "wechat"
            "交易状态" -> "alipay"
            else -> throw IllegalArgumentException(BAD_HEADER)
        }

        init {
            require(minOf(time, direction, amount, merchant) >= 0) { BAD_HEADER }
        }

        fun parse(fields: List<String>, zone: ZoneId): BillRow? {
            fun cell(i: Int) = fields.getOrNull(i).orEmpty()
            if (fields.size > names.size && fields.drop(names.size).any { it.isNotBlank() }) return null
            if (cell(direction) != "支出" || cell(status) !in success || excluded.containsMatchIn(cell(kind))) return null
            if (refund >= 0 && cell(refund) !in listOf("", "/", "-") && cents(cell(refund)) != 0L) return null
            val value = cents(cell(amount))?.takeIf { it in 1L..200_000_000L } ?: return null
            val date = cell(paid).ifBlank { cell(time) }.replace('/', '-').replace('T', ' ')
            val at = try {
                LocalDateTime.parse(date, dateFormat).atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeException) {
                return null
            }
            val name = cell(merchant).replace(space, " ").takeUnless { it == "/" || it == "-" }.orEmpty()
            val id = cell(orderId).takeUnless { it == "/" || it == "-" }.orEmpty()
            if (id.length > 128 || name.length > 256 || at <= 0L) return null
            return BillRow(channel, value, name, at, id)
        }
    }
}
