package com.onefilm.android.tv.compose.feature.player

import android.content.Context
import androidx.media3.common.Player
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import androidx.compose.runtime.mutableIntStateOf

private object LiveMenuTick {
    val revision = mutableIntStateOf(0)
}

/**
 * 播放器菜单项：纯数据 + 动作，不依赖 Compose，便于单独维护和后续补测试。
 */
enum class MenuGlyph {
    Opening, Ending, Danmaku, Ai, Speed, Resize, Favorite, Engine, Line, Refresh,
    Episodes, Replay, Description, Parse, Loop, Edition, Chapter, Tracks, Pip, Cast,
    Quality, Subtitle, Decode, Render, Audio, Video, Av, More, Fullscreen,
}

data class PlayerMenuEntry(
    val label: String,
    val enabled: Boolean = true,
    /** 底栏图标（nil 时只显示文字）。 */
    val glyph: MenuGlyph? = null,
    /** 遥控器长按（用于片头/片尾重置）。必须放在 onClick 前面，否则尾随 lambda 会绑到长按上。 */
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit = {},
)

/**
 * 菜单构建所需的外部动作。PlayerControls 负责注入 UI 状态相关回调，
 * 其余状态（倍速、循环、字幕、音轨等）直接从 PlaybackSession 读取。
 */
class PlayerMenuActions(
    val onPrevious: (() -> Unit)?,
    val onNext: (() -> Unit)?,
    val onOpenEpisodes: () -> Unit,
    /** 打开章节面板；媒体没有内嵌章节时为 null。 */
    val onOpenChapters: (() -> Unit)?,
    /** 打开版次面板；媒体没有内嵌版次时为 null。 */
    val onOpenEditions: (() -> Unit)?,
    /** 打开简介面板；详情页没提供简介时为 null。 */
    val onOpenDescription: (() -> Unit)?,
    /** 收藏 / 取消收藏当前影片。 */
    val onToggleFavorite: () -> Unit,
    /** 打开「解析」引擎选择面板；没有可用解析引擎时为 null。 */
    val onParse: (() -> Unit)?,
    /** 打开「清晰度」选择面板；只有一个地址时为 null。 */
    val onOpenQuality: (() -> Unit)?,
    /** 手动换线路；详情页没提供多线路时为 null。 */
    val onSwitchLine: (() -> Unit)?,
    /** 直播页：打开线路面板（优先于 onSwitchLine）。 */
    val onOpenLinePanel: (() -> Unit)? = null,
    /** 打开轨道面板（音轨/字幕/视频轨）；没有轨道时为 null。 */
    val onOpenTracks: (() -> Unit)?,
    /** 打开弹幕设置面板。 */
    val onOpenDanmaku: (() -> Unit)?,
    /** 打开倍速面板。 */
    val onOpenSpeed: () -> Unit,
    /** 在线搜索字幕（未配置字幕接口 token 时为 null）。 */
    val onSearchSubtitle: (() -> Unit)?,
    /** 导入本地字幕文件。 */
    val onImportSubtitle: (() -> Unit)?,
    val onPip: () -> Unit,
    val onDlna: () -> Unit,
    /** 打开播放器内的「AI字幕」面板（开关/语种/翻译/显示样式）；AI 字幕不可用时为 null。 */
    val onOpenAiPanel: (() -> Unit)? = null,
    /** 打开「播放引擎」面板（MPV / Exo 二选一）。 */
    val onOpenEngine: (() -> Unit)? = null,
    /** 打开「字幕」设置面板（开关/大小/位置/颜色/偏移/搜索/导入）。 */
    val onOpenSubtitlePanel: (() -> Unit)? = null,
    /** 打开「音轨」面板（多音轨影片选国语/粤语/英语）；没有音轨时为 null。 */
    val onOpenAudio: (() -> Unit)? = null,
    /** 打开「定时关闭」面板（默认 null 兼容不实现端）。 */
    val onOpenSleepTimer: (() -> Unit)? = null,
    /** 打开屏幕居中的「播放信息」面板（样式与底栏其它弹出面板一致；默认 null 兼容不实现端）。 */
    val onOpenPlaybackInfo: (() -> Unit)? = null,
)

