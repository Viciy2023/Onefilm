package com.onefilm.android.tv.composebridge

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 二维码批量像素数组：颜色值、行列方向与原 BitMatrix[x,y] 完全一致。 */
class QrCodeRendererTest {

    @Test
    fun pixelsMatchOriginalMatrixCoordinatesAndColors() {
        val content = "http://192.168.1.88:9978/#!/push"
        val size = 160
        val pixels = QrCodeRenderer.renderPixels(content, size)
        assertEquals(size * size, pixels.size)

        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
        )
        val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        var blackCount = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val expected = if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
                assertEquals("pixel($x,$y) 不一致", expected, pixels[y * size + x])
                if (pixels[y * size + x] == 0xFF000000.toInt()) blackCount++
            }
        }
        assertTrue(blackCount > 0 && blackCount < size * size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveSize() {
        QrCodeRenderer.renderPixels("abc", 0)
    }
}
