package com.onefilm.android.tv.compose.feature.local

import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import java.io.File
import kotlinx.coroutines.delay

/**
 * TV / LITE「本地/U盘」内嵌页：外观 1:1 复用 TvosFolderPicker 的「选择目录」面板
 * （860×560 白底圆角面板、标题 + 当前路径 + 根目录胶囊 chips、58dp 行 / 22dp 图标 / 2dp 行距、底部三按钮），
 * 同时放在宿主顶栏下方作为普通路由页：
 * - 系统返回键与「取消」均一次回主页，绝不弹任何选择框循环；
 * - 点文件夹进入下一层，点视频/音频直接全屏连播；「选择此目录」播放当前目录全部音视频。
 */
@Composable
fun TvLocalFilesScreen(
    onOpenPlayer: () -> Unit = {},
    onExit: () -> Unit = {},
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val context = LocalContext.current
        val p = LocalTvosPalette.current
        val shape = RoundedCornerShape(18.dp)

        val roots = remember {
            val out = LinkedHashMap<String, File>()
            val names = HashSet<String>()
            fun addRoot(file: File?) {
                if (file == null || !file.isDirectory || !file.canRead()) return
                if (!names.add(file.name)) return
                out[file.absolutePath] = file
            }
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { addRoot(it) }
            listOf("/storage", "/mnt/media_rw", "/mnt/usb", "/mnt/udisk", "/mnt/usb_storage", "/usbhost", "/mnt/sdcard")
                .forEach { base ->
                    runCatching { File(base).listFiles() }
                        .getOrNull()
                        ?.filter {
                            it.isDirectory && it.canRead() &&
                                !it.name.startsWith(".") &&
                                !it.name.equals("emulated", true) &&
                                !it.name.equals("self", true)
                        }
                        ?.sortedBy { it.name.lowercase() }
                        ?.forEach { addRoot(it) }
                }
            out.values.toList()
        }
        fun rootLabel(root: File): String {
            val internal = Environment.getExternalStorageDirectory()?.absolutePath
            return when {
                root.absolutePath == internal -> "内部存储"
                root.name == "0" && root.parentFile?.name.equals("emulated", true) -> "内部存储"
                else -> root.name
            }
        }

        val startDir = roots.firstOrNull() ?: File("/storage")
        var dir by remember { mutableStateOf(startDir) }
        val listing = remember(dir) { runCatching { dir.listFiles() } }
        val rawChildren = listing.getOrNull()
        // 只显示非隐藏的文件夹与可播放音视频，过滤系统 . 目录和安装包/图片等杂项
        val children = rawChildren
            ?.filter { (it.isDirectory || isMediaFile(it)) && !it.name.startsWith(".") }
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()
        val mediaFiles = children.filter { it.isFile && isMediaFile(it) }
        val unreadable = rawChildren == null
        val firstFocus = remember { FocusRequester() }

        LaunchedEffect(dir) {
            delay(80)
            runCatching { firstFocus.requestFocus() }
        }

        fun openFile(clicked: File) {
            val list = mediaFiles.ifEmpty { listOf(clicked) }
            val idx = list.indexOfFirst { it.absolutePath == clicked.absolutePath }.coerceAtLeast(0)
            playLocalFolder(clicked, list, idx, context, onOpenPlayer)
        }

        // 页面区域不铺额外大色块，保持与网盘/片源页一致的宿主画布底色，面板居中。
        Box(
            modifier = Modifier.fillMaxSize().padding(top = 12.dp, bottom = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(860.dp)
                    .height(560.dp)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 28.dp, vertical = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = p.label2,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = "本地/U盘",
                        style = TvosType.heading,
                        color = p.label,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = middleEllipsis(dir.path, 80),
                    style = TvosType.hint,
                    color = p.label2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (roots.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        roots.forEach { root ->
                            val selected = dir.absolutePath.startsWith(root.absolutePath)
                            TvosFocusable(
                                selected = selected,
                                shape = RoundedCornerShape(9.dp),
                                baseColor = if (selected) p.sel else Color.Transparent,
                                selectedColor = p.sel,
                                onClick = { dir = root },
                            ) {
                                Text(
                                    text = rootLabel(root).let {
                                        if (it.length > 18) it.take(17) + "…" else it
                                    },
                                    style = TvosType.hint,
                                    color = Color.Unspecified,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        unreadable -> {
                            Text(
                                text = "无法读取此文件夹，请在系统设置授予文件访问权限",
                                style = TvosType.body,
                                color = p.red,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                            )
                        }
                        children.isEmpty() -> {
                            Text(
                                text = "此文件夹暂无文件夹或可播放的音视频",
                                style = TvosType.body,
                                color = p.label3,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(children.size) { index ->
                                    val child = children[index]
                                    TvosFocusable(
                                        modifier = if (index == 0) {
                                            Modifier.focusRequester(firstFocus)
                                        } else {
                                            Modifier
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = {
                                            if (child.isDirectory) {
                                                dir = child
                                            } else {
                                                openFile(child)
                                            }
                                        },
                                    ) { focused ->
                                        val rowColor = if (focused) p.focusFg else p.label
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(58.dp)
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                if (child.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Movie,
                                                contentDescription = null,
                                                tint = rowColor,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Text(
                                                text = child.name,
                                                style = TvosType.value,
                                                color = rowColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (!child.isDirectory) {
                                                Text(
                                                    text = formatSize(child.length()),
                                                    style = TvosType.hint,
                                                    color = if (focused) p.focusFg.copy(alpha = 0.7f) else p.label2,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvosActionButton(
                        text = "上一层",
                        onClick = {
                            val parent = dir.parentFile
                            if (parent != null && parent.absolutePath != "/" && dir.absolutePath != parent.absolutePath) {
                                dir = parent
                            }
                        },
                        minWidth = 150.dp,
                    )
                    Spacer(Modifier.weight(1f))
                    TvosActionButton(
                        text = "取消",
                        onClick = onExit,
                        minWidth = 130.dp,
                    )
                    TvosActionButton(
                        text = "选择此目录",
                        onClick = {
                            if (mediaFiles.isEmpty()) {
                                android.widget.Toast.makeText(context, "当前目录没有可播放的音视频文件", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                playLocalFolder(mediaFiles.first(), mediaFiles, 0, context, onOpenPlayer)
                            }
                        },
                        style = TvosButtonStyle.Primary,
                        minWidth = 190.dp,
                    )
                }
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var idx = 0
    while (v >= 1024 && idx < units.lastIndex) {
        v /= 1024
        idx++
    }
    return String.format(java.util.Locale.US, "%.1f %s", v, units[idx])
}

private val MEDIA_EXTS = setOf(
    "mp4", "mkv", "avi", "mov", "flv", "webm", "ts", "m2ts", "mts", "mpg", "mpeg", "m4v", "wmv", "vob",
    "mp3", "flac", "m4a", "aac", "wav", "ogg", "opus", "m3u8",
)

private fun isMediaFile(file: File): Boolean =
    file.isFile && (file.extension.lowercase() in MEDIA_EXTS)

private fun playLocalFolder(
    clicked: File,
    mediaFiles: List<File>,
    index: Int,
    context: android.content.Context,
    onOpenPlayer: () -> Unit,
) {
    val list = mediaFiles.ifEmpty { listOf(clicked) }
    val episodes = list.map { PlaybackEpisode(it.nameWithoutExtension, Uri.fromFile(it).toString()) }
    PlaybackSession.setQueue(
        key = "local_media",
        id = clicked.nameWithoutExtension,
        vodTitle = clicked.nameWithoutExtension,
        vodPoster = "",
        flag = "本地文件",
        episodes = episodes,
        index = index,
    )
    PlaybackSession.playEpisode(context, index, ComposeDependencies.playbackResolver)
    onOpenPlayer()
}

/** 路径中间省略：保留开头与结尾，便于识别当前位置。 */
private fun middleEllipsis(text: String, max: Int): String {
    if (text.length <= max) return text
    val head = max / 2 - 2
    val tail = max - head - 3
    return text.take(head) + "…" + text.takeLast(tail)
}
