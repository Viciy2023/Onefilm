package com.onefilm.android.tv.compose.feature.player

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.media3.common.Player
import com.onefilm.android.tv.compose.bridge.LegacyChapter
import com.onefilm.android.tv.compose.bridge.LegacyEdition
import com.onefilm.android.tv.compose.bridge.LegacyPlayer
import com.onefilm.android.tv.compose.bridge.LegacyTrack
import com.onefilm.android.tv.compose.bridge.PlayOption

/**
 * 播放器共享 UI（[PlayerControls]）面向的会话接口。
 *
 * <p>目前只有点播实现（[VodUiSession]，转发到既有的 [PlaybackSession]），
 * 直播实现（LiveUiSession）在 M2 引入。接口只描述「UI 需要读写的播放状态与动作」，
 * 不包含任何布局或焦点逻辑。
 *
 * <p>约定：
 * - 点播默认使用 [VodUiSession]，行为与直接调用 [PlaybackSession] 完全一致；
 * - 直播必须使用独立实例，禁止写进 [PlaybackSession] 单例。
 */
interface PlayerUiSession {
    /** 投屏携带的防盗链请求头（默认空 map，点播会话返回当前播放 headers）。 */
    val castHeaders: Map<String, String> get() = emptyMap()

    /** 直播会话：菜单裁剪与行为分支用。点播默认 false。 */
    val isLive: Boolean get() = false

    val player: Player?

    /** 可观察的播放器实例：直播的服务晚于页面创建，UI 必须能感知到变化。 */
    val playerState: State<Player?>

    val legacyPlayer: LegacyPlayer?

    val url: String?
    val siteKey: String
    val vodId: String
    val title: String
    val description: String

    val queue: List<PlaybackEpisode>
    val currentIndex: Int
    val currentEpisode: PlaybackEpisode?

    val qualityOptions: List<PlayOption>
    val qualityIndex: Int
    val hasAlternatives: Boolean

    val isPlaying: Boolean
    val isBuffering: Boolean
    val durationMs: Long
    val speed: Float
    val error: String?
    val parsing: Boolean

    val resizeMode: Int
    val engineMpv: Boolean
    val textureRender: Boolean

    val chapters: List<LegacyChapter>
    val editions: List<LegacyEdition>

    val speedPresets: List<Float>

    fun speedText(value: Float): String

