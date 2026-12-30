package com.onefilm.android.tv.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.mpvplayer.MpvPlayer
import androidx.media3.mpvplayer.MpvSubtitleOptions
import `is`.xyz.mpv.MPVLib

/**
 * Debug-only 内置 MPV 回归自测页（覆盖审计修复项）：
 * 自动依次验证并输出 SELFTEST 结果到 logcat（TAG=MpvSelfTest）与屏幕底部文本框。
 */
@SuppressLint("SetTextI18n")
class MpvPlayerSmokeActivity : Activity(), SurfaceHolder.Callback {

    private lateinit var p1: MpvPlayer
    private var p2: MpvPlayer? = null
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val results = ArrayList<String>()
    private var failures = 0
    private var started = false

    private var baseLoad = 0
    private var startLoadDelta = 0
    private var posBeforeLiveSeek = 0L
    private var pos2Before = 0L

    private val url1 = "http://127.0.0.1:8765/test1.mp4"
    private val url2 = "http://127.0.0.1:8765/test2.mp4"

    private fun check(name: String, ok: Boolean, detail: String) {
        val line = if (ok) "PASS" else "FAIL"
        val entry = "[$line] $name ($detail)"
        results.add(entry)
        Log.i(TAG_SELF, "SELFTEST $entry")
        if (!ok) failures++
        render()
    }

