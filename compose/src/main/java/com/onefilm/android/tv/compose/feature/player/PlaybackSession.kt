package com.onefilm.android.tv.compose.feature.player

import android.content.Context
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.LegacyChapter
import com.onefilm.android.tv.compose.bridge.LegacyEdition
import com.onefilm.android.tv.compose.bridge.LegacyPlayer
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.bridge.PlaybackHttpHeaders
import com.onefilm.android.tv.compose.bridge.LegacyTrack
import com.onefilm.android.tv.compose.bridge.ParseOutcome
import com.onefilm.android.tv.compose.bridge.PlayOption
import com.onefilm.android.tv.compose.bridge.PlaybackHistoryStore
import com.onefilm.android.tv.compose.bridge.PlaybackResolver
import com.onefilm.android.tv.compose.bridge.ResolvedPlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackEpisode(val name: String, val url: String)

/**
 * Compose 播放会话：内核统一走旧 PlayerManager（Exo/MPV、解码、轨道、偏移），
 * 这里只维护 UI 状态、选集队列和 History。
 */
object PlaybackSession {
    private const val AUTO_RETRY_MAX = 2
    private var legacy: LegacyPlayer? = null
    private var playerHolder by mutableStateOf<Player?>(null)
    private var currentUrl: String? = null
    private var currentHeaders: Map<String, String> = emptyMap()
    private var appContext: Context? = null
    private var openingApplied = false
    private var endingApplied = false
    private var subtitleOff = false
    private var audioIndex = 0
    private var videoIndex = 0
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun str(id: Int, vararg args: Any): String =
        appContext?.getString(id, *args).orEmpty()

    var historyStore: PlaybackHistoryStore? = null
    var siteKey: String = ""
        private set
    var vodId: String = ""
        private set

    var vodYear: String = ""
        private set
    var title: String = ""
        private set
    var poster: String? = null
        private set
    var flagName: String = ""
        private set
    var queue: List<PlaybackEpisode> = emptyList()
        private set
    var currentIndex by mutableIntStateOf(-1)
        private set
    /** 影片简介：详情页传入，播放器内「简介」面板展示。 */
    var description: String = ""
        private set
    /** 当前影片是否已收藏。 */
    var favorite by mutableStateOf(false)
        private set
    /** 内嵌章节 / 版次：随媒体加载异步刷新，空表示不支持。 */
    var chapters by mutableStateOf<List<LegacyChapter>>(emptyList())
        private set
    var editions by mutableStateOf<List<LegacyEdition>>(emptyList())
        private set

    var isPlaying by mutableStateOf(false)
        private set
    var isBuffering by mutableStateOf(false)
        private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** 正在用解析引擎处理当前网页地址。 */
    var parsing by mutableStateOf(false)
        private set

    /** 当前集可切换的播放地址（清晰度/备用源）。 */
    var qualityOptions: List<PlayOption> = emptyList()
        private set
    var qualityIndex by mutableIntStateOf(0)
        private set

    val qualityLabel: String
        get() = qualityOptions.getOrNull(qualityIndex)?.name?.takeIf { it.isNotBlank() }
            ?: str(R.string.common_default)

    val hasAlternatives: Boolean get() = alternatives.size > 1
    /** 当前 error 是否为"可自愈"的中间态（同源重试/线路切换），详情页据此跳过站点回退。 */
    var errorTransient by mutableStateOf(false)
        private set
    // 播放失败时自动重试（同源、同一地址），最多 2 次；成功或换集后重置。
    private var autoRetryLeft = AUTO_RETRY_MAX
    private var autoRetryToken = 0
    // 跨线路回退：详情页把全部 flags 传进来，同源重试仍失败时自动切下一条线路。
    private var alternatives: List<Pair<String, List<PlaybackEpisode>>> = emptyList()
    private var resolverRef: PlaybackResolver? = null
    private var lineSwitchUsed = 0
    /** 长按加速前的倍速，用于松开后恢复。 */
    private var speedBeforeBoost = 1f
    var resizeMode by mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
        private set
    var softwareDecode by mutableStateOf(false)
        private set
    var textureRender by mutableStateOf(
        runCatching { ComposeDependencies.settingsDataSource.load().renderTexture }.getOrDefault(false),
    )
        private set
    var engineMpv by mutableStateOf(false)
        private set
    private var lastPlayExtras: com.onefilm.android.tv.compose.bridge.ResolvedPlaybackExtras? = null
    var subtitleLabel by mutableStateOf(str(R.string.common_default))
        private set
    var audioLabel by mutableStateOf(str(R.string.common_default))
        private set
    var videoLabel by mutableStateOf(str(R.string.common_default))
        private set
    var textOffsetMs by mutableLongStateOf(0L)
        private set
    var audioOffsetMs by mutableLongStateOf(0L)
        private set
    var openingMs by mutableLongStateOf(0L)
        private set
    var endingMs by mutableLongStateOf(0L)
        private set

