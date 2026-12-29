package com.onefilm.android.tv.composebridge

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter

/**
 * 二维码批量像素渲染工具：替代逐像素 setPixel 的百万次 JNI 调用。
 * 编码参数与原 AppSettingsDataSource.qrBitmap 完全一致（UTF-8、MARGIN=1、QR_CODE）。
 */
object QrCodeRenderer {

    /** 纯计算部分：生成 ZXing BitMatrix 对应的行优先 ARGB 像素数组（不依赖 Android 运行时，便于 JVM 单测）。 */
    @JvmStatic
    fun renderPixels(content: String, size: Int): IntArray {
        require(size > 0) { "size must be > 0" }
        val hints = hashMapOf<EncodeHintType, Any>(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1,
        )
        val matrix = MultiFormatWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            size,
            size,
            hints,
        )
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val rowOffset = y * size
            for (x in 0 until size) {
                pixels[rowOffset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return pixels
    }

    /** 一次 setPixels 批量写入生成 Bitmap。 */
    @JvmStatic
    fun render(content: String, size: Int): Bitmap {
        val pixels = renderPixels(content, size)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        return bitmap
    }
}
