package com.catjiang.xiaozhangben.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 不依赖文件提供方申报的大小，最多多读取一个字节便停止。 */
internal class BackupFiles(private val dispatcher: CoroutineDispatcher = Dispatchers.IO) {
    suspend fun read(open: () -> InputStream?): String = withContext(dispatcher) {
        val input = open() ?: throw IOException("无法读取所选文件")
        input.use {
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = it.read(buffer, 0, minOf(buffer.size, BackupCodec.MAX_BYTES - bytes.size() + 1))
                if (count == -1) break
                if (count == 0) continue
                if (bytes.size() + count > BackupCodec.MAX_BYTES) {
                    throw BackupProblem("备份超过 10 MB，当前版本暂不支持，请保留原文件")
                }
                bytes.write(buffer, 0, count)
            }
            try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes.toByteArray())).toString().removePrefix("\uFEFF")
            } catch (_: java.nio.charset.CharacterCodingException) {
                throw BackupProblem("文件编码不正确，请选择小账本导出的 UTF-8 JSON 备份")
            }
        }
    }

    suspend fun write(text: String, open: () -> OutputStream?) = withContext(dispatcher) {
        val output = open() ?: throw IOException("无法写入所选位置")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }
}
