package com.catjiang.xiaozhangben.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BillCsvTest {
    private val wx = "交易时间,交易类型,交易对方,商品,收/支,金额(元),支付方式,当前状态,交易单号,商户单号,备注"
    private val ali = "交易时间,交易分类,交易对方,对方账号,商品说明,收/支,金额,收/付款方式,交易状态,交易订单号,商家订单号,备注,"
    private val time = "2026-12-26 09:05:03"
    private val epoch = LocalDateTime.of(2026, 12, 26, 9, 5, 3).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val expense = "$time,商户消费,测试药房,药品,支出,￥12.30,零钱,支付成功,0001234567890123456789\t,A123,/"
    private fun parse(text: String) = BillCsv.parse(text.toByteArray())
    private fun reject(bytes: ByteArray) {
        val error = assertThrows(IllegalArgumentException::class.java) { BillCsv.parse(bytes) }
        assertTrue(!error.message.isNullOrBlank())
    }

    @Test fun wechatMultilineWithBOM() {
        val input = "\uFEFF微信支付账单明细\r\n共2笔,仅用于测试\r\n$wx\r\n" +
            "$time,商户消费,\"小街,\"\"咖啡\"\"\",\"第一行\r\n第二行\",支出,\"¥1,234.50\",零钱,支付成功,001\t,001,/\r\n" + expense
        val result = parse(input)
        assertEquals(0, result.skipped)
        assertEquals(BillRow("wechat", 123450, "小街,\"咖啡\"", epoch, "001"), result.rows.first())
        assertEquals(BillRow("wechat", 1230, "测试药房", epoch, "0001234567890123456789"), result.rows.last())
    }

    @Test fun alipayGB18030WithPreambleAndTabPadding() {
        val input = "支付宝交易明细\n-----\n$ali\n2026/12/26 9:05:03,餐饮美食,面馆,/,面,支出,8.5,余额,交易成功,000012\t,ABC,/,\n"
        val result = BillCsv.parse(input.toByteArray(Charset.forName("GB18030")))
        assertEquals(BillRow("alipay", 850, "面馆", epoch, "000012"), result.rows.single())
    }

    @Test fun legacyAlipayPaidTimeAndRefundChecks() {
        val input = "交易号,商家订单号,交易创建时间,付款时间,交易对方,金额（元）,收/支,交易状态,成功退款（元）\n" +
            "A1,B1,2026-12-24 08:00:00,$time,书店,19,支出,交易成功,0.00\n" +
            "A2,B2,$time,$time,酒店,19,支出,交易成功,3.00\n"
        val result = parse(input)
        assertEquals(BillRow("alipay", 1900, "书店", epoch, "A1"), result.rows.single())
        assertEquals(1, result.skipped)
    }

    @Test fun tabSeparatedNoOrderNumber() {
        val input = "交易时间\t交易对方\t收/支\t金额(元)\t当前状态\n2026-12-26 9:05\t地铁\t支出\t2\t扣款成功"
        assertEquals(BillRow("wechat", 200, "地铁", epoch - 3000, ""), parse(input).rows.single())
    }

    @Test fun rejectNonExpensesAndInvalidRecords() {
        val invalid = listOf(
            expense.replace("支出", "收入"), expense.replace("支出", "不计收支"),
            expense.replace("商户消费", "退款"), expense.replace("商户消费", "信用卡还款"),
            expense.replace("支付成功", "已退款(￥1.00)"), expense.replace("支付成功", "已撤销"),
            expense.replace("支付成功", "交易关闭"), expense.replace("支付成功", "未知"),
            expense.replace("支付成功", "交易失败"), expense.replace("支付成功", "待付款"),
            expense.replace("12-26", "02-30"), expense.replace("12.30", "12.301"),
            expense.replace("12.30", "0"), expense.replace("12.30", "-10"),
            expense.replace("12.30", "1E3"), expense.replace("12.30", "2000000.01"),
            expense.replace("￥12.30", "\"￥12,3.00\"")
        )
        val result = parse((listOf(wx) + invalid).joinToString("\n"))
        assertTrue(result.rows.isEmpty())
        assertEquals(invalid.size, result.skipped)
    }

    @Test fun rejectsCorruptOrOversizeFiles() {
        reject(byteArrayOf())
        reject("任意表头,金额,收支".toByteArray())
        reject("$wx\n$time,消费,\"未闭合".toByteArray())
        reject(("$wx\n" + "交易\n".repeat(BillCsv.MAX_ROWS + 1)).toByteArray())
        reject(ByteArray(BillCsv.MAX_BYTES + 1))
        reject(zip(mapOf("明细.csv" to wx)))
        reject(byteArrayOf(0, 1, 2))
    }

    private fun zip(parts: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            parts.forEach { (path, text) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private val workbook = "<workbook><sheets><sheet name=\"明细\"/></sheets></workbook>"
    private val sheet = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData><row><c t=\"inlineStr\"><is><t>微信账单</t></is></c></row>" +
        "<row>" + wx.split(',').indices.joinToString("") { "<c t=\"s\"><v>$it</v></c>" } + "</row>" +
        "<row><c r=\"A3\"><v>46023.5</v></c>" +
        "<c r=\"C3\" t=\"inlineStr\"><is><r><t>面</t></r><r><t>馆</t></r></is></c>" +
        "<c r=\"E3\" t=\"s\"><v>11</v></c><c r=\"F3\" t=\"n\"><v>1.23</v></c>" +
        "<c r=\"H3\" t=\"s\"><v>12</v></c><c r=\"I3\" t=\"s\"/></row></sheetData></worksheet>"

    private fun excel(data: String = sheet, book: String = workbook) = zip(mapOf(
        "xl/workbook.xml" to book,
        "xl/sharedStrings.xml" to "<sst>" + (wx.split(',') + listOf("支出", "支付成功"))
            .joinToString("") { "<si><t>$it</t></si>" } + "</sst>",
        "xl/worksheets/sheet1.xml" to data
    ))

    @Test fun xlsxDatesAndSparseColumns() {
        val expected = LocalDateTime.of(2026, 1, 1, 12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(BillRow("wechat", 123, "面馆", expected, ""), BillCsv.parse(excel()).rows.single())
    }

    @Test fun rejectsUnsupportedWorkbooks() {
        reject(excel("<!DOCTYPE worksheet>" + sheet))
        reject(excel(sheet.replace("<v>1.23", "<f>1+1</f><v>1.23")))
        reject(excel(sheet.replace("C3", "ZZZ3")))
        reject(excel(book = workbook.replace("<sheets>", "<sheets><sheet/>")))
        reject(excel(book = workbook.replace("<sheets>", "<workbookPr date1904=\"1\"/><sheets>")))
    }
}
