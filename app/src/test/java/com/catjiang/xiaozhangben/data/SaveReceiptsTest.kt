package com.catjiang.xiaozhangben.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveReceiptsTest {
    private val saved = ExpenseSave.Saved(id = 8L, amount = 1880L, edited = false)

    @Test
    fun `空批次和全部冲突的批次没有成功回执`() {
        val bills = InsertedBills()
        assertNull(bills.result())
        bills.add(-1L, 500L)
        bills.add(-1L, 900L)
        assertNull(bills.result())
    }

    @Test
    fun `混合批次只累计实际写入的笔数与金额并保留最后一个有效编号`() {
        val bills = InsertedBills()
        bills.add(-1L, 1000L)
        bills.add(saved.id, saved.amount)
        assertEquals(saved, bills.result())
        bills.add(12L, 250L)
        bills.add(-1L, 8888L)
        assertEquals(ExpenseSave.Saved(12L, 2130L, edited = false, count = 2), bills.result())
    }

    @Test(expected = ArithmeticException::class)
    fun `批次金额超出分的取值范围时禁止回绕为负数`() {
        val bills = InsertedBills()
        bills.add(1L, Long.MAX_VALUE)
        bills.add(2L, 1L)
    }

    @Test
    fun `同一结果连续入队也有两次独立的成功反馈`() {
        val queue = SaveReceipts()
        assertNull(queue.current.value)
        queue.enqueue(saved)
        val first = checkNotNull(queue.current.value)
        queue.enqueue(saved)
        assertSame(first, queue.current.value)
        assertTrue(first.claimFeedback())
        queue.finish(first)
        val second = checkNotNull(queue.current.value)
        assertNotSame(first, second)
        assertEquals(saved, second.saved)
        assertTrue(second.claimFeedback())
        queue.finish(second)
        assertNull(queue.current.value)
    }

    @Test
    fun `旧动画再次结束时不会提前移除下一条相同回执`() {
        val queue = SaveReceipts()
        queue.enqueue(saved)
        val first = checkNotNull(queue.current.value)
        queue.enqueue(saved)
        queue.finish(first)
        val second = checkNotNull(queue.current.value)
        queue.finish(first)
        assertSame(second, queue.current.value)
        assertTrue(second.claimFeedback())
    }

    @Test
    fun `页面重新挂载仍显示队首且不会再次派发音效和震动`() {
        val queue = SaveReceipts()
        queue.enqueue(saved)
        val original = checkNotNull(queue.current.value)
        assertTrue(original.claimFeedback())
        val restored = checkNotNull(queue.current.value)
        assertSame(original, restored)
        assertFalse(restored.claimFeedback())
    }

    @Test
    fun `手动保存与自动确认按写入顺序展示并保留各自来源`() {
        val queue = SaveReceipts()
        queue.enqueue(saved, fromForm = true)
        queue.enqueue(saved.copy(id = 9L))
        queue.enqueue(saved.copy(id = 10L), fromForm = true)
        for ((id, fromForm) in listOf(8L to true, 9L to false, 10L to true)) {
            val head = checkNotNull(queue.current.value)
            assertEquals(id, head.saved.id)
            assertEquals(fromForm, head.fromForm)
            queue.finish(head)
        }
        assertNull(queue.current.value)
    }

    @Test
    fun `编辑保留修改回执且不影响后续新增的音效和震动`() {
        val queue = SaveReceipts()
        queue.enqueue(saved.copy(edited = true), fromForm = true)
        queue.enqueue(saved)
        val edited = checkNotNull(queue.current.value)
        assertTrue(edited.saved.edited)
        assertFalse(edited.claimFeedback())
        queue.finish(edited)
        assertTrue(checkNotNull(queue.current.value).claimFeedback())
    }
}