/** 构建全屏播放器的菜单行；点播使用新的图标底栏顺序。 */
fun buildPlayerMenu(
    actions: PlayerMenuActions,
    context: Context,
    session: PlayerUiSession = VodUiSession,
    isLive: Boolean = false,
): List<PlayerMenuEntry> = buildList {
    fun s(id: Int, vararg args: Any): String = context.getString(id, *args)
    val defaultLabel = s(R.string.common_default)
    // 内置 MPV 原生库可用时才露出引擎切换入口；Exo 引擎软解能力仍按 Exo 扩展库检测
    val mpvEngineAvailable = runCatching { session.legacyPlayer?.isMpvEngineAvailable() == true }.getOrDefault(false)
    val softDecodeAvailable = (session.engineMpv && mpvEngineAvailable) ||
        runCatching { ComposeDependencies.settingsDataSource.isSoftDecodeAvailable() }.getOrDefault(false)

    if (isLive) {
        LiveMenuTick.revision.intValue // 建立快照依赖：下面开关/循环项点击后底栏文字立即刷新
        // 直播与点播共用方案 A 底栏：上/下一频道由左侧 transport 承载，这里只放菜单项。
        // 顺序按用户指定：AI字幕 → 线路 → 画面 → 引擎 → 收藏 → 其它。
        // 直播不支持的项（音画偏移 / 音轨 / 视频轨 / 视频输出 / 重播）不放入菜单。
        val aiBridge = ComposeDependencies.aiSubtitle
        // 内置 MPV 已通过原生 PCM 旁路支持 AI 字幕音频源，直播与点播一致开放入口（LITE 无 aiBridge 自动隐藏）
        if (aiBridge != null) {
            add(PlayerMenuEntry(s(R.string.player_ai_subtitle), actions.onOpenAiPanel != null, MenuGlyph.Ai) { actions.onOpenAiPanel?.invoke() })
        }
        add(
            PlayerMenuEntry(
                s(R.string.player_line_short),
                actions.onOpenLinePanel != null || actions.onSwitchLine != null,
                MenuGlyph.Line,
            ) { actions.onOpenLinePanel?.invoke() ?: actions.onSwitchLine?.invoke() },
        )
        add(PlayerMenuEntry(s(R.string.player_resize, session.resizeLabel), glyph = MenuGlyph.Resize) { session.cycleResizeMode() })
        if (mpvEngineAvailable) {
            add(PlayerMenuEntry(s(R.string.player_engine, if (session.engineMpv) "MPV" else "Exo"), actions.onOpenEngine != null, MenuGlyph.Engine) {
                actions.onOpenEngine?.invoke()
            })
        }
        // 音频直通：开关即时生效于 MPV（Exo 在下次解码链建立时生效），标签即时反映状态
        val passthroughOn = com.github.catvod.utils.Prefers.getBoolean(
            "decode_audio_pass_through",
            com.github.catvod.utils.Prefers.getBoolean("audio_pass_through", true),
        )
        add(PlayerMenuEntry("直通 " + if (passthroughOn) "开" else "关", glyph = MenuGlyph.Audio) {
            val next = !passthroughOn
            runCatching { ComposeDependencies.settingsDataSource.setAudioPassThrough(next) }
            (session.player as? androidx.media3.mpvplayer.MpvPlayer)?.setAudioPassthrough(next)
            LiveMenuTick.revision.intValue++
        })
        // 杜比视界输出策略三档循环（自动 → 强制支持 → 强制不支持）
        val dvRaw = com.github.catvod.utils.Prefers.getInt("decode_dolby_vision_output_policy", 0)
        val dvUiIndex = when (dvRaw) {
            3 -> 1
            4 -> 2
            else -> 0
        }
        val dvShort = when (dvUiIndex) {
            1 -> "强开"
            2 -> "关"
            else -> "自动"
        }
        add(PlayerMenuEntry("杜比 $dvShort", glyph = MenuGlyph.Video) {
            val nextUi = (dvUiIndex + 1) % 3
            runCatching { ComposeDependencies.settingsDataSource.setDolbyVisionPolicy(nextUi) }
            (session.player as? androidx.media3.mpvplayer.MpvPlayer)?.refreshPlaybackOptions()
            LiveMenuTick.revision.intValue++
        })
        // MPV 渲染模式循环（OpenGL 默认 → gpu-next OpenGL → Vulkan gpu-next）：只在 MPV 引擎下显示
        if (session.engineMpv) {
            val gpuNextOn = com.github.catvod.utils.Prefers.getBoolean("mpv_gpu_next", false)
            val vulkanOn = com.github.catvod.utils.Prefers.getBoolean("mpv_vulkan", false)
            val renderModeIdx = when {
                vulkanOn -> 2
                gpuNextOn -> 1
                else -> 0
            }
            val renderShort = when (renderModeIdx) {
                1 -> "gpu-next"
                2 -> "Vulkan"
                else -> "OpenGL"
            }
            add(PlayerMenuEntry("MPV $renderShort", glyph = MenuGlyph.Render) {
                val nextMode = (renderModeIdx + 1) % 3
                com.github.catvod.utils.Prefers.put("mpv_gpu_next", nextMode >= 1)
                com.github.catvod.utils.Prefers.put("mpv_vulkan", nextMode == 2)
                androidx.media3.mpvplayer.MpvCore.applyRendererPreferences(nextMode >= 1, nextMode == 2)
                LiveMenuTick.revision.intValue++
            })
        }
        if (ComposeDependencies.settingsDataSource.liveFavoriteEnabled()) {
            add(
                PlayerMenuEntry(
                    if (session.favorite) s(R.string.player_favorited) else s(R.string.player_favorite),
                    session.vodId.isNotBlank(),
                    MenuGlyph.Favorite,
                ) { actions.onToggleFavorite() },
            )
        }
        add(PlayerMenuEntry(s(R.string.player_refresh), glyph = MenuGlyph.Refresh) { session.retry() })
        if (actions.onOpenSleepTimer != null) {
            add(
                PlayerMenuEntry(
                    if (PlaybackSession.sleepTimerLabel.isNotBlank()) "${s(R.string.player_sleep_timer)} ${PlaybackSession.sleepTimerLabel}" else s(R.string.player_sleep_timer),
                    glyph = MenuGlyph.Pip,
                ) { actions.onOpenSleepTimer?.invoke() },
            )
        }
        if (actions.onOpenPlaybackInfo != null) {
            add(PlayerMenuEntry(s(R.string.player_playback_info), glyph = MenuGlyph.Description) { actions.onOpenPlaybackInfo?.invoke() })
        }
        if (ComposeDependencies.dlnaDataSource != null) {
            add(PlayerMenuEntry(s(R.string.player_cast), glyph = MenuGlyph.Cast) { actions.onDlna() })
        }
        if (softDecodeAvailable) {
            add(PlayerMenuEntry(s(R.string.player_decode, session.decodeLabel), glyph = MenuGlyph.Decode) { session.toggleDecode() })
        }
        return@buildList
    }

    // 点播底栏主菜单：前 6 项固定（片头/片尾/弹幕/AI字幕/倍速/画面），其余按宽度进入右侧或「更多」。
    add(
        PlayerMenuEntry(
            s(R.string.player_opening, formatTime(session.openingMs)),
            glyph = MenuGlyph.Opening,
            onClick = { PlaybackSession.markOpening() },
            onLongClick = { PlaybackSession.clearOpening() },
        ),
    )
    add(
        PlayerMenuEntry(
            s(R.string.player_ending, formatTime(session.endingMs)),
            glyph = MenuGlyph.Ending,
            onClick = { PlaybackSession.markEnding() },
            onLongClick = { PlaybackSession.clearEnding() },
        ),
    )
    add(PlayerMenuEntry(s(R.string.player_danmaku_settings), actions.onOpenDanmaku != null, MenuGlyph.Danmaku) { actions.onOpenDanmaku?.invoke() })
    val aiBridge = ComposeDependencies.aiSubtitle
    if (aiBridge != null) {
        add(
            PlayerMenuEntry(
                s(R.string.player_ai_subtitle),
                actions.onOpenAiPanel != null,
                MenuGlyph.Ai,
            ) { actions.onOpenAiPanel?.invoke() },
        )
    }
    add(
        PlayerMenuEntry(
            session.speedText(session.speed),
            glyph = MenuGlyph.Speed,
            onClick = { actions.onOpenSpeed() },
            onLongClick = { PlaybackSession.toggleBoost() },
        ),
    )
    add(PlayerMenuEntry(s(R.string.player_resize, session.resizeLabel), glyph = MenuGlyph.Resize) { session.cycleResizeMode() })

    // 右侧工具 / 「更多」：按宽度动态排，排不下的进入更多面板。
    add(
        PlayerMenuEntry(
            if (session.favorite) s(R.string.player_favorited) else s(R.string.player_favorite),
            session.vodId.isNotBlank(),
            MenuGlyph.Favorite,
        ) { actions.onToggleFavorite() },
    )
    if (mpvEngineAvailable) {
        add(PlayerMenuEntry(s(R.string.player_engine, if (session.engineMpv) "MPV" else "Exo"), actions.onOpenEngine != null, MenuGlyph.Engine) {
            actions.onOpenEngine?.invoke()
        })
    }
    add(
        PlayerMenuEntry(
            s(R.string.player_line_short),
            actions.onOpenLinePanel != null || actions.onSwitchLine != null,
            MenuGlyph.Line,
        ) { actions.onOpenLinePanel?.invoke() ?: actions.onSwitchLine?.invoke() },
    )
    add(PlayerMenuEntry(s(R.string.player_refresh), glyph = MenuGlyph.Refresh) { session.retry() })
    if (actions.onOpenSleepTimer != null) {
        add(
            PlayerMenuEntry(
                if (PlaybackSession.sleepTimerLabel.isNotBlank()) "${s(R.string.player_sleep_timer)} ${PlaybackSession.sleepTimerLabel}" else s(R.string.player_sleep_timer),
                glyph = MenuGlyph.Pip,
            ) { actions.onOpenSleepTimer?.invoke() },
        )
    }
    if (actions.onOpenPlaybackInfo != null) {
        add(PlayerMenuEntry(s(R.string.player_playback_info), glyph = MenuGlyph.Description) { actions.onOpenPlaybackInfo?.invoke() })
    }
    add(PlayerMenuEntry(s(R.string.player_select_episode), session.queue.size > 1, MenuGlyph.Episodes) { actions.onOpenEpisodes() })
    add(PlayerMenuEntry(s(R.string.player_replay), glyph = MenuGlyph.Replay) { session.replay() })
    add(PlayerMenuEntry(s(R.string.player_description), actions.onOpenDescription != null, MenuGlyph.Description) { actions.onOpenDescription?.invoke() })
    add(PlayerMenuEntry(s(R.string.player_parse), actions.onParse != null, MenuGlyph.Parse) { actions.onParse?.invoke() })
    add(
        PlayerMenuEntry(
            if (session.repeatMode == Player.REPEAT_MODE_ONE) s(R.string.player_loop_on) else s(R.string.player_loop_off),
            glyph = MenuGlyph.Loop,
        ) { session.toggleRepeat() },
    )
    add(PlayerMenuEntry(s(R.string.player_edition), actions.onOpenEditions != null, MenuGlyph.Edition) { actions.onOpenEditions?.invoke() })
    add(PlayerMenuEntry(s(R.string.player_chapter), actions.onOpenChapters != null, MenuGlyph.Chapter) { actions.onOpenChapters?.invoke() })
    add(PlayerMenuEntry(s(R.string.player_track_panel), actions.onOpenTracks != null, MenuGlyph.Tracks) { actions.onOpenTracks?.invoke() })
    if (android.os.Build.VERSION.SDK_INT >= 26 &&
        runCatching { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) }.getOrDefault(false)
    ) {
        add(PlayerMenuEntry(s(R.string.player_pip), glyph = MenuGlyph.Pip) { actions.onPip() })
    }
    if (ComposeDependencies.dlnaDataSource != null) {
        add(PlayerMenuEntry(s(R.string.player_cast), glyph = MenuGlyph.Cast) { actions.onDlna() })
    }
    add(PlayerMenuEntry(s(R.string.player_quality, session.qualityLabel), actions.onOpenQuality != null, MenuGlyph.Quality) { actions.onOpenQuality?.invoke() })
    add(
        PlayerMenuEntry(
            s(R.string.player_subtitle, session.subtitleLabel.ifBlank { defaultLabel }),
            actions.onOpenSubtitlePanel != null,
            MenuGlyph.Subtitle,
        ) { actions.onOpenSubtitlePanel?.invoke() },
    )
    if (softDecodeAvailable) {
        add(PlayerMenuEntry(s(R.string.player_decode, session.decodeLabel), glyph = MenuGlyph.Decode) { session.toggleDecode() })
    }
    add(PlayerMenuEntry(s(R.string.player_render, session.renderLabel), glyph = MenuGlyph.Render) {
        if (session.engineMpv) {
            android.widget.Toast.makeText(context, "MPV 引擎固定使用 Surface 输出", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            session.toggleRenderMode()
        }
    })
    add(
        PlayerMenuEntry(
            s(R.string.player_audio_track, session.audioLabel.ifBlank { defaultLabel }),
            actions.onOpenAudio != null,
            MenuGlyph.Audio,
        ) { actions.onOpenAudio?.invoke() },
    )
    add(PlayerMenuEntry(s(R.string.player_video_track, session.videoLabel.ifBlank { defaultLabel }), glyph = MenuGlyph.Video) { session.cycleVideo() })
    add(
        PlayerMenuEntry(
            label = "− " + s(R.string.player_av_offset, session.audioOffsetMs),
        ) { session.shiftAudioOffset(-200L) },
    )
    add(
        PlayerMenuEntry(
            label = "+ " + s(R.string.player_av_offset, session.audioOffsetMs),
        ) { session.shiftAudioOffset(200L) },
    )
    add(
        PlayerMenuEntry(
            label = "0 " + s(R.string.player_av_offset, 0L),
        ) { session.shiftAudioOffset(-session.audioOffsetMs) },
    )
}

/** 时间格式化：菜单与进度标签共用。 */
internal fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
