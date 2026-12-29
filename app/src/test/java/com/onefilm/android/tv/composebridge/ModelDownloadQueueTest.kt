package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.bridge.ModelDownloadQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 模型下载自动队列纯逻辑测试：同一时间只跑一个，完成后自动接下一个排队任务。 */
class ModelDownloadQueueTest {

    private class FakeHandle(val code: String) : AutoCloseable {
        var done: (Boolean, String?) -> Unit = { _, _ -> }
        var cancelled = false
        override fun close() { cancelled = true }
        fun finish(ok: Boolean = true) { done(ok, null) }
    }

    @Test
    fun runsOneAtATimeAndAutoStartsNextQueued() {
        val handles = LinkedHashMap<String, FakeHandle>()
        val started = ArrayList<String>()
        val queue = ModelDownloadQueue { code, _, onDone ->
            val h = FakeHandle(code).apply { done = onDone }
            handles[code] = h
            started.add(code)
            h
        }
        queue.submit("zh", { _, _ -> }, { _, _ -> })
        queue.submit("en", { _, _ -> }, { _, _ -> })
        queue.submit("ja", { _, _ -> }, { _, _ -> })

        assertEquals(listOf("zh"), started)
        assertEquals(listOf("en", "ja"), queue.queuedCodes.value)

        handles["zh"]!!.finish()
        assertEquals(listOf("zh", "en"), started)
        assertEquals(listOf("ja"), queue.queuedCodes.value)

        handles["en"]!!.finish()
        assertEquals(listOf("zh", "en", "ja"), started)
        assertTrue(queue.queuedCodes.value.isEmpty())
    }

    @Test
    fun duplicateSubmitIgnoredAndCancelQueuedHandleCancelsLaterStart() {
        val handles = LinkedHashMap<String, FakeHandle>()
        val started = ArrayList<String>()
        val queue = ModelDownloadQueue { code, _, onDone ->
            val h = FakeHandle(code).apply { done = onDone }
            handles[code] = h
            started.add(code)
            h
        }
        queue.submit("zh", { _, _ -> }, { _, _ -> })
        queue.submit("zh", { _, _ -> }, { _, _ -> })
        val hEn = queue.submit("en", { _, _ -> }, { _, _ -> })
        queue.submit("en", { _, _ -> }, { _, _ -> })
        assertEquals(listOf("en"), queue.queuedCodes.value)

        // 排队中的取消句柄关闭后，en 不再启动
        hEn.close()
        assertTrue(queue.queuedCodes.value.isEmpty())
        handles["zh"]!!.finish()
        assertEquals(listOf("zh"), started)
    }
}
