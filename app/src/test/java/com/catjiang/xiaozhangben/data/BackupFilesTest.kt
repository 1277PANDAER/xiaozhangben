package com.catjiang.xiaozhangben.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupFilesTest {
    @Test fun `中文读写在指定后台线程并关闭文件流`() = runBlocking {
        val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "backup-test-io") }.asCoroutineDispatcher()
        try {
            val files = BackupFiles(dispatcher)
            var outputClosed = false
            val output = object : ByteArrayOutputStream() { override fun close() { outputClosed = true; super.close() } }
            files.write("测试账本") { assertTrue(Thread.currentThread().name.startsWith("backup-test-io")); output }
            assertTrue(outputClosed)
            var inputClosed = false
            val input = object : ByteArrayInputStream(output.toByteArray()) { override fun close() { inputClosed = true; super.close() } }
            assertEquals("测试账本", files.read { assertTrue(Thread.currentThread().name.startsWith("backup-test-io")); input })
            assertTrue(inputClosed)
        } finally { dispatcher.close() }
    }

    @Test fun `没有输出流必须失败以免误报导出成功`() = runBlocking {
        try { BackupFiles().write("data") { null }; fail("expected IOException") }
        catch (_: IOException) { }
    }

    @Test fun `没有输入流必须失败以免当作空备份`() = runBlocking {
        try { BackupFiles().read { null }; fail("expected IOException") }
        catch (_: IOException) { }
    }

    @Test fun `写入失败向上传递且仍然关闭流`() = runBlocking {
        var closed = false
        val stream = object : java.io.OutputStream() {
            override fun write(value: Int) { throw IOException("fake full storage") }
            override fun close() { closed = true }
        }
        try { BackupFiles().write("data") { stream }; fail("expected IOException") }
        catch (_: IOException) { }
        assertTrue(closed)
    }

    @Test fun `恰好达到字节上限仍能读取`() = runBlocking {
        val text = " ".repeat(BackupCodec.MAX_BYTES)
        assertEquals(text, BackupFiles().read { ByteArrayInputStream(text.toByteArray()) })
    }

    @Test fun `超限只多读一个字节就失败且关闭流`() = runBlocking {
        var consumed = 0
        var closed = false
        val stream = object : java.io.InputStream() {
            override fun read(): Int { consumed++; return 32 }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                java.util.Arrays.fill(bytes, offset, offset + length, 32.toByte())
                consumed += length
                return length
            }
            override fun close() { closed = true }
        }
        try { BackupFiles().read { stream }; fail("expected BackupProblem") }
        catch (failure: BackupProblem) { assertTrue(failure.message.orEmpty().contains("10 MB")) }
        assertEquals(BackupCodec.MAX_BYTES + 1, consumed)
        assertTrue(closed)
    }

    @Test fun `非法UTF8必须报错不能静默替换备注`() = runBlocking {
        try { BackupFiles().read { ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)) }; fail("expected BackupProblem") }
        catch (failure: BackupProblem) { assertTrue(failure.message.orEmpty().contains("编码")) }
    }

    @Test fun `BOM读入兼容并且读取失败仍关闭流`() = runBlocking {
        assertEquals("中文", BackupFiles().read { ByteArrayInputStream("\uFEFF中文".toByteArray()) })
        var closed = false
        val stream = object : java.io.InputStream() {
            override fun read(): Int { throw IOException("fake read failure") }
            override fun close() { closed = true }
        }
        try { BackupFiles().read { stream }; fail("expected IOException") }
        catch (_: IOException) { }
        assertTrue(closed)
    }

}