    private fun render() {
        val head = "MpvSelfTest: pass=${results.size - failures} fail=$failures"
        status.text = head + "\n" + results.joinToString("\n")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        surfaceView = SurfaceView(this)
        root.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))
        status = TextView(this).apply {
            setTextColor(Color.YELLOW)
            textSize = 12f
            setBackgroundColor(0xB0000000.toInt())
            gravity = Gravity.BOTTOM or Gravity.START
            setPadding(20, 20, 20, 20)
        }
        root.addView(status, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        render()
        surfaceView.holder.addCallback(this)
    }

    private fun startSelfTest() {
        if (started) return
        started = true
        p1 = MpvPlayer.Builder(this).build()
        p1.attachSurface(surfaceView.holder.surface)

        // T0: 起播起点 2s
        p1.setLiveStream(false)
        p1.setMediaItem(MediaItem.fromUri(url1), 2000)
        p1.prepare()
        p1.play()
        baseLoad = p1.loadCount
        handler.postDelayed({ step1() }, 3800)
    }

    private fun step1() {
        val pos1 = p1.currentPosition
        check("BASIC_READY_PLAY", p1.playbackState == 3 && p1.isPlaying && pos1 >= 2600, "state=${p1.playbackState} pos=$pos1")
        check("FIRST_START_LOAD_ONCE", p1.loadCount == baseLoad && baseLoad == 1, "loadCount=${p1.loadCount} base=$baseLoad")

        p1.setResizeMode(3)
        val keepFill = MPVLib.getPropertyBoolean("keepaspect") == false
        p1.setResizeMode(4)
        val zoomPanscan = MPVLib.getPropertyDouble("panscan") ?: 0.0
        val zoomKeep = MPVLib.getPropertyBoolean("keepaspect") == true
        check("RESIZE_FILL_AND_ZOOM", keepFill && zoomKeep && zoomPanscan > 0.95, "keepFill=$keepFill panscan=$zoomPanscan")
        p1.setResizeMode(0)

        // 第二次起播（实例已 prepared）：验证只发 1 次 loadfile 且起点不丢
        val before = p1.loadCount
        p1.setMediaItem(MediaItem.fromUri(url1), 5000)
        p1.prepare()
        p1.play()
        startLoadDelta = p1.loadCount - before
        handler.postDelayed({ step2() }, 3500)
    }

    private fun step2() {
        val pos = p1.currentPosition
        check("SECOND_START_SINGLE_LOAD", startLoadDelta == 1, "loadDelta=$startLoadDelta")
        check("SECOND_START_POS_RETAINED", pos in 5000L..9800L, "pos=$pos (expect ~8000ms, not 0)")

        // 未加载完成即 seek：排队到 FILE_LOADED 后执行
        p1.setMediaItem(MediaItem.fromUri(url2), 0)
        p1.prepare()
        p1.seekTo(6000)
        handler.postDelayed({ step3() }, 3800)
    }

    private fun step3() {
        val pos = p1.currentPosition
        check("QUEUED_SEEK_BEFORE_LOAD", pos in 5800L..9800L, "pos=$pos (expect >5800ms)")

        // P0-1 验证：clearMediaItems / replaceMediaItem / addMediaItem 不抛异常
        var noThrow = true
        try {
            p1.clearMediaItems()
            p1.replaceMediaItem(0, MediaItem.fromUri(url1))
            p1.addMediaItem(MediaItem.fromUri(url1))
            p1.removeMediaItem(0)
        } catch (t: Throwable) {
            noThrow = false
            Log.e(TAG_SELF, "playlist mutation threw", t)
        }
        check("PLAYLIST_OPS_NO_CRASH", noThrow, "noThrow=$noThrow")

        // 重新开始 url1 供直播/直通/字幕测试
        p1.setMediaItem(MediaItem.fromUri(url1), 1000)
        p1.prepare()
        p1.play()
        handler.postDelayed({ step4() }, 3600)
    }

    private fun step4() {
        // P0-4 验证：live 标记生效 + 直播禁 seek
        p1.setLiveStream(true)
        val isLiveFlag = p1.isCurrentMediaItemLive
        posBeforeLiveSeek = p1.currentPosition
        p1.seekTo(100)
        val spdifBefore = run {
            p1.setAudioPassthrough(true)
            val v = MPVLib.getPropertyString("audio-spdif")
            p1.setAudioPassthrough(false)
            val cleared = MPVLib.getPropertyString("audio-spdif")
            (v != null && v.contains("eac3")) to TextUtils.isEmpty(cleared)
        }
        check("AUDIO_SPDIF_PASSTHROUGH", spdifBefore.first && spdifBefore.second, "spdifOk=${spdifBefore.first} cleared=${spdifBefore.second}")

        p1.setSubtitleOptions(
            MpvSubtitleOptions.Builder().setCustomStyle(0xFFFFFFFF.toInt(), 0x00000000, 2, 0xFF000000.toInt(), 2f, 1f).build()
        )
        val bs = MPVLib.getPropertyString("sub-border-style")
        check("SUB_BORDER_STYLE_VALID", bs == "outline-and-shadow", "border-style=$bs")

        handler.postDelayed({
            val posAfterSeek = p1.currentPosition
            val seekBlocked = isLiveFlag && Math.abs(posAfterSeek - posBeforeLiveSeek) < 1800L
            check("LIVE_FLAG_AND_SEEK_GUARD", seekBlocked, "isLive=$isLiveFlag before=$posBeforeLiveSeek after=$posAfterSeek")
            p1.setLiveStream(false)
            step5()
        }, 1200)
    }

    private fun step5() {
        // P0-3 验证：新实例抢占单例后旧实例不能控制全局 native
        val second = MpvPlayer.Builder(this).build()
        p2 = second
        second.setMediaItem(MediaItem.fromUri(url2), 1000)
        second.prepare()
        second.play()
        handler.postDelayed({
            pos2Before = second.currentPosition
            // 旧 p1 尝试恢复播放与暂停与 seek（旧 p1 可能已被引擎释放或未释放——构造一个并发实例测试 active 守卫）
            try {
                p1.pause()
                p1.play()
                p1.seekTo(0)
            } catch (_: Throwable) {
            }
            handler.postDelayed({
                val pausedNative = MPVLib.getPropertyBoolean("pause") ?: true
                val pos2After = second.currentPosition
                check("OWNER_GUARD_OLD_CANT_PAUSE_NEW", !pausedNative && pos2After > pos2Before + 300,
                    "nativePause=$pausedNative p2Before=$pos2Before p2After=$pos2After")
                // 旧实例被抢占后其本地 playbackState 已置为 STATE_IDLE(1)
                check("OLD_INSTANCE_IDLE_AFTER_PREEMPT", p1.playbackState == 1, "p1State=${p1.playbackState}")
                check("SUMMARY_DONE", true, "pass=${results.size - failures} fail=$failures")
                render()
            }, 1800)
        }, 3600)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        startSelfTest()
        if (started) p1.attachSurface(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (!started) startSelfTest()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (started) p1.attachSurface(null)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (started) p1.release()
        p2?.release()
        super.onDestroy()
    }

    private companion object {
        const val TAG_SELF = "MpvSelfTest"
    }
}
