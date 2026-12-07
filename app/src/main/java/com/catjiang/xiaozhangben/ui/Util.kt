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

/** 金额输入：只留数字和一个小数点，最多两位小数、最多 7 位整数 */
fun sanitizeAmount(raw: String): String {
    var s = raw.filter { it.isDigit() || it == '.' }
    val firstDot = s.indexOf('.')
    if (firstDot >= 0) s = s.substring(0, firstDot + 1) + s.substring(firstDot + 1).replace(".", "")
    val dot = s.indexOf('.')
    if (dot >= 0 && s.length - dot - 1 > 2) s = s.substring(0, dot + 3)
    val intLen = if (dot >= 0) dot else s.length
    if (intLen > 7) s = if (dot >= 0) s.substring(intLen - 7) else s.takeLast(7)
    return s
}

fun centsFromInput(s: String): Long {
    if (s.isBlank() || s == ".") return 0L
    val parts = s.split(".")
    val yuan = parts[0].toLongOrNull() ?: 0L
    val frac = (parts.getOrNull(1) ?: "").padEnd(2, '0').take(2).toLongOrNull() ?: 0L
    return yuan * 100 + frac
}

fun inputFromCents(c: Long): String {
    if (c <= 0) return ""
    val y = c / 100
    val f = c % 100
    return if (f == 0L) y.toString()
    else String.format(Locale.CHINA, "%d.%02d", y, f).trimEnd('0').trimEnd('.')
}
