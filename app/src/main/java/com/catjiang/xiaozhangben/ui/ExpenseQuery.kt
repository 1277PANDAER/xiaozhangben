package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Category
import com.catjiang.xiaozhangben.data.Tx

/** 数字同时匹配文本和精确金额；带货币符号时只按金额查询。 */
private class ExpenseQuery(raw: String) {
    private val text = raw.trim()
    private val marked = text.startsWith('¥') || text.startsWith('￥') || text.endsWith('元')
    private val cents = parseCents(text.removePrefix("¥").removePrefix("￥").removeSuffix("元").trim())
    fun matches(t: Tx, category: String?) = text.isNotEmpty() &&
        (t.amount == cents || (!(marked && cents != null) && (t.note.contains(text, true) || category?.contains(text, true) == true)))
}

internal fun txMatchesQuery(t: Tx, q: String, catName: String?) = ExpenseQuery(q).matches(t, catName)

internal fun searchExpenses(txs: List<Tx>, q: String, cats: Map<String, Category>, window: LongRange?): List<Tx> {
    if (q.isBlank()) return emptyList()
    val query = ExpenseQuery(q)
    return txs.filter { it.type == 0 && it.deletedAt == null && (window == null || it.at in window) &&
        query.matches(it, cats[it.catId]?.name) }
}

internal fun sortedExpenses(txs: List<Tx>, mode: Int): List<Tx> = when (mode) {
    1 -> txs.sortedWith(compareByDescending<Tx> { it.amount }.thenByDescending { it.at })
    2 -> txs.sortedWith(compareBy<Tx> { it.amount }.thenByDescending { it.at })
    else -> txs.sortedByDescending { it.at }
}
