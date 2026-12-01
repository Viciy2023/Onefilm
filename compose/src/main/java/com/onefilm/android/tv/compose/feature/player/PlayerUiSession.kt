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

    override suspend fun parseAndPlay(engine: String?): Boolean = PlaybackSession.parseAndPlay(engine)
}
