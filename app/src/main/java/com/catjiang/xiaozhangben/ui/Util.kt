package com.catjiang.xiaozhangben.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun money(cents: Long): String {
    val v = if (cents < 0) -cents else cents
    val s = when {
        v % 100 == 0L -> (v / 100).toString()
        v % 10 == 0L -> String.format(Locale.CHINA, "%.1f", v / 100.0)
        else -> String.format(Locale.CHINA, "%.2f", v / 100.0)
    }
    return (if (cents < 0) "-" else "") + "¥" + s
}

/**
 * 金额列专用：固定两位小数，让同一列的金额小数点对齐、便于纵向扫视比较。
 * 汇总大数字仍用 money()（紧凑格式，避免 ¥6200.00 这种冗长写法）。
 */
fun moneyAligned(cents: Long): String {
    val v = if (cents < 0) -cents else cents
    return (if (cents < 0) "-" else "") + "¥" + String.format(Locale.CHINA, "%.2f", v / 100.0)
}

fun amountText(cents: Long): String {
    val v = if (cents < 0) -cents else cents
    return when {
        v % 100 == 0L -> (v / 100).toString()
        v % 10 == 0L -> String.format(Locale.CHINA, "%.1f", v / 100.0)
        else -> String.format(Locale.CHINA, "%.2f", v / 100.0)
    }
}

fun dayStart(t: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun dayEnd(t: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    c.set(Calendar.HOUR_OF_DAY, 23)
    c.set(Calendar.MINUTE, 59)
    c.set(Calendar.SECOND, 59)
    c.set(Calendar.MILLISECOND, 999)
    return c.timeInMillis
}

fun hourOf(t: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = t; return c.get(Calendar.HOUR_OF_DAY)
}

fun minuteOf(t: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = t; return c.get(Calendar.MINUTE)
}

fun secondOf(t: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = t; return c.get(Calendar.SECOND)
}

fun combine(date: Long, h: Int, m: Int, s: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = date
    c.set(Calendar.HOUR_OF_DAY, h)
    c.set(Calendar.MINUTE, m)
    c.set(Calendar.SECOND, s)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun fmtDateCN(t: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return "${c.get(Calendar.YEAR)}年${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日"
}

fun fmtDateTime(t: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return fmtDateCN(t) + String.format(Locale.CHINA, " %02d:%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
}

fun fmtHM(t: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return String.format(Locale.CHINA, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

fun fmtHMS(t: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return String.format(Locale.CHINA, "%02d:%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
}

/** 月-日，用于「按金额排序」时每行补上日期（该模式不再按天分组） */
fun fmtMD(t: Long): String {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return String.format(Locale.CHINA, "%02d-%02d", c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

fun dayLabel(t: Long): String {
    val d = dayStart(t)
    val today = dayStart(System.currentTimeMillis())
    val diff = Math.round((today - d).toDouble() / 86400000.0)
    if (diff == 0L) return "今天"
    if (diff == 1L) return "昨天"
    val c = Calendar.getInstance()
    c.timeInMillis = t
    val wd = "一二三四五六日"
    val idx = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
    return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 周${wd[idx]}"
}

fun todayLabel(): String {
    val c = Calendar.getInstance()
    val wd = "一二三四五六日"
    val idx = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
    return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 · 周${wd[idx]}"
}

fun backupFileName(): String {
    val s = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA)
    return "xiaozhangben-backup-${s.format(Date())}.json"
}

fun weekStart(): Long {
    val c = Calendar.getInstance()
    c.firstDayOfWeek = Calendar.MONDAY
    c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    return dayStart(c.timeInMillis)
}

fun monthStart(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.DAY_OF_MONTH, 1)
    return dayStart(c.timeInMillis)
}

fun yearStart(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.DAY_OF_YEAR, 1)
    return dayStart(c.timeInMillis)
}

/** 保留原输入，不丢高位或四舍五入；只有余额允许负数。 */
private val amountPattern = Regex("""(?:[0-9]{1,7}(?:\.[0-9]{0,2})?|\.[0-9]{1,2})""")
internal fun parseCents(raw: String, signed: Boolean = false): Long? {
    val negative = signed && raw.startsWith('-')
    val text = if (negative) raw.drop(1) else raw
    if (!amountPattern.matches(text)) return null
    val whole = text.substringBefore('.').ifEmpty { "0" }.toLong()
    val fraction = text.substringAfter('.', "").padEnd(2, '0').toLong()
    val value = whole * 100L + fraction
    return if (negative) -value else value
}

fun inputFromCents(c: Long): String {
    if (c <= 0) return ""
    val y = c / 100
    val f = c % 100
    return if (f == 0L) y.toString()
    else String.format(Locale.CHINA, "%d.%02d", y, f).trimEnd('0').trimEnd('.')
}
