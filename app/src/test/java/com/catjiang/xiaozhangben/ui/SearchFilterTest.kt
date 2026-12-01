package com.catjiang.xiaozhangben.ui

import com.catjiang.xiaozhangben.data.Tx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 主页搜索过滤规则的单测：备注/分类名包含关键字即命中，忽略大小写。 */
class SearchFilterTest {

    private fun tx(note: String, catId: String = "e1") =
        Tx(catId = catId, amount = 100, note = note, at = 0L, created = 0L)

    @Test
    fun chineseSubstringMatches() {
        val notes = listOf("鸡蛋加面", "鸡蛋，红薯，玉米", "鸡蛋", "小面", "话费")
        val hits = notes.filter { txMatchesQuery(tx(it), "鸡蛋", "吃饭") }
        assertEquals(3, hits.size)
        assertTrue(hits.contains("鸡蛋"))
    }

    @Test
    fun ignoreCase() {
        assertTrue(txMatchesQuery(tx("Tiny Glade"), "tiny", "娱乐"))
        assertTrue(txMatchesQuery(tx("neo7屏幕总成"), "NEO", "数码"))
    }

    @Test
    fun matchesCategoryName() {
        assertTrue(txMatchesQuery(tx("随便写的备注"), "吃饭", "吃饭"))
        assertFalse(txMatchesQuery(tx("随便写的备注"), "交通", "吃饭"))
    }

    @Test
    fun blankQueryMatchesNothing() {
        assertFalse(txMatchesQuery(tx("鸡蛋"), "", "吃饭"))
        assertFalse(txMatchesQuery(tx("鸡蛋"), "   ", "吃饭"))
    }

    @Test
    fun missReturnsFalse() {
        assertFalse(txMatchesQuery(tx("小面2两"), "鸡蛋", "吃饭"))
    }
}
