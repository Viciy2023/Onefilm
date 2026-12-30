package com.onefilm.android.tv.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.mpvplayer.MpvPlayer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Debug-only: 内置 MPV 直连验收页。
 * 支持 --es url <url>、--es sub <assUrl>、--ei seekMs <ms>
 */
@SuppressLint("SetTextI18n")
class MpvPlayerSmokeActivity : Activity(), SurfaceHolder.Callback {

    private lateinit var player: MpvPlayer
    private lateinit var surfaceView: SurfaceView
    private lateinit var status: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var startedOnSurface = false
    private var ticks = 0
    private var lastError = "none"
    private val pcmFrames = AtomicInteger(0)
    private var pcmBytes = 0L

    private val ticker = object : Runnable {
        override fun run() {
            ticks++
            val vs = player.videoSize
            val line = "tick=$ticks state=${player.playbackState} playing=${player.isPlaying} " +
                "pos=${player.currentPosition} dur=${player.duration} w=${vs.width} h=${vs.height} " +
                "tracks=${player.currentTracks.groups.size} ch=${player.audioChannelCount} " +
                "pcmSupported=${player.isPcmTapSupported} pcmFrames=${pcmFrames.get()} err=$lastError"
            Log.i(TAG_E2E, line)
            status.text = line
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        surfaceView = SurfaceView(this)
        root.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))
        status = TextView(this).apply {
            setTextColor(Color.YELLOW)
            textSize = 11f
            setBackgroundColor(0x80000000.toInt())
            gravity = Gravity.BOTTOM or Gravity.START
            setPadding(16, 16, 16, 16)
        }
        root.addView(status, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        surfaceView.holder.addCallback(this)

        player = MpvPlayer.Builder(this).build()
        if (player.isPcmTapSupported) {
            player.setPcmTapListener(object : MpvPlayer.PcmTapListener {
                override fun onPcm(data: ByteArray, length: Int, sampleRate: Int, channelCount: Int, startUs: Long, endUs: Long) {
                    pcmFrames.incrementAndGet()
                    pcmBytes += length
                }
            })
        }
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                lastError = "${error.errorCode}:${error.message}"
                Log.e(TAG_E2E, "onPlayerError code=${error.errorCode} msg=${error.message}", error)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                Log.i(TAG_E2E, "onPlaybackStateChanged=$playbackState")
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Log.i(TAG_E2E, "onIsPlayingChanged=$isPlaying")
            }
        })
        handler.postDelayed(ticker, 2000)
    }

    private fun startPlaybackIfReady(holder: SurfaceHolder) {
        if (startedOnSurface || !holder.surface.isValid) return
        startedOnSurface = true
        val url = intent.getStringExtra("url") ?: "http://127.0.0.1:8765/test1.mp4"
        val subUrl = intent.getStringExtra("sub")
        val seekMs = intent.getIntExtra("seekMs", 0)
        Log.i(TAG_E2E, "load url=$url sub=$subUrl seekMs=$seekMs")
        player.attachSurface(holder.surface)
        player.setMediaItem(MediaItem.fromUri(url), seekMs.toLong())
        player.prepare()
        player.play()

        if (subUrl != null) {
            handler.postDelayed({
                val cfg = MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subUrl))
                    .setMimeType("text/x-ssa")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .setLanguage("zh")
                    .build()
                val ok = player.addSubtitle(cfg)
                Log.i(TAG_E2E, "addSubtitle result=$ok url=$subUrl")
            }, 3500)
        }
        if (intent.getBooleanExtra("testPause", false)) {
            handler.postDelayed({ player.pause(); Log.i(TAG_E2E, "test pause called") }, 5000)
            handler.postDelayed({ player.play(); Log.i(TAG_E2E, "test play called") }, 8000)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) = startPlaybackIfReady(holder)
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = startPlaybackIfReady(holder)
    override fun surfaceDestroyed(holder: SurfaceHolder) = player.attachSurface(null)

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player.release()
        super.onDestroy()
    }

    private companion object {
        const val TAG_E2E = "MpvE2E"
    }
}