    fun positionMs(): Long
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)
    fun toggle()
    fun retry()
    fun saveHistory()
    fun enforceMarkers()
    fun updateSpeed(value: Float)

    fun toggleFavorite()
    fun selectQuality(index: Int)
    fun switchLine()
    fun selectChapter(index: Int)
    fun selectEdition(index: Int)

    fun tracks(): List<LegacyTrack>
    fun selectTrack(track: LegacyTrack)
    fun addSubtitle(name: String, url: String, lang: String = "")

    // ---- 播放器控制（直播与点播共用菜单）----
    val decodeLabel: String

    /** 播放信息面板内容：基于当前实际会话（点播或直播各自实例）计算，不再共用点播单例数据。 */
    fun playbackInfoLines(): List<String> {
        val out = ArrayList<String>()
        val p = player
        val tracks = p?.currentTracks
        var videoFormat: androidx.media3.common.Format? = null
        var audioFormat: androidx.media3.common.Format? = null
        if (tracks != null) {
            for (g in tracks.groups) {
                for (i in 0 until g.length) {
                    if (g.isTrackSelected(i)) {
                        val f = g.getTrackFormat(i)
                        if (f.width > 0 && videoFormat == null) videoFormat = f
                        if (f.channelCount > 0 && audioFormat == null) audioFormat = f
                    }
                }
            }
        }
        val w = if (videoFormat != null && videoFormat!!.width > 0) videoFormat!!.width else (p?.videoSize?.width ?: 0)
        val h = if (videoFormat != null && videoFormat!!.height > 0) videoFormat!!.height else (p?.videoSize?.height ?: 0)
        if (w > 0 && h > 0) {
            val vf = videoFormat
            val fps = if (vf != null && vf.frameRate > 0f) String.format(java.util.Locale.US, " · %.1f fps", vf.frameRate) else ""
            val codec = vf?.codecs?.substringAfterLast('.')?.uppercase(java.util.Locale.US).orEmpty()
            out.add("视频  ${w}×${h}$fps${if (codec.isNotBlank()) " · $codec" else ""}")
        }
        if (audioFormat != null) {
            val af = audioFormat!!
            val ac = af.codecs?.substringAfterLast('.')?.uppercase(java.util.Locale.US).orEmpty()
            val ch = if (af.channelCount > 0) "${af.channelCount}ch" else ""
            val sr = if (af.sampleRate > 0) "${af.sampleRate / 1000}kHz" else ""
            out.add(listOf("音频", ac, ch, sr).filter { it.isNotBlank() }.joinToString(" · "))
        }
        out.add("内核  " + (if (engineMpv) "MPV (内置 libmpv)" else "ExoPlayer") + " · " + decodeLabel)
        return out
    }

    val renderLabel: String
    val resizeLabel: String
    val subtitleLabel: String
    val audioLabel: String
    val videoLabel: String
    val subtitleScale: Float
    val subtitlePosition: Float
    val subtitleColor: String
    val textOffsetMs: Long
    val audioOffsetMs: Long
    val repeatMode: Int
    val openingMs: Long
    val endingMs: Long
    val favorite: Boolean
    val qualityLabel: String
    val flagName: String

    fun setEngine(mpv: Boolean)
    fun toggleDecode()
    fun cycleResizeMode()
    fun cycleSubtitle()
    fun cycleSubtitleScale()
    fun cycleSubtitlePosition()
    fun cycleSubtitleColor()
    fun cycleAudio()
    fun cycleVideo()
    fun toggleRepeat()
    fun replay()
    fun toggleRenderMode()
    fun shiftTextOffset(deltaMs: Long)
    fun shiftAudioOffset(deltaMs: Long)

    suspend fun parseAndPlay(engine: String?): Boolean
}

/**
 * 点播会话：纯转发到既有的 [PlaybackSession]。
 *
 * <p>不复制、不缓存任何状态，因此点播行为与改造前完全一致。
 */
object VodUiSession : PlayerUiSession {

    override val player: Player? get() = PlaybackSession.player
    override val playerState: State<Player?> = derivedStateOf { PlaybackSession.player }
    override val legacyPlayer: LegacyPlayer? get() = PlaybackSession.legacyPlayer
    override val castHeaders: Map<String, String> get() = PlaybackSession.castHeaders

    override val url: String? get() = PlaybackSession.url
    override val siteKey: String get() = PlaybackSession.siteKey
    override val vodId: String get() = PlaybackSession.vodId
    override val title: String get() = PlaybackSession.title
    override val description: String get() = PlaybackSession.description

    override val queue: List<PlaybackEpisode> get() = PlaybackSession.queue
    override val currentIndex: Int get() = PlaybackSession.currentIndex
    override val currentEpisode: PlaybackEpisode? get() = PlaybackSession.currentEpisode

    override val qualityOptions: List<PlayOption> get() = PlaybackSession.qualityOptions
    override val qualityIndex: Int get() = PlaybackSession.qualityIndex
    override val hasAlternatives: Boolean get() = PlaybackSession.hasAlternatives

    override val isPlaying: Boolean get() = PlaybackSession.isPlaying
    override val isBuffering: Boolean get() = PlaybackSession.isBuffering
    override val durationMs: Long get() = PlaybackSession.durationMs
    override val speed: Float get() = PlaybackSession.speed
    override val error: String? get() = PlaybackSession.error
    override val parsing: Boolean get() = PlaybackSession.parsing

    override val resizeMode: Int get() = PlaybackSession.resizeMode
    override val engineMpv: Boolean get() = PlaybackSession.engineMpv
    override val textureRender: Boolean get() = PlaybackSession.textureRender

    override val chapters: List<LegacyChapter> get() = PlaybackSession.chapters
    override val editions: List<LegacyEdition> get() = PlaybackSession.editions

