package com.onefilm.android.tv.mobileui.live

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.github.catvod.utils.Prefers
import com.onefilm.android.tv.R
import com.onefilm.android.tv.api.config.LiveConfig
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.Channel
import com.onefilm.android.tv.bean.Config
import com.onefilm.android.tv.bean.Epg
import com.onefilm.android.tv.bean.EpgData
import com.onefilm.android.tv.bean.Group
import com.onefilm.android.tv.bean.Live
import com.onefilm.android.tv.bean.Result
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.feature.live.LiveChannelItem
import com.onefilm.android.tv.compose.feature.live.LiveGroupItem
import com.onefilm.android.tv.compose.feature.live.LiveLineItem
import com.onefilm.android.tv.compose.feature.live.LivePlayerRoute
import com.onefilm.android.tv.compose.feature.live.LiveEpgItem
import com.onefilm.android.tv.compose.feature.player.VideoSurface
import com.onefilm.android.tv.composebridge.AppLegacyPlayer
import com.onefilm.android.tv.composebridge.LiveUiSession
import com.onefilm.android.tv.impl.Callback
import com.onefilm.android.tv.model.LiveViewModel
import com.onefilm.android.tv.playback.PlaybackResult
import com.onefilm.android.tv.playback.live.LivePlayRequest
import com.onefilm.android.tv.playback.live.LivePlaybackController
import com.onefilm.android.tv.playback.live.LivePlaybackHost
import com.onefilm.android.tv.setting.Setting
import com.onefilm.android.tv.utils.LiveFavoriteStore
import com.onefilm.android.tv.mobileui.component.MobileRemoteImage
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** 网格与列表共用的轻量展示项，避免在 Composable 中暴露可变 bean 索引歧义。 */
private data class MobileLiveEntry(
    val group: Group,
    val channel: Channel,
    val groupName: String,
)

private fun supportsReplayUrl(channel: Channel): Boolean {
    val url = channel.current.lowercase(Locale.US)
    return url.contains("pltv") || url.contains("tvod")
}

private fun isChannelFavorite(channel: Channel): Boolean = LiveFavoriteStore.isFavorite(channel.name)

/**
 * 竖屏直播状态与播放宿主。
 *
 * 与横屏全屏 [LivePlayerActivity] 使用完全相同的内核组合：
 * `LiveViewModel` + `LivePlaybackController` + `AppLegacyPlayer` + `LiveUiSession`，
 * 因此选台、多线路解析、失败自动换线、节目单与收藏的数据逻辑完全一致。
 */
