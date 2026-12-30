package com.catjiang.xiaozhangben.data

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class BackupImportSessionTest {
    private val preview = BackupPreview(Backup(), BackupPlan(emptyList(), emptyList(), 0, emptySet()))
    private val result = BackupImportResult(1, 2, 3, 0)

    @Test fun `选择文件只到预览取消不写库`() = runBlocking {
        var writes = 0
        val session = BackupImportSession(this, { preview }, { writes++; result })
        session.inspect { "json" }
        yield()
        assertTrue(session.state.value is BackupImportState.Preview)
        assertEquals(0, writes)
        assertTrue(session.reset())
        assertEquals(BackupImportState.Idle, session.state.value)
        session.confirm()
        yield()
        assertEquals(0, writes)
    }

    @Test fun `无预览或失败时不能写库`() = runBlocking {
        var writes = 0
        val session = BackupImportSession(this, { throw BackupProblem("格式不正确") }, { writes++; result })
        session.confirm()
        session.inspect { "bad" }
        yield()
        assertEquals("格式不正确", (session.state.value as BackupImportState.Failed).message)
        session.confirm()
        yield()
        assertEquals(0, writes)
    }

    @Test fun `读取中阻止重复选择取消和确认`() = runBlocking {
        val gate = CompletableDeferred<String>()
        var reads = 0
        var writes = 0
        val session = BackupImportSession(this, { preview }, { writes++; result })
        session.inspect { reads++; gate.await() }
        session.inspect { reads++; "ignored" }
        assertFalse(session.reset())
        session.confirm()
        yield()
        assertEquals(1, reads)
        assertEquals(0, writes)
        gate.complete("json")
        yield()
        assertTrue(session.state.value is BackupImportState.Preview)
    }

    @Test fun `重复确认和重组只提交一次并保留实际结果`() = runBlocking {
        val gate = CompletableDeferred<BackupImportResult>()
        var writes = 0
        val session = BackupImportSession(this, { preview }, { writes++; gate.await() })
        session.inspect { "json" }; yield()
        session.confirm(); session.confirm()
        assertTrue(session.state.value is BackupImportState.Writing)
        assertFalse(session.reset())
        session.inspect { fail("must not read"); "" }
        yield()
        assertEquals(1, writes)
        gate.complete(result); yield()
        assertEquals(result, (session.state.value as BackupImportState.Complete).result)
        session.confirm(); yield()
        assertEquals(1, writes)
    }

    @Test fun `合并失败保留预览支持重试`() = runBlocking {
        var writes = 0
        val session = BackupImportSession(this, { preview }, {
            if (++writes == 1) throw IllegalStateException("private details")
            result
        })
        session.inspect { "json" }; yield()
        session.confirm(); yield()
        val failed = session.state.value as BackupImportState.Preview
        assertSame(preview, failed.data)
        assertFalse(failed.error.orEmpty().contains("private details"))
        session.confirm(); yield()
        assertEquals(2, writes)
        assertEquals(result, (session.state.value as BackupImportState.Complete).result)
    }

    @Test fun `IO及权限错误展示可操作提示并可重新选文件`() = runBlocking {
        val session = BackupImportSession(this, { preview }, { result })
        session.inspect { throw IOException("private file path") }; yield()
        assertTrue((session.state.value as BackupImportState.Failed).message.contains("访问权限"))
        session.inspect { throw SecurityException("private uri") }; yield()
        assertFalse((session.state.value as BackupImportState.Failed).message.contains("private"))
        session.inspect { "json" }; yield()
        assertTrue(session.state.value is BackupImportState.Preview)
    }
}
