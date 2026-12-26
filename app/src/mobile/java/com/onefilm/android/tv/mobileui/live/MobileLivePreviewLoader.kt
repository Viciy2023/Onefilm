package com.onefilm.android.tv.mobileui.live

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.onefilm.android.tv.bean.Channel
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.ArrayDeque
import java.util.concurrent.Executors

/**
 * 竖屏网格卡片预览抓帧器（参考 F:\APK\live 的 PreviewFrameLoader / GlFrameCapture 设计）：
 * - 严格串行：同一时刻只运行 1 个静音预览 ExoPlayer，队列按可见卡片逐个抓帧；
 * - 限流间隔 2500ms（规避上游 10 秒 6 台防扫描），单卡 6 秒超时放弃，本次失败不重试；
 * - GPU OES 离屏渲染读回 320×180 JPEG（兼容硬解私有 YUV，不走 CPU ImageReader）；
 * - 结果缓存在 cacheDir/mobile-live-preview（10 分钟有效），未抓到前 UI 显示频道 logo；
 * - 退出网格 / 进入详情时立即停止当前预览并释放播放器，绝不与主播放器并存。
 */
class MobileLivePreviewLoader(private val context: Context) {

    private data class Task(
        val url: String,
        val headers: Map<String, String>,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val glThread = HandlerThread("mobile-live-preview-gl").apply { start() }
    private val glHandler = Handler(glThread.looper)
    private val glCapture by lazy { MobileLiveGlCapture(320, 180).apply { init() } }
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val lock = Any()
    private val queue = ArrayDeque<Task>()
    // 同一 URL 可能对应多张卡片/多个监听：记录所有等待回调，抓帧成功后一并通知。
    private val urlCallbacks = HashMap<String, MutableList<(File, Long) -> Unit>>()
    private val failedUrls = HashSet<String>()
    private var busy = false
    private var generation = 0
    private var pendingRunnable: Runnable? = null
    private var timeoutRunnable: Runnable? = null
    private var activeCancel: (() -> Unit)? = null
    private var lastStartMs = 0L

    @Volatile private var shutDown = false
    @Volatile private var activeEnabled = true

    private val cacheDir: File = File(context.cacheDir, "mobile-live-preview").apply { mkdirs() }

    private fun cacheFileFor(url: String): File =
        File(cacheDir, "f_${url.hashCode().toUInt()}.jpg")

    fun cachedBitmapFile(url: String): File? {
        if (url.isBlank()) return null
        val f = cacheFileFor(url)
        if (f.isFile && f.length() > 0 && System.currentTimeMillis() - f.lastModified() < CACHE_TTL_MS) return f
        return null
    }

    fun setActive(active: Boolean) {
        activeEnabled = active
        if (!active) clearPending()
    }

    fun enqueue(channel: Channel, onFrame: (File, Long) -> Unit) {
        val url = channel.current.trim()
        if (url.isBlank() || shutDown || !activeEnabled || shouldSkipPreview(url)) return
        cachedBitmapFile(url)?.let { f ->
            mainHandler.post { onFrame(f, f.lastModified()) }
            return
        }
        val headers = runCatching { channel.getHeaders() }.getOrDefault(emptyMap())
        synchronized(lock) {
            if (shutDown || !activeEnabled || failedUrls.contains(url)) return
            val existingCallbacks = urlCallbacks[url]
            if (existingCallbacks != null) {
                existingCallbacks.add(onFrame)
                return
            }
            // 快速滑动时队列最多保留 32 个待抓任务，优先保证当前可见卡片尽快出图。
            while (queue.size >= 32) {
                val dropped = queue.pollFirst() ?: break
                urlCallbacks.remove(dropped.url)
            }
            urlCallbacks[url] = mutableListOf(onFrame)
            queue.offer(Task(url, headers))
        }
        mainHandler.post { pumpQueue() }
    }

    fun clearPending() {
        val cancel: (() -> Unit)?
        synchronized(lock) {
            generation++
            queue.clear()
            urlCallbacks.clear()
            failedUrls.clear()
            pendingRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingRunnable = null
            timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            timeoutRunnable = null
            cancel = activeCancel
            activeCancel = null
            busy = false
        }
        // finish 内部同步释放 ExoPlayer，必须在主线程执行。
        if (cancel != null) mainHandler.post { cancel.invoke() }
    }

    private fun shouldSkipPreview(url: String): Boolean =
        url.contains("/ysp-") || url.contains(".ysp.cctv")

    private fun pumpQueue() {
        val task: Task
        val gen: Int
        synchronized(lock) {
            if (shutDown || busy || !activeEnabled || pendingRunnable != null) return
            task = queue.poll() ?: return
            if (failedUrls.contains(task.url)) {
                mainHandler.post { pumpQueue() }
                return
            }
            gen = generation
        }
        val wait = (MIN_CAPTURE_GAP_MS - (System.currentTimeMillis() - lastStartMs)).coerceAtLeast(0L)
        if (wait > 0) {
            synchronized(lock) {
                if (busy || pendingRunnable != null || gen != generation || shutDown || !activeEnabled) return
                busy = true
            }
            val r = Runnable {
                synchronized(lock) { pendingRunnable = null }
                if (gen == generation && !shutDown && activeEnabled) runOne(task, gen)
                else {
                    synchronized(lock) { busy = false }
                    mainHandler.post { pumpQueue() }
                }
            }
            synchronized(lock) { pendingRunnable = r }
            mainHandler.postDelayed(r, wait)
        } else {
            runOne(task, gen)
        }
    }

    private fun runOne(task: Task, gen: Int) {
        synchronized(lock) {
            if (shutDown || !activeEnabled || gen != generation) {
                busy = false
                pumpQueue()
                return
            }
            busy = true
        }
        lastStartMs = System.currentTimeMillis()
        var finished = false
        var frameQueued = false
        var exoPlayer: ExoPlayer? = null
        var target: Target? = null

        val finish: (File?) -> Unit = { file ->
            val proceed = synchronized(lock) {
                if (!finished) {
                    finished = true
                    true
                } else false
            }
            if (proceed) {
                val cleanupNow: () -> Unit = {
                    timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
                    timeoutRunnable = null
                    runCatching { exoPlayer?.volume = 0f }
                    runCatching { exoPlayer?.stop() }
                    runCatching { exoPlayer?.release() }
                    exoPlayer = null
                    val t = target
                    target = null
                    if (t != null) {
                        glHandler.post {
                            runCatching { t.surfaceTexture.setOnFrameAvailableListener(null) }
                            runCatching { t.surface.release() }
                            runCatching { t.surfaceTexture.release() }
                        }
                    }
                    val callbacks: List<(File, Long) -> Unit>
                    synchronized(lock) {
                        activeCancel = null
                        busy = false
                        callbacks = urlCallbacks.remove(task.url).orEmpty()
                        if (file == null) failedUrls.add(task.url)
                    }
                    if (file != null && callbacks.isNotEmpty() && gen == generation && !shutDown) {
                        val ts = file.lastModified()
                        mainHandler.post {
                            if (!shutDown) callbacks.forEach { cb -> runCatching { cb(file, ts) } }
                        }
                    }
                    if (!shutDown && activeEnabled) mainHandler.post { pumpQueue() }
                }
                if (Looper.myLooper() == Looper.getMainLooper()) cleanupNow() else mainHandler.post(cleanupNow)
            }
        }

        val cancelAction: () -> Unit = { finish(null) }
        synchronized(lock) { activeCancel = cancelAction }

        val timeout = Runnable {
            if (!finished) {
                Log.i(TAG, "preview timeout skip: ${task.url}")
                finish(null)
            }
        }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, TASK_TIMEOUT_MS)

        // GL 线程建离屏渲染目标，随后回主线程起播静音 ExoPlayer。
        glHandler.post {
            if (shutDown || finished || !activeEnabled) {
                mainHandler.post { finish(null) }
                return@post
            }
            val t: Target
            try {
                t = glCapture.createTarget()
            } catch (e: Exception) {
                Log.w(TAG, "create offscreen target failed: ${e.message}")
                mainHandler.post { finish(null) }
                return@post
            }
            target = t
            t.surfaceTexture.setOnFrameAvailableListener({ _ ->
                val canTake = synchronized(lock) {
                    if (finished || frameQueued || shutDown) false else {
                        frameQueued = true
                        true
                    }
                }
                if (!canTake) return@setOnFrameAvailableListener
                try {
                    val bmp = glCapture.readLatestFrame(t.surfaceTexture)
                    val outFile = cacheFileFor(task.url)
                    ioExecutor.execute {
                        val ok = runCatching {
                            outFile.outputStream().use { os -> bmp.compress(Bitmap.CompressFormat.JPEG, 75, os) }
                            bmp.recycle()
                        }.isSuccess
                        mainHandler.post {
                            if (ok && outFile.isFile && outFile.length() > 0) finish(outFile) else finish(null)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "read frame failed: ${e.message}")
                    mainHandler.post { finish(null) }
                }
            }, glHandler)

            mainHandler.post {
                if (shutDown || finished || !activeEnabled) {
                    finish(null)
                    return@post
                }
                try {
                    val httpProps = LinkedHashMap<String, String>()
                    httpProps.putAll(task.headers)
                    if (!httpProps.keys.any { it.equals("User-Agent", true) }) {
                        httpProps["User-Agent"] = DEFAULT_UA
                    }
                    val httpFactory = DefaultHttpDataSource.Factory()
                        .setDefaultRequestProperties(httpProps)
                        .setAllowCrossProtocolRedirects(true)
                    val dsFactory = DefaultDataSource.Factory(context, httpFactory)
                    val itemBuilder = MediaItem.Builder().setUri(task.url)
                    val lower = task.url.lowercase()
                    if (lower.contains("m3u8")) itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                    val source = DefaultMediaSourceFactory(dsFactory).createMediaSource(itemBuilder.build())
                    val exo = ExoPlayer.Builder(context).build()
                    exo.setAudioAttributes(AudioAttributes.DEFAULT, false)
                    exo.volume = 0f
                    exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    exoPlayer = exo
                    exo.addListener(object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            Log.i(TAG, "preview error ${error.errorCodeName}: ${task.url}")
                            finish(null)
                        }
                    })
                    exo.setVideoSurface(t.surface)
                    exo.setMediaSource(source)
                    exo.playWhenReady = true
                    exo.prepare()
                } catch (e: Exception) {
                    Log.w(TAG, "preview start failed: ${e.message}")
                    finish(null)
                }
            }
        }
    }

    fun shutdown() {
        val doShut = Runnable {
            clearPending()
            shutDown = true
            synchronized(lock) { generation++ }
            mainHandler.removeCallbacksAndMessages(null)
            ioExecutor.shutdown()
            glHandler.post {
                runCatching { glCapture.release() }
                glThread.quitSafely()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) doShut.run() else mainHandler.post(doShut)
    }

    private class Target(val surfaceTexture: SurfaceTexture, val surface: Surface)

    /** GPU OES 离屏帧读取（与参考项目 GlFrameCapture 同原理，EGL14 pbuffer + shader）。 */
    private class MobileLiveGlCapture(private val width: Int, private val height: Int) {
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var program = 0
        private var oesTexId = 0
        private var aPosLoc = 0
        private var aTexLoc = 0
        private var uMatrixLoc = 0

        private val quadVertices = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        private val texVertices = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

        fun init() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) return
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            EGL14.eglInitialize(eglDisplay, ver, 0, ver, 1)
            val cfgAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            )
            val cfgs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            EGL14.eglChooseConfig(eglDisplay, cfgAttribs, 0, cfgs, 0, 1, num, 0)
            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, cfgs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, cfgs[0], surfAttribs, 0)
            makeCurrent()

            val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            aPosLoc = GLES20.glGetAttribLocation(program, "aPosition")
            aTexLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
            uMatrixLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")

            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            oesTexId = ids[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        private fun makeCurrent() {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }

        fun createTarget(): Target {
            makeCurrent()
            val st = SurfaceTexture(oesTexId)
            st.setDefaultBufferSize(width, height)
            return Target(st, Surface(st))
        }

        fun readLatestFrame(st: SurfaceTexture): Bitmap {
            makeCurrent()
            st.updateTexImage()
            val mtx = FloatArray(16)
            st.getTransformMatrix(mtx)

            GLES20.glViewport(0, 0, width, height)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniformMatrix4fv(uMatrixLoc, 1, false, mtx, 0)

            val vb: FloatBuffer = ByteBuffer.allocateDirect(quadVertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(quadVertices)
            vb.position(0)
            val tb: FloatBuffer = ByteBuffer.allocateDirect(texVertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(texVertices)
            tb.position(0)
            GLES20.glEnableVertexAttribArray(aPosLoc)
            GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 0, vb)
            GLES20.glEnableVertexAttribArray(aTexLoc)
            GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 0, tb)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(aPosLoc)
            GLES20.glDisableVertexAttribArray(aTexLoc)
            GLES20.glFinish()

            val raw = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, raw)
            raw.rewind()
            val argb = IntArray(width * height)
            val rowStrideBytes = width * 4
            for (y in 0 until height) {
                val srcRow = (height - 1 - y) * rowStrideBytes
                var outIdx = y * width
                for (x in 0 until width) {
                    val off = srcRow + x * 4
                    val r = raw.get(off).toInt() and 0xFF
                    val g = raw.get(off + 1).toInt() and 0xFF
                    val b = raw.get(off + 2).toInt() and 0xFF
                    val a = raw.get(off + 3).toInt() and 0xFF
                    argb[outIdx++] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.setPixels(argb, 0, width, 0, 0, width, height)
            return bmp
        }

        fun release() {
            runCatching {
                if (program != 0) GLES20.glDeleteProgram(program)
                if (oesTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0)
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
            program = 0
            oesTexId = 0
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            eglSurface = EGL14.EGL_NO_SURFACE
        }

        private fun compileShader(type: Int, code: String): Int {
            val sh = GLES20.glCreateShader(type)
            GLES20.glShaderSource(sh, code)
            GLES20.glCompileShader(sh)
            return sh
        }

        companion object {
            private const val VERTEX_SHADER = """
uniform mat4 uTexMatrix;
attribute vec4 aPosition;
attribute vec4 aTexCoord;
varying vec2 vTexCoord;
void main() {
    gl_Position = aPosition;
    vTexCoord = (uTexMatrix * aTexCoord).xy;
}
"""
            private const val FRAGMENT_SHADER = """
#extension GL_OES_EGL_image_external : require
precision mediump float;
uniform samplerExternalOES uTexture;
varying vec2 vTexCoord;
void main() {
    gl_FragColor = texture2D(uTexture, vTexCoord);
}
"""
        }
    }

    private companion object {
        const val TAG = "MobileLivePreview"
        const val MIN_CAPTURE_GAP_MS = 2500L
        const val TASK_TIMEOUT_MS = 6_000L
        const val CACHE_TTL_MS = 10 * 60_000L
        const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