private class MobilePortraitLiveController(
    private val context: Context,
) : LivePlaybackHost {

    private val storeOwner = object : ViewModelStoreOwner {
        override val viewModelStore: ViewModelStore = ViewModelStore()
    }

    val viewModel: LiveViewModel = ViewModelProvider(storeOwner)[LiveViewModel::class.java]
    // 竖屏直播强制使用独立播放器实例，不与点播 PlaybackSession 共享服务 player（防直播报错重试点播、进度串台、退出直播停掉点播）
    val legacy = AppLegacyPlayer(forceStandalone = true)
    val previewLoader = MobileLivePreviewLoader(context.applicationContext)
    val controller: LivePlaybackController = viewModel.createPlaybackController(this)
    val session: LiveUiSession = LiveUiSession(legacy, controller) { channelState.value }

    val handler = Handler(Looper.getMainLooper())
    private var released = false
    private var observersAttached = false

    var live: Live? = null
    var hostGroupPosition: Int = 0
    private var playbackKey: String? = null
    private var playerReady = false
    private var liveLoadGeneration = 0
    private var tipShownForEpisode = false
    private var listenerPlayer: Player? = null
    private var epgParseRunnable: Runnable? = null
    private var liveRegistryHandle: MobileLivePlaybackRegistry.Handle? = null

    fun registerForBackgroundMedia() {
        if (released || liveRegistryHandle != null) return
        val handle = object : MobileLivePlaybackRegistry.Handle {
            override val player: Player? get() = legacy.player
            override val isPlaying: Boolean get() = playingState.value || legacy.player?.isPlaying == true
            override val channelTitle: String get() = channelState.value?.name.orEmpty().ifBlank { "壹影直播" }
            override fun togglePlayPause() = this@MobilePortraitLiveController.togglePlayPause()
            override fun pause() {
                runCatching { legacy.player?.pause() }
                playingState.value = false
            }
            override fun previousChannel() { controller.prevChannel() }
            override fun nextChannel() { controller.nextChannel() }
        }
        liveRegistryHandle = handle
        MobileLivePlaybackRegistry.register(handle)
    }

    val loadingList = mutableStateOf(true)
    val listError = mutableStateOf<String?>(null)
    val sourceTitleState = mutableStateOf("")
    val groupsState = mutableStateOf<List<Group>>(emptyList())
    val groupIndexState = mutableIntStateOf(0)
    val channelIndexState = mutableIntStateOf(0)
    val channelState = mutableStateOf<Channel?>(null)
    val detailGroupState = mutableStateOf<Group?>(null)
    val detailVisible = mutableStateOf(false)
    val fullscreenState = mutableStateOf(false)
    val epgRevision = mutableIntStateOf(0)
    val favoriteRevision = mutableIntStateOf(0)
    val lastPlayedNameState = mutableStateOf("")
    val keepChannelNameState = mutableStateOf("")
    val linesState = mutableStateOf<List<LiveLineItem>>(emptyList())
    val lineIndexState = mutableIntStateOf(0)
    val loadingState = mutableStateOf(false)
    val errorState = mutableStateOf<String?>(null)
    val replayTitleState = mutableStateOf<String?>(null)
    val lockedState = mutableStateOf(false)
    val playingState = mutableStateOf(false)
    val favoriteRemovalState = mutableStateOf<String?>(null)

    private val playWatchdog = Runnable {
        if (!playerReady && replayTitleState.value == null && !released) {
            controller.playbackError("连接超时")
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                playerReady = true
                loadingState.value = false
                handler.removeCallbacks(playWatchdog)
            } else if (playbackState == Player.STATE_BUFFERING) {
                playerReady = false
                if (replayTitleState.value == null && !released) {
                    handler.removeCallbacks(playWatchdog)
                    handler.postDelayed(playWatchdog, 8_000L)
                }
            } else if (playbackState == Player.STATE_ENDED) {
                handler.removeCallbacks(playWatchdog)
                if (!released) controller.playbackEnded()
            }
            playingState.value = legacy.player?.isPlaying == true
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playingState.value = isPlaying
        }

        override fun onRenderedFirstFrame() {
            playerReady = true
            loadingState.value = false
            handler.removeCallbacks(playWatchdog)
        }
    }

    private fun attachPlayerListener(target: Player?) {
        val player = target ?: runCatching { legacy.player }.getOrNull() ?: return
        if (player === listenerPlayer) return
        runCatching { listenerPlayer?.removeListener(playerListener) }
        listenerPlayer = player
        runCatching { player.addListener(playerListener) }
        playingState.value = player.isPlaying
    }

    // 注意：LiveViewModel.parse() 开头会主动 error.setValue(null)，其余 MutableLiveData 也是 Java 平台类型，
    // 因此 Observer 泛型必须写成可空类型，避免 Kotlin 合成 lambda 的非空参数检查在收到 null 时抛 NPE。
    private val playbackObserver = Observer<PlaybackResult<LivePlayRequest>?> { result ->
        result?.let { controller.onPlaybackResult(it) }
    }
    private val liveObserver = Observer<Live?> { it?.let { item -> onLiveParsed(item) } }
    private val epgObserver = Observer<Epg?> { epgRevision.intValue++ }
    private val xmlObserver = Observer<Boolean?> {
        epgRevision.intValue++
    }
    private val errorObserver = Observer<String?> { msg ->
        if (!msg.isNullOrBlank() && groupsState.value.isEmpty()) {
            loadingList.value = false
            listError.value = msg
        }
    }

    fun attach(lifecycleOwner: LifecycleOwner) {
        if (observersAttached || released) return
        observersAttached = true
        legacy.listener = object : LegacyPlayerListener {
            override fun onPrepare() {
                loadingState.value = false
                errorState.value = null
                attachPlayerListener(legacy.player)
            }

            override fun onTracksChanged() = Unit

            override fun onDecodeChanged() = Unit

            override fun onError(message: String) {
                if (released) return
                handler.post {
                    if (!released) controller.playbackError(message)
                }
            }

            override fun onPlayerRebuild(player: Player?) {
                session.onPlayerChanged(player)
                attachPlayerListener(player)
            }
        }
        attachPlayerListener(legacy.player)
        session.onFavoriteChanged = { _, _ ->
            rebuildKeepGroup()
            favoriteRevision.intValue++
        }
        viewModel.live().observe(lifecycleOwner, liveObserver)
        viewModel.playback().observe(lifecycleOwner, playbackObserver)
        viewModel.epg().observe(lifecycleOwner, epgObserver)
        viewModel.xml().observe(lifecycleOwner, xmlObserver)
        viewModel.error().observe(lifecycleOwner, errorObserver)
        loadLive(forceReload = true)
    }

    fun release() {
        if (released) return
        released = true
        runCatching { liveRegistryHandle?.let { MobileLivePlaybackRegistry.unregister(it) } }
        liveRegistryHandle = null
        handler.removeCallbacksAndMessages(null)
        epgParseRunnable = null
        runCatching { legacy.player?.removeListener(playerListener) }
        listenerPlayer = null
        runCatching {
            viewModel.live().removeObserver(liveObserver)
            viewModel.playback().removeObserver(playbackObserver)
            viewModel.epg().removeObserver(epgObserver)
            viewModel.xml().removeObserver(xmlObserver)
            viewModel.error().removeObserver(errorObserver)
        }
        runCatching { previewLoader.shutdown() }
        runCatching { legacy.release() }
        runCatching { storeOwner.viewModelStore.clear() }
    }

    // ---- 直播源加载 ----

    fun loadLive(forceReload: Boolean = false) {
        if (released) return
        if (!forceReload && groupsState.value.isNotEmpty()) {
            refreshEpgNow(showToast = false)
            return
        }
        loadingList.value = true
        listError.value = null
        try {
            if (Config.isLiveImportDisabled() && Config.getAll(1).isEmpty()) {
                loadingList.value = false
                listError.value = context.getString(R.string.mlive_no_source_hint)
                return
            }
            val dbLives = Config.getAll(1).orEmpty()
            val savedUrl = runCatching { Prefers.getString("compose_live_url") }.getOrNull()
            val saved = savedUrl?.let { url -> dbLives.firstOrNull { it.url == url }?.url }
            val config = if (saved.isNullOrBlank()) {
                dbLives.firstOrNull {
                    !it.url.isNullOrBlank() && it.url != VodConfig.getUrl()
                }
            } else {
                Config.find(saved, 1)
            }
            if (config != null) {
                loadLiveConfig(config)
                return
            }
            val home = LiveConfig.get().home
            if (home == null || home.groups.isNullOrEmpty()) {
                loadLiveConfig(Config.live())
            } else {
                viewModel.parse(home)
            }
        } catch (t: Throwable) {
            loadingList.value = false
            listError.value = t.message ?: context.getString(R.string.mlive_load_failed)
        }
    }

    private fun loadLiveConfig(config: Config) {
        val generation = ++liveLoadGeneration
        val timeout = Runnable {
            if (generation != liveLoadGeneration || released) return@Runnable
            liveLoadGeneration++
            LiveConfig.cancelLoad()
            loadingList.value = false
            if (groupsState.value.isEmpty()) {
                listError.value = context.getString(com.onefilm.android.tv.compose.R.string.live_connect_timeout)
            }
        }
        handler.postDelayed(timeout, 15_000L)
        LiveConfig.load(config, object : Callback() {
            override fun success() {
                if (generation != liveLoadGeneration || released) return
                liveLoadGeneration++
                handler.removeCallbacks(timeout)
                viewModel.parse(LiveConfig.get().home)
            }

            override fun error(msg: String) {
                if (generation != liveLoadGeneration || released) return
                liveLoadGeneration++
                handler.removeCallbacks(timeout)
                if (groupsState.value.isEmpty()) {
                    loadingList.value = false
                    listError.value = msg.ifBlank { context.getString(R.string.mlive_load_failed) }
                }
            }
        })
    }

    fun refreshEpgNow(showToast: Boolean = true) {
        val item = live ?: return
        val overrideUrl = runCatching { ComposeDependencies.settingsDataSource.epgUrlNow() }.getOrDefault("")
        if (overrideUrl.isNotBlank()) viewModel.parseXml(item, overrideUrl) else viewModel.parseXml(item)
        if (showToast) toast(context.getString(R.string.mlive_refresh_epg))
    }

    /** 顶部源名优先取「网络接口 → 直播接口」里配置的线路名称，而不是 m3u 文件名。 */
    private fun resolveSourceLineName(item: Live?): String {
        val currentUrl = runCatching { LiveConfig.getUrl() }.getOrNull().orEmpty()
        val lines = runCatching { ComposeDependencies.settingsDataSource.configLines(1) }.getOrDefault(emptyList())
        val matched = lines.firstOrNull { currentUrl.isNotBlank() && it.url == currentUrl }
            ?: lines.firstOrNull { it.current }
        val named = matched?.name?.trim().orEmpty()
        return if (named.isNotBlank()) named else item?.name.orEmpty()
    }

    private fun onLiveParsed(item: Live) {
        live = item
        sourceTitleState.value = resolveSourceLineName(item)
        rebuildKeepGroup()
        val epgTask = Runnable {
            if (released || live !== item) return@Runnable
            val overrideUrl = runCatching { ComposeDependencies.settingsDataSource.epgUrlNow() }.getOrDefault("")
            if (overrideUrl.isNotBlank()) viewModel.parseXml(item, overrideUrl) else viewModel.parseXml(item)
        }
        epgParseRunnable?.let { handler.removeCallbacks(it) }
        epgParseRunnable = epgTask
        handler.postDelayed(epgTask, 1_200L)

        // 计算「上次/默认频道」用于高亮展示，但进入网格不自动播放声音。
        val visible = groupsState.value
        val all = live?.groups.orEmpty()
        val pos = runCatching { LiveConfig.get().findKeepPosition(all) }.getOrDefault(intArrayOf(1, 0))
        var keepGroup = all.getOrNull(pos.getOrElse(0) { 1 })
        var index = pos.getOrElse(1) { 0 }
        if (keepGroup != null && keepGroup.isKeep) {
            val name = keepGroup.channel?.getOrNull(index)?.name
            val real = visible.firstOrNull { g -> !g.isKeep && g.channel?.any { it != null && it.name == name } == true }
            if (real != null) {
                keepGroup = real
                index = real.channel.indexOfFirst { it != null && it.name == name }
            }
        }
        if (keepGroup == null || keepGroup.isKeep) {
            keepGroup = visible.firstOrNull { !it.isKeep } ?: visible.firstOrNull()
            index = 0
        }
        keepChannelNameState.value = keepGroup?.channel?.getOrNull(index)?.name.orEmpty()

        // 若刷新发生在详情/全屏中，确保播放继续。
        if (detailVisible.value || fullscreenState.value) {
            val current = channelState.value
            val targetGroup = keepGroup
            if (current != null && targetGroup != null) {
                playChannel(targetGroup, current)
            } else if (keepGroup != null) {
                keepGroup.channel.filterNotNull().getOrNull(index)?.let { ch -> playChannel(keepGroup, ch) }
            }
        }
    }

    private fun rebuildKeepGroup() {
        val groups = live?.groups ?: return
        val alive = groups.filterNotNull()
        val existing = alive.firstOrNull { it.isKeep }
        val keepGroup: Group = existing ?: Group.create(com.onefilm.android.tv.R.string.keep).also { groups.add(0, it) }
        keepGroup.channel.clear()
        if (Setting.isLiveFavorite()) {
            val names = LiveFavoriteStore.names().toSet()
            if (names.isNotEmpty()) {
                alive.filter { !it.isKeep }
                    .flatMap { g -> g.channel.filterNotNull() }
                    .filter { names.contains(it.name) }
                    .forEach { ch -> keepGroup.add(ch) }
            }
        }
        groupsState.value = alive.filter { !it.isHidden && it.channel.isNotEmpty() }
    }

    // ---- 浏览与播放操作 ----

    fun entries(): List<MobileLiveEntry> {
        val result = ArrayList<MobileLiveEntry>()
        groupsState.value.forEach { group ->
            val name = group.name
            group.channel.filterNotNull().forEach { ch -> result.add(MobileLiveEntry(group, ch, name)) }
        }
        return result
    }

    fun openFromGrid(entry: MobileLiveEntry) {
        // 进入详情前先停掉网格预览播放器，确保主播放器独占资源。
        previewLoader.setActive(false)
        detailGroupState.value = entry.group
        detailVisible.value = true
        playChannel(entry.group, entry.channel)
    }

    fun openFullscreenFromGrid(entry: MobileLiveEntry) {
        previewLoader.setActive(false)
        detailGroupState.value = entry.group
        detailVisible.value = true
        fullscreenState.value = true
        playChannel(entry.group, entry.channel)
    }

    fun playChannel(group: Group, channel: Channel) {
        if (released) return
        val rawIndex = group.channel.indexOf(channel).coerceAtLeast(0)
        group.setPosition(rawIndex)
        groupIndexState.value = groupsState.value.indexOf(group).coerceAtLeast(0)
        channelIndexState.value = group.channel.filterNotNull().indexOf(channel).coerceAtLeast(0)
        lastPlayedNameState.value = channel.name
        errorState.value = null
        loadingState.value = true
        controller.selectGroup(group)
        controller.selectChannel(channel.group(group))
        legacy.player?.playWhenReady = true
    }

    fun leaveDetail() {
        detailVisible.value = false
        runCatching { legacy.player?.pause() }
        playingState.value = false
        if (!fullscreenState.value) previewLoader.setActive(true)
    }

    fun togglePlayPause() {
        val p = legacy.player ?: return
        if (p.isPlaying) p.pause() else p.play()
        playingState.value = p.isPlaying
    }

    fun retryChannel() {
        errorState.value = null
        loadingState.value = true
        if (channelState.value == null) loadLive(forceReload = true) else controller.refresh()
    }

    fun toggleFavorite(name: String) {
        session.toggleFavoriteByName(name)
        rebuildKeepGroup()
        favoriteRevision.intValue++
    }

    fun selectLine(index: Int) {
        val current = channelState.value ?: return
        if (index !in 0 until current.urls.size || index == current.index) return
        current.setIndex(index)
        errorState.value = null
        loadingState.value = true
        replayTitleState.value = null
        lineIndexState.value = index
        controller.refresh()
    }

    fun enterDetailGroup(g: Group) {
        detailGroupState.value = g
    }

    fun enterDetailChannelInGroup(ch: Channel) {
        val group = detailGroupState.value
            ?: ch.group
            ?: groupsState.value.firstOrNull { g -> g.channel.contains(ch) }
            ?: return
        if (detailGroupState.value != group) detailGroupState.value = group
        playChannel(group, ch)
    }

    fun epgListFor(ch: Channel?): List<EpgData> {
        epgRevision.intValue // 建立重组依赖
        if (ch == null) return emptyList()
        return ch.getData(viewModel.zoneId).list.orEmpty().filterNotNull()
    }

    fun currentProgramTitle(ch: Channel?): String? {
        val list = epgListFor(ch)
        return list.firstOrNull { it.isInRange }?.title
    }

    private fun refreshLines(channel: Channel) {
        val urls = channel.urls
        linesState.value = urls.mapIndexed { index, url ->
            LiveLineItem(
                number = index + 1,
                ipv6 = url.contains("://["),
                replay = url.contains("PLTV", true) || url.contains("TVOD", true),
                delayMs = null,
            )
        }
        lineIndexState.value = channel.index
        if (urls.size <= 1) return
        val started = urls.mapIndexed { index, url -> index to url }
        Thread {
            val measured = started.map { (index, url) ->
                index to runCatching {
                    val t0 = System.currentTimeMillis()
                    val request = okhttp3.Request.Builder().url(url).header("Range", "bytes=0-0").build()
                    com.github.catvod.net.OkHttp.client(3_000L).newCall(request).execute().use { it.isSuccessful }
                    (System.currentTimeMillis() - t0).toInt()
                }.getOrNull()
            }
            handler.post {
                if (released) return@post
                val cur = linesState.value.toMutableList()
                measured.forEach { (idx, delayMs) -> if (idx < cur.size) cur[idx] = cur[idx].copy(delayMs = delayMs) }
                linesState.value = cur
            }
        }.start()
    }

    private fun buildReplayUrl(channel: Channel, data: EpgData): String? {
        if (!supportsReplayUrl(channel)) return null
        if (data.startTime <= 0L || data.endTime <= data.startTime) return null
        val format = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
        val seek = "playseek=" + format.format(Date(data.startTime)) + "-" + format.format(Date(data.endTime))
        val url = channel.current.replaceFirst(Regex("/pltv/", RegexOption.IGNORE_CASE), "/TVOD/")
        return if (url.contains("?")) "$url&$seek" else "$url?$seek"
    }

    fun playEpgItem(index: Int) {
        val target = channelState.value ?: return
        val list = epgListFor(target)
        val data = list.getOrNull(index) ?: return
        if (data.isInRange) return
        val replayUrl = buildReplayUrl(target, data)
        if (replayUrl != null) {
            Thread {
                val ok = runCatching {
                    fun fetch(u: String): String = runCatching {
                        val request = okhttp3.Request.Builder().url(u).header("Range", "bytes=0-4096").build()
                        com.github.catvod.net.OkHttp.client(4_000L).newCall(request).execute()
                            .use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                    }.getOrDefault("")
                    fun sequence(body: String): Int? =
                        Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(body)?.groupValues?.get(1)?.toIntOrNull()
                    val liveSeq = sequence(fetch(target.current))
                    val replayBody = fetch(replayUrl)
                    val replaySeq = sequence(replayBody)
                    when {
                        replayBody.isEmpty() -> false
                        replayBody.contains("#EXT-X-ENDLIST", true) || replayBody.contains("PLAYLIST-TYPE:VOD", true) -> true
                        else -> liveSeq != null && replaySeq != null && replaySeq < liveSeq
                    }
                }.getOrDefault(false)
                handler.post {
                    if (released) return@post
                    if (!ok) {
                        toast(context.getString(R.string.mlive_replay_unavailable))
                        return@post
                    }
                    target.catchup = com.onefilm.android.tv.bean.Catchup.create().apply {
                        type = "append"
                        regex = "/PLTV/"
                        replace = "/PLTV/,/TVOD/"
                        source = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"
                    }
                    replayTitleState.value = data.title
                    controller.selectEpg(data)
                }
            }.start()
        } else if (target.hasCatchup()) {
            controller.selectEpg(data)
        } else {
            toast(context.getString(R.string.mlive_replay_unavailable))
        }
    }

    fun handleLongPressChannel(groupIndex: Int, channelIndex: Int) {
        val group = groupsState.value.getOrNull(groupIndex) ?: return
        val ch = group.channel.filterNotNull().getOrNull(channelIndex) ?: return
        if (LiveFavoriteStore.isFavorite(ch.name)) {
            favoriteRemovalState.value = ch.name
        } else {
            toggleFavorite(ch.name)
        }
    }

    fun showCastDialog() {
        runCatching {
            val manager = legacy.playerManager ?: return
            val clazz = Class.forName("com.onefilm.android.tv.ui.dialog.CastDialog")
            val dialog = clazz.getMethod("create", com.onefilm.android.tv.player.PlayerManager::class.java)
                .invoke(null, manager) as? android.app.Dialog
            dialog?.show()
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    // ---- LivePlaybackHost ----

    override fun getGroupCount(): Int = live?.groups?.size ?: 0

    override fun getGroupPosition(): Int = hostGroupPosition

    override fun getGroup(position: Int): Group = live?.groups?.getOrNull(position) ?: Group("")

    override fun isPlayerLive(): Boolean = legacy.player?.isCurrentMediaItemLive == true

    override fun hasPlaybackSession(): Boolean = legacy.player != null

    override fun isPlaybackServiceReady(): Boolean = true

    override fun restorePlaybackKey(key: String?) {
        playbackKey = key
    }

    override fun getPlayerPosition(): Long = legacy.player?.currentPosition ?: 0L

    override fun getZoneId(): ZoneId = viewModel.zoneId ?: ZoneId.systemDefault()

    override fun onCatchupRequested() = Unit

    override fun stopPlaybackForRefresh() = Unit

    override fun startPlayback(result: Result, position: Long, metadata: MediaMetadata) {
        if (released) return
        errorState.value = null
        val url = result.realUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            errorState.value = result.msg ?: context.getString(R.string.mlive_load_failed)
            loadingState.value = false
            return
        }
        playbackKey = url
        legacy.setLiveHint(replayTitleState.value == null)
        val startedAt = System.currentTimeMillis()
        legacy.start(url, url, metadata.displayTitle?.toString().orEmpty(), position, result.header)
        playerReady = false
        handler.removeCallbacks(playWatchdog)
        handler.postDelayed(playWatchdog, 8_000L)
        android.util.Log.i("LiveUrl", "portrait start title=${metadata.displayTitle} cost=${System.currentTimeMillis() - startedAt}ms")
    }

    override fun resetPlaybackForError(msg: String) {
        loadingState.value = false
        errorState.value = msg
    }

    override fun renderGroupSelection(group: Group) {
        hostGroupPosition = live?.groups?.indexOf(group)?.takeIf { it >= 0 } ?: 0
        groupIndexState.value = groupsState.value.indexOf(group).coerceAtLeast(0)
    }

    override fun renderGroupChannels(group: Group) = Unit

    override fun renderChannelSelection(channel: Channel) {
        channelState.value = channel
        if (channel.group != null) detailGroupState.value = channel.group
        channelIndexState.value = channel.group?.channel?.filterNotNull()?.indexOf(channel) ?: -1
        lastPlayedNameState.value = channel.name
        errorState.value = null
        loadingState.value = true
        replayTitleState.value = null
        tipShownForEpisode = false
        refreshLines(channel)
        viewModel.getEpg(channel)
        epgRevision.intValue++
    }

    override fun renderLineSelection(channel: Channel, show: Boolean) {
        channelState.value = channel
        lineIndexState.value = channel.index
        errorState.value = null
        loadingState.value = true
    }

    override fun renderEpgSelection(data: EpgData) {
        epgRevision.intValue++
    }

    override fun renderPlaybackMetadata(metadata: MediaMetadata) = Unit

    override fun showCatchupReady(data: EpgData) = Unit

    override fun showProgress() {
        loadingState.value = true
    }
}

