package com.catjiang.xiaozhangben.data

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 文件提供方可能拒绝打开流。所有打开、读写和关闭操作统一在 IO 线程完成。 */
internal class BackupFiles(private val dispatcher: CoroutineDispatcher = Dispatchers.IO) {
    suspend fun read(open: () -> InputStream?): String = withContext(dispatcher) {
        val input = open() ?: throw IOException("无法读取所选文件")
        input.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    suspend fun write(text: String, open: () -> OutputStream?) = withContext(dispatcher) {
        val output = open() ?: throw IOException("无法写入所选位置")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }
}
