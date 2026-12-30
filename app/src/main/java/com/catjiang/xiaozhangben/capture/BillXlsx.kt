package com.catjiang.xiaozhangben.capture

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.math.RoundingMode
import java.nio.ByteBuffer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

/** 仅接受单工作表的普通 XLSX。无解压落盘，不求值公式，不解析关系或加载外部资源。 */
internal object BillXlsx {
    private const val BAD_FILE = "请先解压账单，再选择 CSV 或单工作表 XLSX 明细"
    private const val LIMIT = "工作簿过大，请缩短导出时间范围"
    private const val WORKBOOK = "xl/workbook.xml"
    private const val STRINGS = "xl/sharedStrings.xml"
    private const val SHEET = "xl/worksheets/sheet1.xml"
    private const val MAX_EXPANDED = 12 * 1024 * 1024

    fun read(bytes: ByteArray, accept: (List<String>) -> Unit) {
        try {
            val parts = readParts(bytes)
            val workbook = Workbook()
            parse(parts[WORKBOOK] ?: error(BAD_FILE), workbook)
            require(workbook.sheets == 1) { BAD_FILE }
            val strings = SharedStrings()
            parts[STRINGS]?.let { parse(it, strings) }
            parse(parts[SHEET] ?: error(BAD_FILE), Sheet(strings.items, accept))
        } catch (e: IllegalArgumentException) {
            // 外部文件的异常信息不进入界面。
            if (e.message in setOf(LIMIT, BillCsv.TOO_MANY)) throw e
            throw IllegalArgumentException(BAD_FILE)
        } catch (_: Exception) {
            throw IllegalArgumentException(BAD_FILE)
        }
    }

    private fun readParts(bytes: ByteArray): Map<String, ByteArray> {
        val parts = mutableMapOf<String, ByteArray>()
        val buffer = ByteArray(8192)
        var remaining = MAX_EXPANDED
        var count = 0
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val name = zip.nextEntry?.name ?: break
                require(++count <= 64) { LIMIT }
                require(name !in parts && (!name.startsWith("xl/worksheets/sheet") || name == SHEET)) { BAD_FILE }
                val output = if (name == WORKBOOK || name == STRINGS || name == SHEET) ByteArrayOutputStream() else null
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    remaining -= n
                    require(remaining >= 0) { LIMIT }
                    output?.write(buffer, 0, n)
                }
                if (output != null) parts[name] = output.toByteArray()
            }
        }
        return parts
    }

    private fun parse(bytes: ByteArray, handler: Handler) {
        // 固定为解码后的 UTF-8 字符流，禁止 DTD、实体声明（含外部实体）和 CDATA。
        // Android 的 SAX 实现不一定支持 disallow-doctype-decl 选项。
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        require("<!" !in text) { BAD_FILE }
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = true }
        factory.newSAXParser().parse(InputSource(StringReader(text)), handler)
    }

    private abstract class Handler : DefaultHandler() {
        private var depth = 0
        protected val text = StringBuilder()
        protected var reading = false
        final override fun resolveEntity(publicId: String?, systemId: String?): InputSource = error(BAD_FILE)
        final override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            require(++depth <= 48) { LIMIT }
            start(localName, attributes)
        }
        final override fun endElement(uri: String, localName: String, qName: String) {
            end(localName)
            depth--
        }
        final override fun characters(ch: CharArray, start: Int, length: Int) {
            if (reading) {
                require(text.length + length <= BillCsv.MAX_FIELD) { LIMIT }
                text.appendRange(ch, start, start + length)
            }
        }
        abstract fun start(name: String, attrs: Attributes)
        open fun end(name: String) {}
    }

    private class Workbook : Handler() {
        var sheets = 0
        override fun start(name: String, attrs: Attributes) {
            if (name == "sheet") sheets++
            if (name == "workbookPr") require(attrs.getValue("", "date1904") in listOf(null, "0", "false")) { BAD_FILE }
        }
    }

    private class SharedStrings : Handler() {
        val items = mutableListOf<String>()
        override fun start(name: String, attrs: Attributes) {
            if (name == "si") text.clear()
            if (name == "t") reading = true
        }
        override fun end(name: String) {
            if (name == "t") reading = false
            if (name == "si") {
                require(items.size < 100_000) { LIMIT }
                items += text.toString().trim()
            }
        }
    }

    private class Sheet(private val strings: List<String>, private val accept: (List<String>) -> Unit) : Handler() {
        private val row = mutableListOf<String>()
        private var count = 0
        private var type: String? = null
        private var dates: Set<Int> = emptySet()
        override fun start(name: String, attrs: Attributes) {
            when (name) {
                "row" -> {
                    require(++count <= BillCsv.MAX_ROWS + BillCsv.MAX_PREAMBLE) { BillCsv.TOO_MANY }
                    row.clear()
                }
                "c" -> {
                    type = attrs.getValue("", "t")
                    text.clear()
                    // 空单元格常被省略，按 A1 坐标补齐，避免错列。
                    val letters = attrs.getValue("", "r")?.takeWhile { it in 'A'..'Z' }
                    if (letters != null) {
                        require(letters.length in 1..2) { BAD_FILE }
                        val index = letters.fold(0) { n, ch -> n * 26 + (ch - 'A' + 1) } - 1
                        require(index in row.size until BillCsv.MAX_COLUMNS) { BAD_FILE }
                        while (row.size < index) row += ""
                    }
                    require(row.size < BillCsv.MAX_COLUMNS) { LIMIT }
                }
                "f" -> error(BAD_FILE)
                "v", "t" -> reading = true
            }
        }

        override fun end(name: String) {
            when (name) {
                "v", "t" -> reading = false
                "c" -> {
                    val raw = text.toString().trim()
                    row += when {
                        raw.isEmpty() -> ""
                        type == "s" -> strings[raw.toInt()]
                        (type == "n" || type == null) && row.size in dates -> excelTime(raw)
                        else -> raw
                    }
                }
                "row" -> {
                    if (dates.isEmpty() && ("交易时间" in row || "交易创建时间" in row)) {
                        dates = row.indices.filter { row[it] in listOf("付款时间", "交易时间", "交易创建时间") }.toSet()
                    }
                    accept(row)
                }
            }
        }
    }

    private val base = LocalDateTime.of(1899, 12, 30, 0, 0)
    private val format = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
    private fun excelTime(raw: String): String {
        if (raw.length !in 1..24 || raw.any { it !in '0'..'9' && it != '.' }) return raw
        val serial = raw.toBigDecimalOrNull() ?: return raw
        if (serial < 25569.toBigDecimal() || serial >= 100000.toBigDecimal()) return raw
        val seconds = serial.multiply(86400.toBigDecimal()).setScale(0, RoundingMode.HALF_UP).longValueExact()
        return base.plusSeconds(seconds).format(format)
    }
}