// ===== 小组件 =====

@Composable
fun MobileLivePortraitScreen(
    onFullscreenChange: (Boolean) -> Unit,
    onOpenSourceSettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val host = remember { MobilePortraitLiveController(context.applicationContext) }

    DisposableEffect(host, lifecycleOwner) {
        host.attach(lifecycleOwner)
        host.registerForBackgroundMedia()
        onDispose {
            val wasFullscreen = host.fullscreenState.value
            if (wasFullscreen) {
                (context as? Activity)?.let { act ->
                    act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    runCatching {
                        WindowInsetsControllerCompat(act.window, act.window.decorView)
                            .show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                onFullscreenChange(false)
            }
            host.release()
        }
    }

    val fullscreen by host.fullscreenState
    val detailVisible by host.detailVisible

    BackHandler(enabled = !fullscreen && detailVisible) { host.leaveDetail() }

    // 仅在竖屏网格可见时允许离屏抓帧；详情/全屏/离开组合立即停掉预览队列与预览播放器。
    LaunchedEffect(detailVisible, fullscreen) {
        host.previewLoader.setActive(!detailVisible && !fullscreen)
    }

    // 全屏与竖屏方向/系统栏切换：同一 Activity 运行期切 requestedOrientation（configChanges 已含 orientation）。
    androidx.compose.runtime.LaunchedEffect(fullscreen) {
        onFullscreenChange(fullscreen)
        val act = context as? Activity ?: return@LaunchedEffect
        if (fullscreen) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            runCatching {
                val controller = WindowInsetsControllerCompat(act.window, act.window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            runCatching {
                WindowInsetsControllerCompat(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    when {
        fullscreen -> {
            // 与 LivePlayerActivity 完全一致的 LivePlayerRoute 参数接线，完整保留横屏全屏功能。
            val groupItems = host.groupsState.value.map { LiveGroupItem(it.name, it.channel.size) }
            val currentGroup = host.groupsState.value.getOrNull(host.groupIndexState.value)
            val channelItems = currentGroup?.channel?.filterNotNull()?.mapIndexed { index, ch ->
                LiveChannelItem(
                    String.format(Locale.US, "%03d", index + 1),
                    ch.name,
                    ch.logo,
                    supportsReplayUrl(ch),
                )
            }.orEmpty()
            val curChannel = host.channelState.value
            val epgItems = host.epgListFor(curChannel).map {
                LiveEpgItem(it.start, it.title, it.startTime, it.endTime)
            }
            LivePlayerRoute(
                session = host.session,
                loading = host.loadingState.value,
                showSplash = false,
                error = host.errorState.value,
                groups = groupItems,
                channels = channelItems,
                groupIndex = host.groupIndexState.value,
                channelIndex = host.channelIndexState.value,
                epg = epgItems,
                onSelectGroup = { index ->
                    host.groupsState.value.getOrNull(index)?.let { g -> host.controller.selectGroup(g) }
                },
                onSelectChannel = { index ->
                    val group = host.groupsState.value.getOrNull(host.groupIndexState.value)
                    val ch = group?.channel?.filterNotNull()?.getOrNull(index)
                    if (group != null && ch != null) {
                        host.playChannel(group, ch)
                    }
                },
                onSelectEpg = { index -> host.playEpgItem(index) },
                onLongPressChannel = { index ->
                    host.handleLongPressChannel(host.groupIndexState.value, index)
                },
                onChannelFocused = { index ->
                    currentGroup?.channel?.filterNotNull()?.getOrNull(index)?.let { host.viewModel.getEpg(it) }
                },
                onBack = { host.fullscreenState.value = false },
                onPreviousChannel = { host.controller.prevChannel() },
                onNextChannel = { host.controller.nextChannel() },
                isMobile = true,
                isLocked = host.lockedState.value,
                // 与 TV 端 LivePlayerRoute 默认画布一致（1080f）：与点播底栏尺寸统一，不再放大 1.69 倍
                canvasHeightDp = 1080f,
                onToggleLock = { host.lockedState.value = !host.lockedState.value },
                onRotate = {
                    // 真正切换横竖屏方向并保持全屏（原先只是退出全屏）
                    val act = context as? android.app.Activity
                    if (act != null) {
                        val cur = act.requestedOrientation
                        act.requestedOrientation = if (cur == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                    }
                },
                onCast = { host.showCastDialog() },
                canReplay = curChannel?.let { supportsReplayUrl(it) } ?: false,
                replayTitle = host.replayTitleState.value,
                startupLive = false,
                startupError = null,
                onRetryLive = { host.retryChannel() },
                onExitApp = { host.fullscreenState.value = false },
                onBackToVod = { host.fullscreenState.value = false },
                onStartupErrorConfirm = { host.fullscreenState.value = false },
                onStartupErrorDismiss = {},
                lines = host.linesState.value,
                lineIndex = host.lineIndexState.value,
                onSelectLine = { host.selectLine(it) },
                favoriteRemovalName = host.favoriteRemovalState.value,
                onConfirmFavoriteRemoval = {
                    host.favoriteRemovalState.value?.let { name -> host.toggleFavorite(name) }
                    host.favoriteRemovalState.value = null
                },
                onCancelFavoriteRemoval = { host.favoriteRemovalState.value = null },
                modifier = Modifier.fillMaxSize(),
            )
            // 锁屏时吞掉系统返回键，避免退回竖屏详情（与点播全屏锁屏 BackHandler 一致）
            androidx.activity.compose.BackHandler(enabled = host.lockedState.value) {}
        }

        detailVisible -> MobileLivePortraitDetail(
            host = host,
            onEnterFullscreen = { host.fullscreenState.value = true },
        )

        else -> MobileLivePortraitGrid(
            host = host,
            onOpenSettings = onOpenSourceSettings,
        )
    }
}

@Composable
private fun MobileLivePortraitGrid(
    host: MobilePortraitLiveController,
    onOpenSettings: () -> Unit,
) {
    val p = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var selectedGroupName by remember { mutableStateOf("") } // "" = 全部频道, "#fav" = 收藏, 其余为分组名
    var moreMenuOpen by remember { mutableStateOf(false) }

    host.favoriteRevision.intValue
    val allEntries = remember(host.groupsState.value, host.favoriteRevision.intValue) { host.entries() }
    // 当前节目小字按频道名预计算一次，避免每次重组对每张卡片重复遍历 EPG 列表。
    val programTitles = remember(host.groupsState.value, host.epgRevision.intValue) {
        val map = HashMap<String, String>()
        host.groupsState.value.forEach { g ->
            g.channel.filterNotNull().forEach { ch ->
                val t = host.currentProgramTitle(ch)
                if (!t.isNullOrBlank() && !map.containsKey(ch.name)) map[ch.name] = t
            }
        }
        map
    }
    val favNames = remember(host.favoriteRevision.intValue, host.groupsState.value) {
        LiveFavoriteStore.names().toSet()
    }
    val groupNames = remember(host.groupsState.value) {
        host.groupsState.value.filter { !it.isKeep }.map { it.name }
    }
    val allLabel = stringResource(R.string.mlive_all_groups)
    val favLabel = stringResource(R.string.mlive_fav_group)

    val filtered = remember(allEntries, selectedGroupName, query, favNames) {
        allEntries.filter { entry ->
            val groupOk = when {
                selectedGroupName.isEmpty() || selectedGroupName == allLabel -> true
                selectedGroupName == "#fav" || selectedGroupName == favLabel -> favNames.contains(entry.channel.name)
                else -> entry.groupName == selectedGroupName
            }
            val queryOk = query.isBlank() || entry.channel.name.contains(query.trim(), ignoreCase = true)
            groupOk && queryOk
        }
    }

    Column(
        Modifier.fillMaxSize().background(p.background),
    ) {
        Text(
            text = stringResource(R.string.mlive_title),
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = p.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().height(42.dp),
        )

        // 直播源行
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(min = 38.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(p.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = p.onSurface, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${host.sourceTitleState.value.ifBlank { stringResource(R.string.mlive_title) }} · ${allEntries.size}",
                color = p.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MobileTextAction(stringResource(R.string.mlive_refresh)) { host.loadLive(forceReload = true) }
            MobileTextAction(stringResource(R.string.mlive_sources), onClick = onOpenSettings)
            Box {
                MobileTextAction(stringResource(R.string.mlive_more)) { moreMenuOpen = true }
                DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mlive_refresh_epg)) },
                        onClick = {
                            moreMenuOpen = false
                            host.refreshEpgNow(showToast = true)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.mlive_enter_fs_now)) },
                        onClick = {
                            moreMenuOpen = false
                            host.keepChannelNameState.value.let { keepName ->
                                val target = filtered.firstOrNull { it.channel.name == keepName } ?: filtered.firstOrNull()
                                if (target != null) host.openFullscreenFromGrid(target)
                            }
                        },
                    )
                }
            }
        }

        // 搜索框（样式与 MobileSearchBar 同源：圆角 surfaceVariant 填充）
        Row(
            Modifier
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(p.surfaceVariant.copy(alpha = 0.6f))
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = p.onSurfaceVariant, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.5.sp, color = p.onSurface),
                cursorBrush = SolidColor(p.primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(stringResource(R.string.mlive_search_hint), color = p.onSurfaceVariant, fontSize = 13.sp)
                    }
                    inner()
                },
            )
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = null,
                    tint = p.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).clickable { query = "" },
                )
            }
        }

        // 分组胶囊
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item(key = "__all") {
                MobileGroupChip(label = allLabel, on = selectedGroupName.isEmpty() || selectedGroupName == allLabel) {
                    selectedGroupName = ""
                }
            }
            item(key = "__fav") {
                MobileGroupChip(label = favLabel, on = selectedGroupName == "#fav" || selectedGroupName == favLabel) {
                    selectedGroupName = "#fav"
                }
            }
            items(groupNames, key = { "grp_$it" }) { name ->
                MobileGroupChip(label = name, on = selectedGroupName == name) { selectedGroupName = name }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                host.loadingList.value && allEntries.isEmpty() -> {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = p.primary)
                }

                host.listError.value != null && allEntries.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize().padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            host.listError.value.orEmpty(),
                            color = p.onSurfaceVariant,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { host.loadLive(forceReload = true) },
                                colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                                shape = RoundedCornerShape(10.dp),
                            ) { Text(stringResource(R.string.mobile_retry)) }
                            Button(
                                onClick = onOpenSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = p.surfaceVariant, contentColor = p.onSurface),
                                shape = RoundedCornerShape(10.dp),
                            ) { Text(stringResource(R.string.mlive_go_config)) }
                        }
                    }
                }

                filtered.isEmpty() -> {
                    Text(
                        stringResource(R.string.mlive_no_match),
                        color = p.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    val lastName = host.lastPlayedNameState.value.ifBlank { host.keepChannelNameState.value }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        gridItems(filtered, key = { "${it.groupName}::${it.channel.name}" }) { entry ->
                            MobileLiveChannelCard(
                                entry = entry,
                                isLast = entry.channel.name == lastName && lastName.isNotBlank(),
                                isFav = favNames.contains(entry.channel.name),
                                programTitle = programTitles[entry.channel.name],
                                previewLoader = host.previewLoader,
                                onClick = { host.openFromGrid(entry) },
                                onToggleFav = { host.toggleFavorite(entry.channel.name) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileGroupChip(label: String, on: Boolean, onClick: () -> Unit) {
    val p = MaterialTheme.colorScheme
    Box(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (on) p.primary else p.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) p.onPrimary else p.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun MobileTextAction(text: String, onClick: () -> Unit) {
    val p = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = 38.dp).clickable(onClick = onClick).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = p.primary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MobileLiveChannelCard(
    entry: MobileLiveEntry,
    isLast: Boolean,
    isFav: Boolean,
    programTitle: String?,
    previewLoader: MobileLivePreviewLoader,
    onClick: () -> Unit,
    onToggleFav: () -> Unit,
) {
    val p = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    val url = entry.channel.current
    var previewFrame by remember(url) {
        val f = previewLoader.cachedBitmapFile(url)
        mutableStateOf<Pair<File?, Long>>(f to (f?.lastModified() ?: 0L))
    }
    LaunchedEffect(url, entry.channel.index) {
        val cached = previewLoader.cachedBitmapFile(url)
        if (cached != null) {
            previewFrame = cached to cached.lastModified()
        } else {
            previewLoader.enqueue(entry.channel) { file, ts ->
                previewFrame = file to ts
            }
        }
    }

    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.6f)
                .clip(shape)
                .background(p.surfaceVariant)
                .then(if (isLast) Modifier.border(2.dp, p.primary, shape) else Modifier),
        ) {
            // 底层回退：频道 logo（或名称占位），预览图加载不上时保持可见
            if (entry.channel.logo.isNotBlank()) {
                MobileRemoteImage(
                    rawUrl = entry.channel.logo,
                    contentDescription = entry.channel.name,
                    contentScale = ContentScale.Fit,
                    showBackground = false,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
                )
            } else {
                Text(
                    text = entry.channel.name.take(8),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                )
            }
            // 顶层优先：实时抓帧预览画面（就绪后盖在 logo 上方）
            val frameFile = previewFrame.first
            if (frameFile != null && frameFile.isFile) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(frameFile)
                        .memoryCacheKey("mlive_preview_${frameFile.absolutePath}_${previewFrame.second}")
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(entry.groupName, fontSize = 9.5.sp, color = Color.White, maxLines = 1)
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleFav,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = entry.channel.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = p.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = programTitle ?: "${entry.groupName} · ${stringResource(R.string.mlive_tap_guide)}",
            fontSize = 11.sp,
            color = p.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun MobileLivePortraitDetail(
    host: MobilePortraitLiveController,
    onEnterFullscreen: () -> Unit,
) {
    val p = MaterialTheme.colorScheme
    val ch = host.channelState.value
    val isFav = ch?.let { favTick(host, it.name) } ?: false
    val tabNames = listOf(
        stringResource(R.string.mlive_seg_category),
        stringResource(R.string.mlive_seg_channel),
        stringResource(R.string.mlive_seg_program),
        stringResource(R.string.mlive_seg_similar),
    )
    var activeTab by remember { mutableStateOf(tabNames[2]) } // 默认「节目」
    val todayText = remember { SimpleDateFormat("yyyy-MM-dd EEEE", Locale.getDefault()).format(Date()) }

    Column(Modifier.fillMaxSize().background(p.background)) {
        // 顶栏
        Row(
            Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.heightIn(min = 44.dp).clickable { host.leaveDetail() }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.mobile_back), color = p.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Text(
                text = ch?.name.orEmpty(),
                color = p.onBackground,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.heightIn(min = 44.dp).clickable { ch?.let { host.toggleFavorite(it.name) } }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isFav) stringResource(R.string.mlive_faved) else stringResource(R.string.mlive_fav),
                    color = p.onBackground,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                )
            }
            Box(
                Modifier.heightIn(min = 44.dp).clickable { activeTab = tabNames[2] }.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.mlive_guide_btn), color = p.onBackground, fontSize = 12.5.sp)
            }
        }

        // 16:9 内嵌播放器（与全屏共用 session 与 legacy，切换不重新拉流）
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black),
        ) {
            VideoSurface(session = host.session, modifier = Modifier.fillMaxSize())

            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (host.replayTitleState.value != null) stringResource(R.string.mlive_badge_replay)
                    else stringResource(R.string.mlive_badge_live),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 左下播放/暂停小按钮
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { host.togglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (host.playingState.value) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }

            // 右下全屏按钮
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onEnterFullscreen)
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.mlive_fullscreen), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            if (host.loadingState.value && host.errorState.value == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White, strokeWidth = 3.dp)
            }
            if (host.errorState.value != null) {
                Column(
                    Modifier.align(Alignment.Center).fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        host.errorState.value.orEmpty(),
                        color = Color.White,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { host.retryChannel() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    ) { Text(stringResource(R.string.mobile_retry), fontSize = 12.sp) }
                }
            }
        }

        // 四段分段控件
        Row(
            Modifier
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(p.surfaceVariant)
                .padding(3.dp),
        ) {
            tabNames.forEach { name ->
                val on = activeTab == name
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (on) p.primary else Color.Transparent)
                        .clickable { activeTab = name },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = name,
                        fontSize = 12.5.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) p.onPrimary else p.onSurfaceVariant,
                    )
                }
            }
        }

        // 内容区
        val epgItems = host.epgListFor(ch)
        val nowPlaying = epgItems.firstOrNull { it.isInRange }?.title

        when (activeTab) {
            tabNames[0] -> { // 分类
                MobileDetailHeader(
                    title = stringResource(R.string.mlive_cat_title),
                    right = "${host.groupsState.value.size}",
                    dateLine = null,
                )
                val cats = host.groupsState.value.filter { !it.isHidden && it.channel.isNotEmpty() }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)) {
                    items(cats, key = { "cat_${it.name}" }) { group ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    host.enterDetailGroup(group)
                                    activeTab = tabNames[1]
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(width = 40.dp, height = 28.dp).clip(RoundedCornerShape(6.dp))
                                    .background(p.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(group.name.take(2), fontSize = 10.sp, color = p.onSurface, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(group.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.onSurface)
                                Text("${group.channel.size}", fontSize = 11.sp, color = p.onSurfaceVariant)
                            }
                            Text("›", fontSize = 18.sp, color = p.onSurfaceVariant)
                        }
                    }
                }
            }

            tabNames[1] -> { // 频道
                val grp = host.detailGroupState.value
                    ?: ch?.group
                    ?: host.groupsState.value.firstOrNull { !it.isKeep }
                val channels = grp?.channel?.filterNotNull().orEmpty()
                MobileDetailHeader(
                    title = stringResource(R.string.mlive_channel_pick_prefix) + (grp?.name.orEmpty()),
                    right = ch?.name.orEmpty(),
                    dateLine = todayText,
                )
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)) {
                    items(channels, key = { "ch_${it.name}" }) { item ->
                        val playing = item.name == ch?.name
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { grp?.let { g -> host.playChannel(g, item) } }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MobileLiveLogoBox(logo = item.logo, name = item.name)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val prog = host.currentProgramTitle(item)
                                if (!prog.isNullOrBlank()) {
                                    Text(prog, fontSize = 11.sp, color = p.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Text(
                                text = if (playing) stringResource(R.string.mlive_playing) else stringResource(R.string.mlive_switch),
                                fontSize = 12.5.sp,
                                fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal,
                                color = p.primary,
                            )
                        }
                    }
                }
            }

            tabNames[3] -> { // 相似：上方多线路卡 + 下方相似频道
                MobileDetailHeader(
                    title = stringResource(R.string.mlive_multi_lines),
                    right = "${ch?.urls?.size ?: 0}${stringResource(R.string.mlive_line_unit)}",
                    dateLine = null,
                )
                val urls = ch?.urls.orEmpty()
                val currentIdx = ch?.index ?: 0
                val group = host.detailGroupState.value ?: ch?.group
                val similar = group?.channel?.filterNotNull().orEmpty().filter { it.name != ch?.name }.take(8)
                LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp)) {
                    items(urls.size, key = { "line_$it" }) { index ->
                        val lineUrl = urls.getOrNull(index).orEmpty()
                        val suffix = lineUrl.substringAfter("$", "").trim()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.surface)
                                .clickable { host.selectLine(index) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (suffix.isNotBlank()) suffix else "线路 ${index + 1}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.onSurface,
                                )
                                Text("URL ${index + 1}", fontSize = 11.sp, color = p.onSurfaceVariant)
                            }
                            Text(
                                text = if (index == currentIdx) stringResource(R.string.mlive_current_line) else stringResource(R.string.mlive_switch),
                                fontSize = 12.5.sp,
                                fontWeight = if (index == currentIdx) FontWeight.Bold else FontWeight.Normal,
                                color = p.primary,
                            )
                        }
                    }
                    item(key = "__similar_header") {
                        Text(
                            stringResource(R.string.mlive_similar_title),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(similar, key = { "sim_${it.name}" }) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { host.enterDetailChannelInGroup(item) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MobileLiveLogoBox(logo = item.logo, name = item.name)
                            Spacer(Modifier.width(10.dp))
                            Text(item.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = p.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.mlive_switch), fontSize = 12.5.sp, color = p.primary)
                        }
                    }
                }
            }

            else -> { // 节目（默认）
                MobileDetailHeader(
                    title = stringResource(R.string.mlive_guide_title),
                    right = nowPlaying?.let { stringResource(R.string.mlive_now_playing_prefix) + it }.orEmpty(),
                    dateLine = todayText,
                )
                if (epgItems.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.mlive_no_epg), fontSize = 13.sp, color = p.onSurfaceVariant)
                    }
                } else {
                    val currentEpgIndex = epgItems.indexOfFirst { it.isInRange }
                    // 进入当前频道「节目」Tab 时定位到当前节目（上方保留 1 条过去节目作参照），
                    // EPG 异步返回后补一次定位；用户手动上下滑动后不再自动回拉。
                    val epgListState = androidx.compose.foundation.lazy.rememberLazyListState(
                        initialFirstVisibleItemIndex = (currentEpgIndex - 1).coerceAtLeast(0),
                    )
                    var epgAutoPositioned by remember(ch?.name, activeTab) { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(ch?.name, activeTab, epgItems.isEmpty(), currentEpgIndex) {
                        if (!epgAutoPositioned && currentEpgIndex >= 0) {
                            epgListState.scrollToItem(index = (currentEpgIndex - 1).coerceAtLeast(0))
                            epgAutoPositioned = true
                        }
                    }
                    LazyColumn(
                        state = epgListState,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                    ) {
                        items(epgItems.size) { index ->
                            val d = epgItems[index]
                            val onAir = d.isInRange
                            val timeStr = d.start.ifBlank {
                                if (d.startTime > 0L) SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(d.startTime)) else ""
                            }
                            val durMin = if (d.endTime > d.startTime && d.startTime > 0L) (d.endTime - d.startTime) / 60_000L else 0L
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (onAir) p.primary.copy(alpha = 0.08f) else Color.Transparent)
                                    .then(
                                        if (onAir) Modifier.border(1.5.dp, p.primary, RoundedCornerShape(10.dp)) else Modifier,
                                    )
                                    .clickable { host.playEpgItem(index) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = timeStr,
                                    fontSize = 13.sp,
                                    fontWeight = if (onAir) FontWeight.Bold else FontWeight.Normal,
                                    color = if (onAir) p.primary else p.onSurfaceVariant,
                                    modifier = Modifier.width(48.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = d.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (onAir) FontWeight.Bold else FontWeight.Normal,
                                        color = if (onAir) p.primary else p.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (durMin > 0L) {
                                        Text(
                                            stringResource(R.string.mlive_duration_prefix) + "$durMin" + stringResource(R.string.mlive_min_unit),
                                            fontSize = 10.5.sp,
                                            color = p.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                    }
                                }
                                if (onAir) {
                                    Text(
                                        text = stringResource(R.string.mlive_on_air),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = p.background,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(p.primary)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                } else {
                                    Text(
                                        text = if (d.isFuture) stringResource(R.string.mlive_upcoming) else stringResource(R.string.mlive_aired),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = p.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun favTick(host: MobilePortraitLiveController, name: String): Boolean {
    host.favoriteRevision.intValue
    return LiveFavoriteStore.isFavorite(name)
}

@Composable
private fun MobileDetailHeader(title: String, right: String, dateLine: String?) {
    val p = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (right.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(right, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (dateLine != null) {
            Text(dateLine, fontSize = 11.sp, color = p.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun MobileLiveLogoBox(logo: String, name: String) {
    val p = MaterialTheme.colorScheme
    Box(
        Modifier.size(width = 38.dp, height = 27.dp).clip(RoundedCornerShape(5.dp)).background(p.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (logo.isNotBlank()) {
            MobileRemoteImage(
                rawUrl = logo,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                showBackground = false,
                modifier = Modifier.fillMaxSize().padding(2.dp),
            )
        } else {
            Text(name.take(3), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = p.onSurfaceVariant, maxLines = 1)
        }
    }
}
