package com.onefilm.android.tv.debug

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.media3.ui.danmaku.DanmakuConfig
import com.onefilm.android.tv.player.PlayerManager
import com.onefilm.android.tv.player.media.PlaySpec
import com.onefilm.android.tv.player.mpv.MpvUtil
import com.onefilm.android.tv.setting.PlayerSetting
import java.util.ArrayList

/** Debug-only: 走完整 PlayerManager -> PlayerEngineFactory -> MpvPlayerEngine 业务链路测试内置 MPV。 */
@SuppressLint("SetTextI18n")
class TrackSwitchSmokeActivity : android.app.Activity() {

    private var manager: PlayerManager? = null
    private lateinit var root: FrameLayout
    private lateinit var status: TextView
    private var attachedSurface: android.view.Surface? = null
    private val handler = Handler(Looper.getMainLooper())
    private var ticks = 0
    private var lastError = "none"

    private val ticker = object : Runnable {
        override fun run() {
            ticks++
            val m = manager
            val p = m?.player
            val line = "bizTick=$ticks isMpv=${m?.isMpv} engine=${m?.engine} state=${p?.playbackState} " +
                "playing=${p?.isPlaying} pos=${p?.currentPosition} dur=${p?.duration} tracks=${p?.currentTracks?.groups?.size} err=$lastError"
            Log.i(TAG_BIZ, line)
            status.text = line
            if (ticks < 25) handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this)
        setContentView(root)

        Log.i(TAG_BIZ, "MpvUtil.isAvailable()=${MpvUtil.isAvailable()}")
        // 模拟用户在设置中开启 MPV 引擎
        PlayerSetting.putEngine(PlayerSetting.ENGINE_MPV)

        val cb = object : PlayerManager.Callback {
            override fun onPrepare() { Log.i(TAG_BIZ, "cb onPrepare") }
            override fun onTracksChanged() { Log.i(TAG_BIZ, "cb onTracksChanged") }
            override fun onDecodeChanged() {}
            override fun onMediaOptionsChanged() {}
            override fun onError(msg: String) { lastError = msg; Log.e(TAG_BIZ, "cb onError: $msg") }
            override fun onPlayerRebuild(newPlayer: Player?) { Log.i(TAG_BIZ, "cb onPlayerRebuild $newPlayer") }
            override fun onDanmakuSourceChanged(uri: Uri?) {}
            override fun onDanmakuConfigChanged(config: DanmakuConfig) {}
            override fun onDanmakuEnabledChanged(enabled: Boolean) {}
            override fun onDanmakuSent(text: String) {}
        }

        val m = PlayerManager(cb)
        manager = m
        Log.i(TAG_BIZ, "after PlayerManager create: isMpv=${m.isMpv} engine=${m.engine}")

        val video = PlayerView(this).apply {
            useController = false
            setShutterBackgroundColor(Color.TRANSPARENT)
        }
        root.addView(video, FrameLayout.LayoutParams(-1, -1))

        val overlay = SurfaceView(this)
        overlay.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                attachedSurface = holder.surface
                manager?.attachMpvSurface(holder.surface)
                startUrl()
            }
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
            override fun surfaceDestroyed(holder: SurfaceHolder) {
                manager?.attachMpvSurface(null)
            }
        })
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))

        status = TextView(this).apply {
            setTextColor(Color.YELLOW)
            textSize = 12f
            setBackgroundColor(0x80000000.toInt())
            setPadding(16, 16, 16, 16)
        }
        root.addView(status, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        video.player = m.player

        handler.postDelayed(ticker, 2000)
    }

    private fun startUrl() {
        val m = manager ?: return
        val url = intent.getStringExtra("url") ?: "http://127.0.0.1:8765/test2.mp4"
        val headers = HashMap<String, String>()
        headers["Referer"] = "http://example.local/referer-test"
        headers["User-Agent"] = "OneFilm-MPV-Test/1.0"
        val spec = PlaySpec.from("mpv-biz-test", url, headers, MediaMetadata.Builder().setTitle("MPV Biz Test").build())
        m.start(spec, 20000L, 1500L)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        manager?.release()
        manager = null
        super.onDestroy()
    }

    private companion object {
        const val TAG_BIZ = "MpvBizE2E"
    }
}
