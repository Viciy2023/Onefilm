package com.onefilm.android.tv.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * TV / LITE 自定义本地壁纸存储（壁纸 value = 6）。
 *
 * 用户通过系统选图器挑选图片后，解码并按屏幕最大边（默认 2560px）下采样压缩为高质量 JPEG
 * 保存到应用私有目录 `files/wallpapers/custom_wallpaper.img`。
 * 使用独立文件名，绝不覆盖网络壁纸（value = 5）的 `Path.wallCache()`，来回切换互不丢失。
 */
object CustomWallpaperStore {

    private const val MAX_BYTES = 80L * 1024 * 1024

    fun imageFile(context: Context): File {
        val dir = File(context.filesDir, "wallpapers")
        return File(dir, "custom_wallpaper.img")
    }

    /** 与 [imageFile] 相同（保留别名便于语义调用）。 */
    fun cacheFile(context: Context): File = imageFile(context)

    fun hasImage(context: Context): Boolean {
        val f = imageFile(context)
        return f.isFile && f.length() > 0L
    }

    /** 计算采样倍数，保证解码后宽高都不超过 [maxDim]（纯函数，便于单测）。 */
    @JvmStatic
    fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0 || maxDim <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= maxDim || height / (sample * 2) >= maxDim) {
            sample *= 2
        }
        // 如果原图明显超过 maxDim 但不是 2 的幂次余量，确保上采样后不超限
        while (width / sample > maxDim || height / sample > maxDim) {
            sample += 1
        }
        return sample.coerceAtLeast(1)
    }

    /** 自定义壁纸（wall=6）固定为静态图片类型 0；网络壁纸（wall=5）沿用外部类型。 */
    @JvmStatic
    fun wallTypeFor(wall: Int, externalWallType: Int): Int =
        if (wall == 5) externalWallType.coerceIn(0, 2) else 0

    /** 循环切换范围扩展到 0..6（6 = 自定义壁纸）。 */
    @JvmStatic
    fun nextCycleWallpaper(current: Int): Int = ((current + 1) % 7 + 7) % 7

    /**
     * 从系统选图 Uri 读取图片并持久化到私有目录。
     * @return Pair(是否成功, 失败原因文案)
     */
    fun saveFromUri(context: Context, uri: Uri): Pair<Boolean, String?> {
        val resolver = context.contentResolver
        // 1) 先检查声明大小（部分 provider 返回 null，允许继续）
        runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val sz = pfd.statSize
                if (sz > MAX_BYTES) throw IllegalArgumentException("图片过大（超过 80MB）")
            }
        }
        // 2) 读字节并校验大小与可解码性
        val bytes = try {
            resolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_BYTES) return false to "图片过大（超过 80MB）"
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return false to "无法读取所选图片"
        } catch (e: Exception) {
            return false to (e.message ?: "读取图片失败")
        }
        if (bytes.isEmpty()) return false to "所选图片为空文件"

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return false to "无法识别该图片，请选择 JPG / PNG / WebP 图片"
        }

        val screenMax = runCatching {
            maxOf(ResUtil.getScreenWidth(), ResUtil.getScreenHeight()).coerceIn(1920, 2560)
        }.getOrDefault(2560)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, screenMax)
        }
        val decoded = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (e: OutOfMemoryError) {
            null
        } ?: return false to "图片解码失败，内存不足"

        val target = imageFile(context)
        val tmp = File(target.parentFile, target.name + ".tmp")
        return try {
            target.parentFile?.mkdirs()
            FileOutputStream(tmp).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 95, fos)
                fos.flush()
            }
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) error("保存图片失败")
            }
            Pair(true, null)
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            Pair(false, e.message ?: "保存图片失败")
        } finally {
            runCatching { decoded.recycle() }
        }
    }

    /** 加载设置页缩略图（下采样解码，避免大图占内存）。 */
    fun loadPreviewBitmap(context: Context, maxDim: Int = 480): Bitmap? {
        val f = imageFile(context)
        if (!f.isFile || f.length() <= 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            }
            FileInputStream(f).use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
}
