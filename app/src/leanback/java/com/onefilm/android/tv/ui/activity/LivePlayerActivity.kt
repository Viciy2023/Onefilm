package com.onefilm.android.tv.ui.activity

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.onefilm.android.tv.api.config.LiveConfig
import com.onefilm.android.tv.bean.Channel
import com.onefilm.android.tv.bean.EpgData
import com.onefilm.android.tv.bean.Group
import com.onefilm.android.tv.bean.Live
import com.onefilm.android.tv.bean.Result
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.feature.live.LivePlayerRoute
import com.onefilm.android.tv.composebridge.AppLegacyPlayer
import com.onefilm.android.tv.composebridge.LiveUiSession
import com.onefilm.android.tv.impl.Callback
import com.onefilm.android.tv.model.LiveViewModel
import com.onefilm.android.tv.playback.live.LivePlaybackController
import com.onefilm.android.tv.playback.live.LivePlaybackHost
import java.time.ZoneId

/**
 * 新版直播播放页（M2 骨架，TV）。
 *
 * <p>与旧 [LiveActivity] 并存，通过设置开关切换。播放内核仍是 `AppLegacyPlayer`
 * → `PlaybackService` → `PlayerManager`，UI 换成 Compose 的 [LivePlayerRoute]，
 * 因此直播与点播共用同一套播放器壳与 AI 字幕。
 */
class LivePlayerActivity : AppCompatActivity(), LivePlaybackHost {

    private lateinit var legacy: AppLegacyPlayer
    private lateinit var viewModel: LiveViewModel
    private lateinit var controller: LivePlaybackController
    private lateinit var session: LiveUiSession

    private var live: Live? = null
    private var channel: Channel? = null
    private var groupPosition = 0
    private var playbackKey: String? = null

    private val loadingState = mutableStateOf(true)
    private val errorState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        legacy = AppLegacyPlayer().apply {
            listener = object : LegacyPlayerListener {
                override fun onPrepare() {
                    loadingState.value = false
                }

                override fun onTracksChanged() = Unit

                override fun onDecodeChanged() = Unit

                override fun onError(message: String) {
                    errorState.value = message
                    loadingState.value = false
                }

                override fun onPlayerRebuild(player: Player?) {
                    if (this@LivePlayerActivity::session.isInitialized) {
                        session.onPlayerChanged(player)
                    }
                }
            }
        }
        viewModel = ViewModelProvider(this)[LiveViewModel::class.java]
        controller = viewModel.createPlaybackController(this)
        session = LiveUiSession(legacy, controller) { channel }

        viewModel.live().observe(this) { onLiveParsed(it) }
        viewModel.playback().observe(this) { it?.let { result -> controller.onPlaybackResult(result) } }
        viewModel.error().observe(this) { message ->
            if (!message.isNullOrBlank()) {
                errorState.value = message
                loadingState.value = false
            }
        }

        setContent {
            LivePlayerRoute(
                session = session,
                loading = loadingState.value,
                error = errorState.value,
                onBack = { finish() },
                onPreviousChannel = { controller.prevChannel() },
                onNextChannel = { controller.nextChannel() },
            )
        }

        loadLive()
    }

    private fun loadLive() {
        val home = LiveConfig.get().home
        if (home.groups.isNullOrEmpty()) {
            LiveConfig.get().init().load(object : Callback() {
                override fun success() {
                    viewModel.parse(LiveConfig.get().home)
                }

                override fun error(msg: String) {
                    errorState.value = msg
                    loadingState.value = false
                }
            })
        } else {
            viewModel.parse(home)
        }
    }

    private fun onLiveParsed(live: Live) {
        this.live = live
        // Java 侧列表可能含 null（解析失败的频道组/频道），必须先滤掉再访问字段
        val group = live.groups
            ?.filterNotNull()
            ?.firstOrNull { !it.isHidden && !it.channel.isNullOrEmpty() }
            ?: return
        val first = group.channel?.filterNotNull()?.firstOrNull() ?: return
        controller.selectGroup(group)
        // 必须把频道绑定回所属 Group：LiveConfig.setKeep() 会读 channel.getGroup().isHidden()
        controller.selectChannel(first.group(group))
    }

    // ---- LivePlaybackHost ----

    override fun getGroupCount(): Int = live?.groups?.size ?: 0

    override fun getGroupPosition(): Int = groupPosition

    override fun getGroup(position: Int): Group =
        live?.groups?.getOrNull(position) ?: Group("")

    override fun isPlayerLive(): Boolean = legacy.player?.isCurrentMediaItemLive == true

    override fun hasPlaybackSession(): Boolean = legacy.player != null

    override fun isPlaybackServiceReady(): Boolean = true

    override fun restorePlaybackKey(key: String?) {
        playbackKey = key
    }

    override fun getPlayerPosition(): Long = legacy.player?.currentPosition ?: 0L

    override fun getZoneId(): ZoneId = ZoneId.systemDefault()

    override fun onCatchupRequested() = Unit

    override fun stopPlaybackForRefresh() {
        legacy.player?.stop()
    }

    override fun startPlayback(result: Result, position: Long, metadata: MediaMetadata) {
        val url = result.realUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            errorState.value = result.msg ?: "直播地址为空"
            loadingState.value = false
            return
        }
        playbackKey = url
        legacy.start(url, url, metadata.displayTitle?.toString().orEmpty(), position, result.header)
    }

    override fun resetPlaybackForError(msg: String) {
        errorState.value = msg
        loadingState.value = false
    }

    override fun renderGroupSelection(group: Group) {
        groupPosition = live?.groups?.indexOf(group)?.takeIf { it >= 0 } ?: 0
    }

    override fun renderGroupChannels(group: Group) = Unit

    override fun renderChannelSelection(channel: Channel) {
        this.channel = channel
        errorState.value = null
        loadingState.value = true
    }

    override fun renderLineSelection(channel: Channel, show: Boolean) {
        this.channel = channel
    }

    override fun renderEpgSelection(data: EpgData) = Unit

    override fun renderPlaybackMetadata(metadata: MediaMetadata) = Unit

    override fun showCatchupReady(data: EpgData) = Unit

    override fun showProgress() {
        loadingState.value = true
    }

    override fun onDestroy() {
        legacy.release()
        super.onDestroy()
    }
}
