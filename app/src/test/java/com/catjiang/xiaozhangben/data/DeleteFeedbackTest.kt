package com.catjiang.xiaozhangben.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class DeleteFeedbackTest {
    @Test fun `写入完成后才发出一次删除事件`() = runBlocking {
        val feedback = DeleteFeedback()
        var count = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        feedback.delete {
            yield()
            assertEquals(0, count)
            1
        }
        yield()
        assertEquals(1, count)
        collector.cancelAndJoin()
    }

    @Test fun `无匹配行和重复软删除不会发出声音事件`() = runBlocking {
        val feedback = DeleteFeedback()
        var count = 0
        var active = true
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        repeat(3) { feedback.delete { if (active) { active = false; 1 } else 0 } }
        yield()
        assertEquals(1, count)
        collector.cancelAndJoin()
    }

    @Test fun `写入失败不会产生成功反馈`() = runBlocking {
        val feedback = DeleteFeedback()
        var count = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        try {
            feedback.delete { throw IllegalStateException("fake database failure") }
            throw AssertionError("expected failure")
        } catch (_: IllegalStateException) { }
        yield()
        assertEquals(0, count)
        collector.cancelAndJoin()
    }

    @Test fun `新订阅者不会重播先前删除或离开页面期间的事件`() = runBlocking {
        val feedback = DeleteFeedback()
        feedback.delete { 1 }
        var count = 0
        var collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        yield()
        assertEquals(0, count)
        feedback.delete { 1 }
        yield()
        assertEquals(1, count)
        collector.cancelAndJoin()
        feedback.delete { 1 }
        collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        yield()
        assertEquals(1, count)
        collector.cancelAndJoin()
    }

    @Test fun `连续删除不同账单各发送一次事件`() = runBlocking {
        val feedback = DeleteFeedback()
        var count = 0
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { feedback.events.collect { count++ } }
        repeat(3) { feedback.delete { 1 } }
        yield()
        assertEquals(3, count)
        collector.cancelAndJoin()
    }
}