    override val speedPresets: List<Float> get() = PlaybackSession.speedPresets

    override fun speedText(value: Float): String = PlaybackSession.speedText(value)

    override fun positionMs(): Long = PlaybackSession.positionMs()
    override fun seekTo(positionMs: Long) = PlaybackSession.seekTo(positionMs)
    override fun seekBy(deltaMs: Long) = PlaybackSession.seekBy(deltaMs)
    override fun toggle() = PlaybackSession.toggle()
    override fun retry() = PlaybackSession.retry()
    override fun saveHistory() = PlaybackSession.saveHistory()
    override fun enforceMarkers() = PlaybackSession.enforceMarkers()
    override fun updateSpeed(value: Float) = PlaybackSession.updateSpeed(value)

    override fun toggleFavorite() = PlaybackSession.toggleFavorite()
    override fun selectQuality(index: Int) = PlaybackSession.selectQuality(index)
    override fun switchLine() = PlaybackSession.switchLine()
    override fun selectChapter(index: Int) = PlaybackSession.selectChapter(index)
    override fun selectEdition(index: Int) = PlaybackSession.selectEdition(index)

    override fun tracks(): List<LegacyTrack> = PlaybackSession.tracks()
    override fun selectTrack(track: LegacyTrack) = PlaybackSession.selectTrack(track)
    override fun addSubtitle(name: String, url: String, lang: String) =
        PlaybackSession.addSubtitle(name, url, lang)

    override val decodeLabel: String get() = PlaybackSession.decodeLabel
    override fun playbackInfoLines(): List<String> = PlaybackSession.playbackInfoLines()
    override val renderLabel: String get() = PlaybackSession.renderLabel
    override val resizeLabel: String get() = PlaybackSession.resizeLabel
    override val subtitleLabel: String get() = PlaybackSession.subtitleLabel
    override val audioLabel: String get() = PlaybackSession.audioLabel
    override val videoLabel: String get() = PlaybackSession.videoLabel
    override val subtitleScale: Float get() = PlaybackSession.subtitleScale
    override val subtitlePosition: Float get() = PlaybackSession.subtitlePosition
    override val subtitleColor: String get() = PlaybackSession.subtitleColor
    override val textOffsetMs: Long get() = PlaybackSession.textOffsetMs
    override val audioOffsetMs: Long get() = PlaybackSession.audioOffsetMs
    override val repeatMode: Int get() = PlaybackSession.repeatMode
    override val openingMs: Long get() = PlaybackSession.openingMs
    override val endingMs: Long get() = PlaybackSession.endingMs
    override val favorite: Boolean get() = PlaybackSession.favorite
    override val qualityLabel: String get() = PlaybackSession.qualityLabel
    override val flagName: String get() = PlaybackSession.flagName

    override fun setEngine(mpv: Boolean) = PlaybackSession.setEngine(mpv)
    override fun toggleDecode() = PlaybackSession.toggleDecode()
    override fun cycleResizeMode() = PlaybackSession.cycleResizeMode()
    override fun cycleSubtitle() = PlaybackSession.cycleSubtitle()
    override fun cycleSubtitleScale() = PlaybackSession.cycleSubtitleScale()
    override fun cycleSubtitlePosition() = PlaybackSession.cycleSubtitlePosition()
    override fun cycleSubtitleColor() = PlaybackSession.cycleSubtitleColor()
    override fun cycleAudio() = PlaybackSession.cycleAudio()
    override fun cycleVideo() = PlaybackSession.cycleVideo()
    override fun toggleRepeat() = PlaybackSession.toggleRepeat()
    override fun replay() = PlaybackSession.replay()
    override fun toggleRenderMode() = PlaybackSession.toggleRenderMode()
    override fun shiftTextOffset(deltaMs: Long) = PlaybackSession.shiftTextOffset(deltaMs)
    override fun shiftAudioOffset(deltaMs: Long) = PlaybackSession.shiftAudioOffset(deltaMs)

    override suspend fun parseAndPlay(engine: String?): Boolean = PlaybackSession.parseAndPlay(engine)
}
