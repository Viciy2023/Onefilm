package com.onefilm.android.tv.compose.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.onefilm.android.tv.compose.R

/**
 * 播放器内「字幕」设置面板的条目。
 *
 * <p>与 AI 字幕面板共用 [DanmakuItem] + [DanmakuItemGrid] 样式：点击即在当前面板内
 * 切换 / 循环，搜索与导入作为面板内的动作项。字幕接口或文件选择器不可用时，
 * 对应条目不出现在面板里。
 */
@Composable
internal fun buildSubtitleItems(
    session: PlayerUiSession,
    onSearch: (() -> Unit)?,
    onImport: (() -> Unit)?,
    onChanged: () -> Unit,
): List<DanmakuItem> {
    val context = LocalContext.current
    fun s(id: Int, vararg args: Any): String = context.getString(id, *args)

    val items = mutableListOf(
        DanmakuItem(
            label = s(R.string.player_subtitle, session.subtitleLabel),
            onClick = {
                session.cycleSubtitle()
                onChanged()
            },
        ),
        DanmakuItem(
            label = s(R.string.player_subtitle_size, session.subtitleScale),
            onClick = {
                session.cycleSubtitleScale()
                onChanged()
            },
        ),
        DanmakuItem(
            label = s(R.string.player_subtitle_pos, session.subtitlePosition.toInt()),
            onClick = {
                session.cycleSubtitlePosition()
                onChanged()
            },
        ),
        DanmakuItem(
            label = s(R.string.player_subtitle_color, session.subtitleColor),
            onClick = {
                session.cycleSubtitleColor()
                onChanged()
            },
        ),
        DanmakuItem(
            label = "− " + s(R.string.player_subtitle_offset, session.textOffsetMs),
            onClick = {
                session.shiftTextOffset(-500L)
                onChanged()
            },
        ),
        DanmakuItem(
            label = "+ " + s(R.string.player_subtitle_offset, session.textOffsetMs),
            onClick = {
                session.shiftTextOffset(500L)
                onChanged()
            },
        ),
        DanmakuItem(
            label = "0 " + s(R.string.player_subtitle_offset, 0L),
            onClick = {
                session.shiftTextOffset(-session.textOffsetMs)
                onChanged()
            },
        ),
    )
    if (onSearch != null) {
        items += DanmakuItem(
            label = s(R.string.player_subtitle_search),
            onClick = onSearch,
        )
    }
    if (onImport != null) {
        items += DanmakuItem(
            label = s(R.string.player_subtitle_import),
            onClick = onImport,
        )
    }
    return items
}