    val castHeaders: Map<String, String> get() = currentHeaders
    val player: Player? get() = playerHolder
    val legacyPlayer: LegacyPlayer? get() = legacy
    val url: String? get() = currentUrl
    val currentEpisode: PlaybackEpisode? get() = queue.getOrNull(currentIndex)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            // 播放器可能自行重连成功（例如刚开始网络没就绪），此时旧的
            // 错误提示必须跟着消失，否则会一直挂在小窗/全屏上。
            if (playing) {
                error = null
                autoRetryLeft = AUTO_RETRY_MAX
                lineSwitchUsed = 0
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            isBuffering = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) {
                error = null
                durationMs = playerHolder?.duration?.coerceAtLeast(0L) ?: 0L
                refreshTrackLabels()
                refreshMediaOptions()
            }
            if (state == Player.STATE_ENDED) {
                isPlaying = false
                // 自然播完将当前集历史进度归零（已看完标记），下次重进从头播而非从片尾播
                saveHistory(overridePositionMs = 0L)
                // 「播完当前集停」定时：本次到点只停播不连播，并自动复位单次标记
                val stopAfterThis = sleepAfterCurrentEpisode
                if (stopAfterThis) {
                    sleepAfterCurrentEpisode = false
                    sleepTimerLabel = ""
                }
                // 自然播完也要自动下一集（片尾标记之外的第二道保险）
                val context = appContext
                if (!stopAfterThis && context != null && currentIndex + 1 < queue.size) {
                    scope.launch {
                        playEpisode(context, currentIndex + 1, ComposeDependencies.playbackResolver)
                    }
                }
            }
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            refreshTrackLabels()
            if (playerHolder?.duration ?: 0L > 0L) durationMs = playerHolder?.duration ?: durationMs
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (playerHolder?.duration ?: 0L > 0L) durationMs = playerHolder?.duration ?: durationMs
        }

        override fun onPlayerError(playerError: PlaybackException) {
            isBuffering = false
            errorTransient = false
            val message = playerError.message ?: str(R.string.player_play_failed)
            // 同源自动重试：最多 2 次，每次间隔 1.5 秒；仍失败才把错误交给 UI。
            if (autoRetryLeft > 0 && currentUrl != null) {
                autoRetryLeft--
                val attempt = AUTO_RETRY_MAX - autoRetryLeft
                errorTransient = true
                error = str(R.string.player_auto_retry, message, attempt, AUTO_RETRY_MAX)
                val token = ++autoRetryToken
                scope.launch {
                    delay(1_500L)
                    if (token == autoRetryToken && error != null) retry()
                }
                return
            }
            // 同源两次重试仍失败：如果详情页提供了其它线路，自动切下一条。
            if (alternatives.size > 1 && lineSwitchUsed < alternatives.size - 1) {
                errorTransient = true
                if (tryNextLine()) return
                errorTransient = false
            }
            error = message
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            this@PlaybackSession.repeatMode = repeatMode
        }
    }

    private val legacyListener = object : LegacyPlayerListener {
        override fun onPrepare() {
            error = null
            attachPlayer(legacy?.player)
            refreshMediaOptions()
        }

        override fun onTracksChanged() {
            refreshTrackLabels()
            refreshMediaOptions()
        }

        override fun onDecodeChanged() {
            softwareDecode = legacy?.isSoftwareDecode() == true
        }

        override fun onError(message: String) {
            error = message
        }

        override fun onPlayerRebuild(player: Player?) {
            engineMpv = legacy?.isMpv() == true
            attachPlayer(player)
        }
    }

    private fun attachPlayer(player: Player?) {
        if (playerHolder !== player) {
            playerHolder?.removeListener(playerListener)
            playerHolder = player
            player?.addListener(playerListener)
        }
        // 播放器重建/切集后必须重新应用倍速，否则界面显示 2x 而实际是 1x
        (player as? androidx.media3.mpvplayer.MpvPlayer)?.setResizeMode(resizeMode)
        if (speed != 1f) applySpeed(player)
        isPlaying = player?.isPlaying == true
        repeatMode = player?.repeatMode ?: Player.REPEAT_MODE_OFF
        durationMs = player?.duration?.takeIf { it > 0 } ?: durationMs
    }

    private fun applySpeed(target: Player?) {
        target ?: return
        runCatching { target.playbackParameters = PlaybackParameters(speed) }
    }

    private fun ensureLegacy(): LegacyPlayer? {
        legacy?.let { return it }
        val created = ComposeDependencies.legacyPlayerFactory.create()
        created.listener = legacyListener
        legacy = created
        return created
    }

    fun bindPlayerView(view: PlayerView) {
        legacy?.bindPlayerView(view)
    }

    fun attachMpvSurface(surface: Surface?) {
        legacy?.attachMpvSurface(surface)
    }

    fun isMpv(): Boolean = legacy?.isMpv() == true

    fun setEngine(mpv: Boolean) {
        val target = mpv && (legacy?.isMpvEngineAvailable() ?: true)
        legacy?.setEngine(target)
        // 以底层实际运行的引擎为准：DRM/SMB 强制 Exo 或 native 不可用时 UI 不得伪装成 MPV
        engineMpv = legacy?.isMpv() == true
        if (target && !engineMpv) {
            appContext?.let {
                android.widget.Toast.makeText(it, "当前片源需使用 Exo 引擎解码，已保持 Exo", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        attachPlayer(legacy?.player)
    }

    fun toggleDecode() {
        legacy?.toggleDecode()
        softwareDecode = legacy?.isSoftwareDecode() == true
    }

    val decodeLabel: String get() = legacy?.decodeText() ?: if (softwareDecode) str(R.string.player_decode_sw) else str(R.string.player_decode_hw)
    val renderLabel: String get() = if (textureRender) "Texture" else "Surface"
    val resizeLabel: String
        get() = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH -> str(R.string.player_resize_16_9)
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT -> str(R.string.player_resize_4_3)
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> str(R.string.player_resize_fill)
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> str(R.string.player_resize_crop)
            else -> str(R.string.player_resize_original)
        }

    fun toggleRenderMode() {
        applyRenderMode(!textureRender, persist = true)
    }

    /** 统一更新会话内渲染模式（供设置页与播放器内切换共用），使当前播放会话立即响应无需重启 App。 */
    fun applyRenderMode(texture: Boolean, persist: Boolean = true) {
        if (texture && legacy?.isMpv() == true) {
            appContext?.let {
                android.widget.Toast.makeText(it, "MPV 引擎固定使用 Surface 输出", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        textureRender = texture
        runCatching { legacy?.setRender(if (texture) 1 else 0) }
        if (persist) {
            runCatching { ComposeDependencies.settingsDataSource.setRenderTexture(texture) }
        }
    }

    fun cycleResizeMode() {
        // 与旧版播放器一致：原始 → 16:9 → 4:3 → 填充 → 裁剪
        resizeMode = (resizeMode + 1) % 5
        (playerHolder as? androidx.media3.mpvplayer.MpvPlayer)?.setResizeMode(resizeMode)
    }

    fun cycleSubtitle() {
        val tracks = legacy?.tracks()?.filter { it.type == C.TRACK_TYPE_TEXT }.orEmpty()
        if (tracks.isEmpty()) {
            subtitleLabel = str(R.string.player_no_subtitle)
            return
        }
        val selectedIdx = tracks.indexOfFirst { it.selected }
        val target = PlaybackLogicRules.nextSubtitleTarget(selectedIdx, subtitleOff || selectedIdx < 0, tracks.size)
        when {
            target == PlaybackLogicRules.NO_TRACKS -> subtitleLabel = str(R.string.player_no_subtitle)
            target == PlaybackLogicRules.TURN_OFF -> {
                val current = tracks.getOrNull(selectedIdx) ?: tracks.first()
                legacy?.selectTrack(current.copy(selected = false))
                subtitleOff = true
                subtitleLabel = str(R.string.common_off)
            }
            else -> {
                val next = tracks.getOrNull(target) ?: tracks.first()
                legacy?.selectTrack(next.copy(selected = true))
                subtitleOff = false
                subtitleLabel = next.name
            }
        }
    }

    val subtitleScale: Float get() = legacy?.subtitleScale() ?: 1f
    val subtitlePosition: Float get() = legacy?.subtitlePosition() ?: 0f
    val subtitleColor: String get() = legacy?.subtitleColorLabel() ?: str(R.string.player_color_white)
    fun cycleSubtitleScale() { legacy?.cycleSubtitleScale() }
    fun cycleSubtitlePosition() { legacy?.cycleSubtitlePosition() }
    fun cycleSubtitleColor() { legacy?.cycleSubtitleColor() }

    fun cycleAudio() {
        val tracks = legacy?.tracks()?.filter { it.type == C.TRACK_TYPE_AUDIO }.orEmpty()
        if (tracks.isEmpty()) {
            audioLabel = str(R.string.player_no_audio_track)
            return
        }
        audioIndex = (audioIndex + 1) % tracks.size
        val next = tracks[audioIndex]
        legacy?.selectTrack(next.copy(selected = true))
        audioLabel = audioTrackDisplayName(next)
    }

    fun cycleVideo() {
        val tracks = legacy?.tracks()?.filter { it.type == C.TRACK_TYPE_VIDEO }.orEmpty()
        if (tracks.isEmpty()) {
            videoLabel = str(R.string.player_no_video_track)
            return
        }
        videoIndex = (videoIndex + 1) % tracks.size
        val next = tracks[videoIndex]
        legacy?.selectTrack(next.copy(selected = true))
        videoLabel = next.name
    }

    fun shiftTextOffset(deltaMs: Long) {
        textOffsetMs = (textOffsetMs + deltaMs).coerceIn(-120_000L, 120_000L)
        legacy?.setTextOffset(textOffsetMs)
    }

    fun shiftAudioOffset(deltaMs: Long) {
        audioOffsetMs = (audioOffsetMs + deltaMs).coerceIn(-120_000L, 120_000L)
        legacy?.setAudioOffset(audioOffsetMs)
    }

    /** 同步引擎当前真实偏移初值（面板打开或起播后调用，避免菜单显示与实际脱节）。 */
    fun syncOffsetsFromEngine() {
        runCatching { textOffsetMs = legacy?.textOffset() ?: textOffsetMs }
        runCatching { audioOffsetMs = legacy?.audioOffset() ?: audioOffsetMs }
    }

    private fun refreshTrackLabels() {
        val tracks = legacy?.tracks().orEmpty()
        val selectedText = tracks.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.selected }
        subtitleLabel = selectedText?.name ?: str(R.string.common_off)
        val selectedAudio = tracks.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.selected }
        audioLabel = selectedAudio?.let { audioTrackDisplayName(it) } ?: str(R.string.common_default)
        val selectedVideo = tracks.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.selected }
        videoLabel = selectedVideo?.name ?: str(R.string.common_default)
    }

    /** 刷新章节/版次列表；媒体信息异步加载，菜单据此决定是否置灰。 */
    private fun refreshMediaOptions() {
        val target = legacy ?: return
        val nextChapters = target.chapters()
        if (nextChapters != chapters) chapters = nextChapters
        val nextEditions = target.editions()
        if (nextEditions != editions) editions = nextEditions
    }

    /** 选择章节（跳转到章节起点），面板保持打开。 */
    fun selectChapter(index: Int) {
        legacy?.selectChapter(index)
        chapters = legacy?.chapters() ?: chapters
    }

    /** 选择版次，面板保持打开。 */
    fun selectEdition(index: Int) {
        legacy?.selectEdition(index)
        editions = legacy?.editions() ?: editions
    }

    /** 收藏 / 取消收藏当前影片。 */
    fun toggleFavorite() {
        val store = runCatching { ComposeDependencies.favoriteStore }.getOrNull() ?: return
        runCatching {
            store.toggle(siteKey, vodId, "", title, poster)
            favorite = store.isFavorite(siteKey, vodId)
        }.onFailure {
            // 收藏失败时至少把状态翻回来，避免界面与数据不一致
            favorite = !favorite
        }
    }

    fun setQueue(
        key: String,
        id: String,
        vodTitle: String,
        vodPoster: String?,
        flag: String,
        episodes: List<PlaybackEpisode>,
        index: Int,
        vodYear: String = "",
        vodDesc: String = "",
    ) {
        val changedContent = key != siteKey || id != vodId
        siteKey = key
        vodId = id
        this.vodYear = vodYear
        title = vodTitle
        poster = vodPoster
        description = vodDesc
        flagName = flag
        queue = episodes
        currentIndex = index.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
        if (changedContent) {
            // AI 字幕默认关闭（仅运行态会话开关，不写持久偏好）：进入新影片/新播放默认不自动开启识别
            runCatching { ComposeDependencies.aiSubtitle?.setEnabled(false) }
            clearSleepTimer()
        }
        favorite = runCatching { ComposeDependencies.favoriteStore.isFavorite(key, id) }.getOrDefault(false)
    }

    /** 详情页把全部线路传进来，播放失败时用于自动回退。 */
    fun setAlternatives(list: List<Pair<String, List<PlaybackEpisode>>>) {
        alternatives = list
        lineSwitchUsed = 0
    }

    /** 手动切换清晰度 / 备用地址（保持当前播放进度与请求头）。 */
    fun selectQuality(index: Int) {
        val ctx = appContext ?: return
        val option = qualityOptions.getOrNull(index) ?: return
        if (option.url.isBlank()) return
        play(ctx, option.url, positionMs(), currentHeaders, qualityOptions)
    }

    /** 手动切换线路：循环到下一路，与旧播放器「换源」一致。 */
    fun switchLine() {
        val ctx = appContext ?: return
        val resolver = resolverRef ?: ComposeDependencies.playbackResolver
        if (alternatives.size < 2) return
        val current = alternatives.indexOfFirst { it.first == flagName }
        val next = alternatives.getOrNull((current.coerceAtLeast(0) + 1) % alternatives.size) ?: return
        flagName = next.first
        queue = next.second
        currentIndex = currentIndex.coerceIn(0, (next.second.size - 1).coerceAtLeast(0))
        error = null
        lineSwitchUsed = 0
        scope.launch { playEpisode(ctx, currentIndex, resolver, overrideStartMs = positionMs()) }
    }

    /** 当前可用的线路名（供播放器线路面板使用）。 */
    val lineNames: List<String> get() = alternatives.map { it.first }

    /** 切换到指定线路。 */
    fun switchLineTo(name: String) {
        val ctx = appContext ?: return
        if (name == flagName) return
        val target = alternatives.firstOrNull { it.first == name } ?: return
        val resolver = resolverRef ?: ComposeDependencies.playbackResolver
        flagName = target.first
        queue = target.second
        currentIndex = currentIndex.coerceIn(0, (target.second.size - 1).coerceAtLeast(0))
        error = null
        lineSwitchUsed = 0
        scope.launch { playEpisode(ctx, currentIndex, resolver, overrideStartMs = positionMs()) }
    }

    private fun tryNextLine(): Boolean {
        val ctx = appContext ?: return false
        val resolver = resolverRef ?: ComposeDependencies.playbackResolver
        val current = alternatives.indexOfFirst { it.first == flagName }
        if (current < 0) return false
        val next = alternatives.getOrNull(current + 1) ?: return false
        lineSwitchUsed++
        flagName = next.first
        queue = next.second
        currentIndex = currentIndex.coerceIn(0, (next.second.size - 1).coerceAtLeast(0))
        autoRetryLeft = AUTO_RETRY_MAX
        error = str(R.string.player_line_unavailable, next.first)
        scope.launch { playEpisode(ctx, currentIndex, resolver, overrideStartMs = positionMs()) }
        return true
    }

    fun play(
        context: Context,
        url: String,
        startMs: Long = 0L,
        headers: Map<String, String> = emptyMap(),
        options: List<PlayOption> = emptyList(),
        extras: com.onefilm.android.tv.compose.bridge.ResolvedPlaybackExtras? = null,
    ) {
        // 解析失败时个别站点会返回 "null"/空串，交给播放器会触发 okhttp/引擎异常，这里直接拦掉。
        if (url.isBlank() || url.equals("null", ignoreCase = true)) {
            error = str(R.string.player_episode_resolve_failed)
            return
        }
        // 不再每次起播强制关闭 AI 字幕：尊重用户在设置页开启的总开关与跨集保持状态
        appContext = context.applicationContext
        currentHeaders = headers
        // 广告过滤的 PTS 探测需要同一套请求头，否则部分 CDN 会 403/超时。
        PlaybackHttpHeaders.headers = headers
        qualityOptions = options
        qualityIndex = options.indexOfFirst { it.url == url }.coerceAtLeast(0)
        val target = ensureLegacy() ?: return
        if (currentUrl != url) {
            currentUrl = url
            error = null
            autoRetryLeft = AUTO_RETRY_MAX
            autoRetryToken++
            openingApplied = false
            endingApplied = false
            subtitleOff = false
            audioIndex = 0
            durationMs = 0L
            // 换片源后章节/版次需要重新读取，避免沿用上一集的列表
            chapters = emptyList()
            editions = emptyList()
        }
        lastPlayExtras = extras
        if (extras != null) {
            target.startWithExtras(url, siteKey, title, startMs, headers, extras)
        } else {
            target.start(url, siteKey, title, startMs, headers)
        }
        engineMpv = target.isMpv()
        attachPlayer(target.player)
        target.player?.play()
    }

    private var playGeneration: Int = 0
    private var playEpisodeJob: kotlinx.coroutines.Job? = null
    private var preloadJob: kotlinx.coroutines.Job? = null

    fun playEpisode(
        context: Context,
        index: Int,
        resolver: PlaybackResolver,
        overrideStartMs: Long? = null,
        onResult: ((Boolean) -> Unit)? = null,
    ) {
        resolverRef = resolver
        val item = queue.getOrNull(index)
        if (item == null) {
            onResult?.invoke(false)
            return
        }
        val key = siteKey
        val flag = flagName
        error = null
        playEpisodeJob?.cancel()
        preloadJob?.cancel()
        val generation = ++playGeneration
        playEpisodeJob = scope.launch {
            val resolved = resolvePlayable(resolver, key, flag, item.url)
            // 代次/取消双重校验：用户已切集、退出详情或释放播放器时，慢解析结果绝不覆盖新会话或幽灵起播
            if (!isActive || generation != playGeneration) return@launch
            if (resolved == null) {
                error = str(R.string.player_episode_resolve_failed)
                onResult?.invoke(false)
                return@launch
            }
            currentIndex = index
            val history = historyStore?.find(key, vodId)
            if (!isActive || generation != playGeneration) return@launch
            val start = overrideStartMs ?: if (history?.episodeUrl == item.url) {
                maxOf(history.positionMs, history.openingMs)
            } else {
                history?.openingMs ?: 0L
            }
            // 片头/片尾属于整部剧，切换选集后继续沿用。
            if (history != null) {
                setMarks(history.openingMs, history.endingMs)
            } else {
                setMarks(0L, 0L)
            }
            play(context, resolved.url, start, resolved.headers, resolved.options, extras = resolved.toPlayExtras())
            // 切集后播放器可能重建或重置参数，这里必须重新应用倍速
            applySpeed(playerHolder)
            if (history?.episodeUrl == item.url && history.speed > 0f) {
                updateSpeed(history.speed)
            }
            saveHistory()
            onResult?.invoke(true)
            preloadNext(resolver)
        }
    }

    /** 解析下一集地址并交给旧 PlayerManager 预加载。 */
    fun preloadNext(resolver: PlaybackResolver) {
        if (!runCatching { ComposeDependencies.settingsDataSource.isPreloadNextEnabled() }.getOrDefault(true)) return
        val next = queue.getOrNull(currentIndex + 1) ?: return
        val key = siteKey
        val flag = flagName
        val generation = playGeneration
        preloadJob?.cancel()
        preloadJob = scope.launch {
            val resolved = resolver.resolve(key, flag, next.url) ?: return@launch
            if (!isActive || generation != playGeneration) return@launch
            // 需要解析的地址预加载代价太大（会起 WebView），等真正切集时再解析
            if (resolved.needParse) return@launch
            legacy?.preloadWithHeaders(resolved.url, key, title, resolved.headers)
        }
    }

    /** 解析真实地址；needParse 时先过解析引擎。失败返回 null。 */
    suspend fun resolvePlayable(
        resolver: PlaybackResolver,
        key: String,
        flag: String,
        episodeUrl: String,
    ): ResolvedPlayback? {
        val resolved = resolver.resolve(key, flag, episodeUrl) ?: return null
        if (!resolved.needParse) return resolved
        val parseEngine = ComposeDependencies.parseEngine
        // 解析引擎不可用/失败时绝不把未解析的网页地址回退给播放器当媒体播
        if (!parseEngine.available) return null
        // 与原生 ParseJob 一致：解析目标用提取后的 resolved.url（result.url.v()），并透传 spider playUrl 路由前缀；
        // 解析成功后保留站点下发的 format/drm/subs 等 MediaItem 附加参数。
        val outcome = parseEngine.parseWithRoute(resolved.url, null, resolved.headers, flag, key, resolved.parseRoute)
        if (!outcome.isSuccess || outcome.url.isBlank()) return null
        return resolved.copy(
            url = outcome.url,
            headers = outcome.headers.ifEmpty { resolved.headers },
            needParse = false,
        )
    }

    /** 手动解析当前集：engine 为空表示配置里的默认解析。 */
    suspend fun parseAndPlay(engine: String?): Boolean {
        val ctx = appContext ?: return false
        val source = currentEpisode?.url?.takeIf { it.isNotBlank() } ?: currentUrl ?: return false
        val parseEngine = ComposeDependencies.parseEngine
        if (!parseEngine.available) return false
        parsing = true
        val outcome = try {
            parseEngine.parse(source, engine, currentHeaders, flagName, siteKey)
        } catch (e: Exception) {
            ParseOutcome.failure
        } finally {
            parsing = false
        }
        if (!outcome.isSuccess) return false
        // 保留原集的 DRM / format / 外挂字幕 extras，防止解析回跳后 DRM 源绕过 Exo 拦截进入 MPV
        play(ctx, outcome.url, positionMs(), outcome.headers, extras = lastPlayExtras)
        return true
    }

    fun toggle() {
        val target = playerHolder ?: return
        if (target.isPlaying) {
            target.pause()
            saveHistory()
        } else {
            target.play()
        }
    }

    /** 应用退到后台且“后台播放=关”时调用：暂停并保存一次进度。 */
    fun pause() {
        playerHolder?.pause()
        saveHistory()
    }

    fun seekTo(positionMs: Long) {
        playerHolder?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        val target = playerHolder ?: return
        val duration = target.duration
        val max = if (duration > 0) duration else Long.MAX_VALUE
        target.seekTo((target.currentPosition + deltaMs).coerceIn(0L, max))
    }

    fun updateSpeed(value: Float) {
        speed = value
        playerHolder?.setPlaybackParameters(PlaybackParameters(value))
    }

    fun cycleSpeed() {
        val values = speedPresets
        if (values.isEmpty()) return
        val current = values.indexOfFirst { kotlin.math.abs(it - speed) < 0.011f }
        val next = values[(current.takeIf { it >= 0 }?.plus(1) ?: values.indexOfFirst { it >= 1f }.coerceAtLeast(0)) % values.size]
        updateSpeed(next)
    }

    /** 倍速面板的预设档位（来自旧 SpeedSetting）。 */
    val speedPresets: List<Float>
        get() = runCatching { ComposeDependencies.settingsDataSource.speedPresets().toList() }
            .getOrDefault(listOf(0.5f, 0.8f, 1f, 1.2f, 1.5f, 2f, 3f, 5f))

    /** 倍速文案：与旧播放器一致，一位小数（1.0x / 0.8x），两位小数时保留两位。 */
    fun speedText(value: Float): String =
        if (kotlin.math.abs(value * 10 - kotlin.math.round(value * 10)) < 0.001f) {
            "%.1fx".format(value)
        } else {
            "%.2fx".format(value)
        }

    /** 长按倍速：没有加速时切到 2x，已加速则恢复。与旧播放器长按「倍速」一致。 */
    fun toggleBoost() {
        if (speed >= 2f - 0.011f) {
            updateSpeed(speedBeforeBoost.coerceAtLeast(1f))
        } else {
            speedBeforeBoost = speed
            updateSpeed(2f)
        }
    }

    /** 当前媒体的全部轨道（音轨/字幕/视频轨），供轨道面板使用。 */
    fun tracks(): List<LegacyTrack> = legacy?.tracks().orEmpty()

    /** 选择指定轨道。 */
    fun selectTrack(track: LegacyTrack) {
        legacy?.selectTrack(track)
        // 立即回写标签，避免面板选完底栏还显示旧轨道名
        refreshTrackLabels()
    }

    /** 挂载外挂字幕（本地文件路径或 http 地址）。 */
    fun addSubtitle(name: String, url: String, lang: String = "") {
        legacy?.addSubtitle(name.ifBlank { "Subtitle" }, url, lang)
    }

    fun retry() {
        val target = legacy ?: return
        val url = currentUrl ?: return
        val position = positionMs()
        error = null
        target.start(url, siteKey, title, position, currentHeaders)
        attachPlayer(target.player)
        target.player?.play()
    }

    fun replay() {
        seekTo(0L)
        playerHolder?.play()
    }

    fun refresh() {
        retry()
    }

    fun toggleRepeat() {
        legacy?.toggleRepeat()
        repeatMode = playerHolder?.repeatMode ?: repeatMode
    }

    fun playPrevious(context: Context, resolver: PlaybackResolver) {
        val index = currentIndex - 1
        if (index >= 0) playEpisode(context, index, resolver)
    }

    fun playNext(context: Context, resolver: PlaybackResolver) {
        val index = currentIndex + 1
        if (index < queue.size) playEpisode(context, index, resolver)
    }

    fun positionMs(): Long = playerHolder?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun setMarks(opening: Long, ending: Long) {
        openingMs = opening.coerceAtLeast(0L)
        endingMs = ending.coerceAtLeast(0L)
        openingApplied = false
        endingApplied = false
    }

    fun markOpening() {
        openingMs = positionMs()
        openingApplied = true
        saveHistory()
    }

    /** 长按片头：清除片头标记。 */
    fun clearOpening() {
        openingMs = 0L
        openingApplied = true
        saveHistory()
    }

    /** 长按片尾：清除片尾标记。 */
    fun clearEnding() {
        endingMs = 0L
        endingApplied = true
        saveHistory()
    }

    fun markEnding() {
        endingMs = positionMs()
        // 按下片尾时当前位置就是片尾起点，必须立刻判定并跳过（旧逻辑把它标记成“已处理”，所以永远不跳）
        endingApplied = false
        saveHistory()
        enforceMarkers()
    }

    fun enforceMarkers() {
        val target = playerHolder ?: return
        if (!openingApplied && openingMs > 1_000L && durationMs > 0L) {
            // 只有位于合理片头区间（<=20% 时长）才自动跳，剧中间误标不强行跳转
            if (PlaybackLogicRules.shouldSkipOpening(openingMs, durationMs) && target.currentPosition < openingMs - 1_500L) {
                target.seekTo(openingMs)
            }
            openingApplied = true
        }
        if (!endingApplied && endingMs > 1_000L) {
            // 只有位于合理片尾区间（>=70% 时长）才触发跳集，剧中间误标不触发连环跳
            if (!PlaybackLogicRules.shouldTriggerEnding(endingMs, durationMs, target.currentPosition)) {
                // 不在合理片尾区间：本次不触发自动跳集（标记值保留供用户手动管理）
                if (endingMs >= durationMs || durationMs <= 0L) return
                endingApplied = true
                return
            }
            endingApplied = true
            val context = appContext
            if (context != null && currentIndex + 1 < queue.size) {
                scope.launch {
                    playEpisode(context, currentIndex + 1, ComposeDependencies.playbackResolver)
                }
            } else {
                target.pause()
            }
        }
    }

    // ---------- 睡眠定时（会话内单任务计时，不写持久化，换影片/停止时复位） ----------

    private var sleepTimerJob: kotlinx.coroutines.Job? = null
    private var sleepAfterCurrentEpisode: Boolean = false
    private var sleepDeadlineMs: Long = 0L
    var sleepTimerLabel by mutableStateOf("")

    val sleepStopAfterEpisodeEnabled: Boolean get() = sleepAfterCurrentEpisode

    fun setSleepTimerMinutes(minutes: Int) {
        clearSleepTimer()
        if (minutes <= 0) return
        sleepDeadlineMs = System.currentTimeMillis() + minutes * 60_000L
        updateSleepRemainingLabel(minutes)
        sleepTimerJob = scope.launch {
            while (true) {
                val remainMs = sleepDeadlineMs - System.currentTimeMillis()
                if (remainMs <= 0L) break
                val waitMs = remainMs.coerceAtMost(30_000L)
                kotlinx.coroutines.delay(waitMs)
                if (sleepDeadlineMs <= 0L) break
                updateSleepRemainingLabel(((sleepDeadlineMs - System.currentTimeMillis() + 59_999L) / 60_000L).toInt())
            }
            if (sleepDeadlineMs > 0L) {
                sleepAfterCurrentEpisode = false
                saveHistory()
                pause()
            }
            sleepTimerJob = null
            sleepDeadlineMs = 0L
            sleepTimerLabel = ""
        }
    }

    fun setSleepStopAfterEpisode(enabled: Boolean) {
        clearSleepTimer()
        sleepAfterCurrentEpisode = enabled
        sleepTimerLabel = if (enabled) str(R.string.player_sleep_timer) + " · 1ep" else ""
    }

    fun clearSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepDeadlineMs = 0L
        sleepAfterCurrentEpisode = false
        sleepTimerLabel = ""
    }

    private fun updateSleepRemainingLabel(minutes: Int) {
        val m = minutes.coerceAtLeast(1)
        sleepTimerLabel = "${m}m"
    }

    /** 播放信息 OSD 数据快照（分辨率/帧率/编码/HDR/内核与软硬解/音轨参数）。 */
    fun playbackInfoLines(): List<String> {
        val out = ArrayList<String>()
        val p = playerHolder
        val tracks = p?.currentTracks
        if (tracks != null) {
            var videoFormat: androidx.media3.common.Format? = null
            var audioFormat: androidx.media3.common.Format? = null
            for (g in tracks.groups) {
                for (i in 0 until g.length) {
                    if (g.isTrackSelected(i)) {
                        val f = g.getTrackFormat(i)
                        if (f.width > 0 && videoFormat == null) videoFormat = f
                        if (f.channelCount > 0 && audioFormat == null) audioFormat = f
                    }
                }
            }
            if (videoFormat != null) {
                val vf = videoFormat
                val fps = if (vf.frameRate > 0f) String.format(java.util.Locale.US, " · %.1f fps", vf.frameRate) else ""
                val codec = vf.codecs?.substringAfterLast('.')?.uppercase(java.util.Locale.US).orEmpty()
                val hdr = when (vf.colorInfo?.colorTransfer) {
                    androidx.media3.common.C.COLOR_TRANSFER_ST2084 -> " · HDR10"
                    androidx.media3.common.C.COLOR_TRANSFER_HLG -> " · HLG"
                    else -> ""
                }
                out.add("视频  ${vf.width}×${vf.height}$fps${if (codec.isNotBlank()) " · $codec" else ""}$hdr")
            }
            if (audioFormat != null) {
                val af = audioFormat
                val ac = af.codecs?.substringAfterLast('.')?.uppercase(java.util.Locale.US).orEmpty()
                val ch = if (af.channelCount > 0) "${af.channelCount}ch" else ""
                val sr = if (af.sampleRate > 0) "${af.sampleRate / 1000}kHz" else ""
                out.add(listOf("音频", ac, ch, sr).filter { it.isNotBlank() }.joinToString(" · "))
            }
        }
        out.add("内核  " + (if (engineMpv) "MPV" else "ExoPlayer") + " · " + decodeLabel)
        return out
    }

    fun saveHistory(overridePositionMs: Long? = null) {
        val item = queue.getOrNull(currentIndex) ?: return
        val position = overridePositionMs ?: positionMs()
        val duration = durationMs
        if (duration <= 0L || (overridePositionMs == null && position <= 0L)) return
        historyStore?.save(
            key = siteKey,
            id = vodId,
            title = title,
            poster = poster,
            flag = flagName,
            episodeName = item.name,
            episodeUrl = item.url,
            positionMs = position,
            durationMs = duration,
            speed = speed,
            openingMs = openingMs,
            endingMs = endingMs,
        )
    }

    private fun cancelPendingPlayTasks() {
        // 递增代次 + 取消协程双保险：即便底层阻塞调用不响应取消，回来后也会被代次校验丢弃
        playGeneration++
        playEpisodeJob?.cancel()
        playEpisodeJob = null
        preloadJob?.cancel()
        preloadJob = null
    }

    fun stop() {
        clearSleepTimer()
        cancelPendingPlayTasks()
        saveHistory()
        playerHolder?.pause()
        playerHolder?.clearMediaItems()
        currentUrl = null
        isPlaying = false
        isBuffering = false
        durationMs = 0L
        error = null
    }

    fun release() {
        cancelPendingPlayTasks()
        saveHistory()
        playerHolder?.removeListener(playerListener)
        playerHolder = null
        legacy?.listener = null
        legacy?.release()
        legacy = null
        currentUrl = null
        isPlaying = false
        isBuffering = false
        durationMs = 0L
        error = null
    }
}
