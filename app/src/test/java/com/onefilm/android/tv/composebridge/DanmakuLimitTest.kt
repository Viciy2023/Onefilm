package com.onefilm.android.tv.composebridge

import androidx.media3.ui.danmaku.DanmakuItem
import androidx.media3.ui.danmaku.DanmakuParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

/** R2D-102 底层：弹幕 XML 响应体限长流式读取与解析条数上限。 */
class DanmakuLimitTest {

    private class CountingInputStream(private val data: ByteArray) : InputStream() {
        var readBytes = 0
            private set
        private var pos = 0

        override fun read(): Int {
            if (pos >= data.size) return -1
            readBytes++
            return data[pos++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (pos >= data.size) return -1
            val n = minOf(len, data.size - pos)
            System.arraycopy(data, pos, b, off, n)
            pos += n
            readBytes += n
            return n
        }
    }

    @Test
    fun readBodyLimitedTruncatesAtMaxBytesWithoutReadingWholeStream() {
        val raw = "a".repeat(10_000).toByteArray(Charsets.UTF_8)
        val stream = CountingInputStream(raw)
        val out = AppDanmakuDataSource.readBodyLimited(stream, 1024)
        assertEquals(1024, out.length)
        // 流式限长：不能先把 10000 字节全读进内存再截断
        assertTrue("流最多只应读到上限附近，实际读了 ${stream.readBytes}", stream.readBytes <= 1024)
    }

    @Test
    fun readBodyLimitedKeepsSmallPayloadAndHandlesEdgeCases() {
        val xml = "<?xml version=\"1.0\"?><i><d p=\"1,1,25,16777215\">弹幕</d></i>"
        assertEquals(xml, AppDanmakuDataSource.readBodyLimited(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), 8 * 1024 * 1024))
        assertEquals("", AppDanmakuDataSource.readBodyLimited(ByteArrayInputStream(ByteArray(100)), 0))
        assertEquals("", AppDanmakuDataSource.readBodyLimited(ByteArrayInputStream(ByteArray(100)), -1))
    }

    @Test
    fun parserStopsAtMaxItemsAndSortsByTime() {
        val sb = StringBuilder("<i>")
        // 倒序时间生成，超出上限 50 条
        for (i in (DanmakuParser.MAX_ITEMS + 50) downTo 1) {
            sb.append("<d p=\"").append(i * 0.1).append(",1,25,16777215\">t").append(i).append("</d>")
        }
        sb.append("</i>")
        val items = DanmakuParser.parseXml(sb.toString())
        assertEquals(DanmakuParser.MAX_ITEMS, items.size)
        for (idx in 1 until items.size) {
            assertTrue(items[idx - 1].timeMs <= items[idx].timeMs)
        }
    }

    @Test
    fun parserKeepsInvalidAndEmptyItemFilteringBehavior() {
        val xml = """
            <i>
              <d p="2.0,1,25,16777215">second</d>
              <d p="bad">broken</d>
              <d p="1.0,1,25,16777215"></d>
              <d p="1.0,99,25,16777215">mode-fallback</d>
            </i>
        """.trimIndent()
        val items: List<DanmakuItem> = DanmakuParser.parseXml(xml)
        assertEquals(2, items.size)
        assertEquals("mode-fallback", items[0].text)
        assertEquals(DanmakuItem.MODE_SCROLL, items[0].mode)
        assertEquals("second", items[1].text)
        assertEquals(0, DanmakuParser.parseXml(null).size)
        assertEquals(0, DanmakuParser.parseXml("").size)
    }
}
