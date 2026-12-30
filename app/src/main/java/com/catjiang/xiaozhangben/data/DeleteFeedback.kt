package com.catjiang.xiaozhangben.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** 仅在软删除实际改变一行后发送。没有前台订阅者时丢弃，重建页面也不会重播旧声音。 */
internal class DeleteFeedback {
    private val deleted = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val events = deleted.asSharedFlow()

    suspend fun delete(write: suspend () -> Int) {
        if (write() > 0) deleted.emit(Unit)
    }
}
