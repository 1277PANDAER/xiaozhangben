package com.catjiang.xiaozhangben.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 一次实际写入对应一张回执。即使金额和账单相同，不同操作也有独立身份。 */
internal class SaveNotice(val saved: ExpenseSave.Saved, val fromForm: Boolean) {
    private var played = false

    // 配置变化或切回前台可能重新创建弹窗，声音和震动只派发一次。
    @Synchronized
    fun claimFeedback(): Boolean {
        if (saved.edited || played) return false
        played = true
        return true
    }
}

/** 随 ViewModel 存活。只在动画结束后出队，暂时没有前台界面时仍保留队首。 */
internal class SaveReceipts {
    private val waiting = ArrayDeque<SaveNotice>()
    private val head = MutableStateFlow<SaveNotice?>(null)
    val current = head.asStateFlow()

    @Synchronized
    fun enqueue(saved: ExpenseSave.Saved, fromForm: Boolean = false) {
        val notice = SaveNotice(saved, fromForm)
        if (head.value == null) head.value = notice else waiting.addLast(notice)
    }

    @Synchronized
    fun finish(notice: SaveNotice) {
        if (head.value === notice) head.value = waiting.removeFirstOrNull()
    }
}

/** 一次批量确认或恢复只展示一次。Room 的 IGNORE 插入遇到冲突会返回 -1。 */
internal class InsertedBills {
    private var lastId = 0L
    private var cents = 0L
    private var count = 0

    fun add(id: Long, amount: Long) {
        if (id == -1L) return
        lastId = id
        cents = Math.addExact(cents, amount)
        count++
    }

    fun result(): ExpenseSave.Saved? = if (count == 0) null
        else ExpenseSave.Saved(lastId, cents, edited = false, count = count)
}
