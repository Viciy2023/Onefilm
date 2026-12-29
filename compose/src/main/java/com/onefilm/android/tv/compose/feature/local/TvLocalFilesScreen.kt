package com.onefilm.android.tv.compose.feature.local

import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosFolderPicker
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * TV / LITE 本地文件内嵌页（与历史/收藏/网盘一样作为 NavHost 路由页，由宿主顶栏显示导航名）。
 * - 不自动打开用户目录：起始页显示存储根位置供挑选，也可点「选择目录」弹出统一 TvosFolderPicker。
 * - 返回键由宿主统一处理一次回主页；本页不注册任何返回拦截，绝不反复弹路径选择框。
 */
@Composable
fun TvLocalFilesScreen(
    onOpenPlayer: () -> Unit = {},
) {
    val context = LocalContext.current
    val p = LocalTvosPalette.current
    var currentDir by remember { mutableStateOf<File?>(null) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var unreadable by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    val storageRoots = remember {
        val out = LinkedHashMap<String, File>()
        fun addRoot(f: File?) {
            if (f != null && f.isDirectory && f.canRead() && !out.containsKey(f.absolutePath)) {
                out[f.absolutePath] = f
            }
        }
        runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { addRoot(it) }
        for (base in listOf("/storage", "/mnt/media_rw")) {
            runCatching { File(base).listFiles() }.getOrNull()?.forEach { f ->
                if (f.isDirectory && f.canRead() && !f.name.startsWith(".") &&
                    !f.name.equals("emulated", true) && !f.name.equals("self", true)
                ) addRoot(f)
            }
        }
        out.values.toList()
    }

    LaunchedEffect(currentDir) {
        val target = currentDir ?: return@LaunchedEffect
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val files = target.listFiles()
                if (files == null) null
                else files.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            }.getOrNull()
        }
        loading = false
        unreadable = result == null
        entries = result.orEmpty()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = currentDir?.absolutePath ?: "选择存储位置（点击右侧「选择目录」可自定义任意目录路径）",
                style = TvosType.body,
                color = p.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TvosActionButton(
                text = "选择目录",
                onClick = { showPicker = true },
                minWidth = 170.dp,
            )
        }

        when {
            currentDir == null -> {
                if (storageRoots.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("未发现可读取的存储位置，请点「选择目录」手动选择", style = TvosType.body, color = p.label2)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(storageRoots, key = { _, f -> f.absolutePath }) { _, root ->
                            RootRow(
                                title = rootLabel(root),
                                subtitle = root.absolutePath,
                                onClick = { currentDir = root },
                            )
                        }
                    }
                }
            }
            loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在读取目录…", style = TvosType.body, color = p.label2)
                }
            }
            unreadable -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("该目录无读取权限或无法访问，可点击「选择目录」换一个目录", style = TvosType.body, color = p.label2)
                }
            }
            entries.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("该目录下暂无文件", style = TvosType.body, color = p.label2)
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(entries, key = { _, f -> f.absolutePath }) { _, file ->
                        LocalFileRow(file = file) {
                            if (file.isDirectory) {
                                currentDir = file
                            } else if (isMediaFile(file)) {
                                playLocalFolder(file, entries.filter { it.isFile && isMediaFile(it) }, context, onOpenPlayer)
                            } else {
                                android.widget.Toast.makeText(context, "不是可播放的音视频文件", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        TvosFolderPicker(
            initial = currentDir?.absolutePath ?: storageRoots.firstOrNull()?.absolutePath.orEmpty(),
            onDismiss = { showPicker = false },
            onPick = { path ->
                showPicker = false
                if (!path.isNullOrBlank()) {
                    val picked = File(path)
                    if (picked.isDirectory) currentDir = picked
                }
            },
        )
    }
}

@Composable
private fun RootRow(title: String, subtitle: String, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        baseColor = p.card,
        baseForeground = p.label,
        showOutline = true,
        focusScale = 1.01f,
        onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = p.label2, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = TvosType.row, color = p.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = TvosType.hint, color = p.label2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LocalFileRow(file: File, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        baseColor = p.card,
        baseForeground = p.label,
        showOutline = true,
        focusScale = 1.01f,
        onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Movie,
                contentDescription = null,
                tint = p.label2,
                modifier = Modifier.size(30.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(file.name, style = TvosType.row, color = p.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (file.isDirectory) "文件夹" else formatSize(file.length()),
                    style = TvosType.hint,
                    color = p.label2,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun rootLabel(root: File): String {
    val internal = runCatching { Environment.getExternalStorageDirectory()?.absolutePath }.getOrNull()
    return if (root.absolutePath == internal) "内部存储" else "外置存储 / U盘（${root.name}）"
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

private fun playLocalFolder(clicked: File, mediaFiles: List<File>, context: android.content.Context, onOpenPlayer: () -> Unit) {
    val list = mediaFiles.ifEmpty { listOf(clicked) }
    val idx = list.indexOfFirst { it.absolutePath == clicked.absolutePath }.coerceAtLeast(0)
    val episodes = list.map { PlaybackEpisode(it.nameWithoutExtension, Uri.fromFile(it).toString()) }
    PlaybackSession.setQueue(
        key = "local_media",
        id = clicked.nameWithoutExtension,
        vodTitle = clicked.nameWithoutExtension,
        vodPoster = "",
        flag = "本地文件",
        episodes = episodes,
        index = idx,
    )
    PlaybackSession.playEpisode(context, idx, ComposeDependencies.playbackResolver)
    onOpenPlayer()
}
