package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * tvOS 风格目录选择器（TVOS 共享组件）。
 *
 * 依据 apple-design：模态只做一件短任务；标题说明任务；焦点行整行高亮；文字用系统语义灰阶；
 * 路径用中间省略；空目录给出空状态；底部按钮提供唯一出口（取消）与主操作（选择此目录）。
 *
 * 任何 TV/LITE 页面需要选本地目录，都必须复用它，不得再写第二套目录弹窗。
 * 调用方负责在 [onPick] 里处理是否需要 `file://` 前缀。
 */
@Composable
fun TvosFolderPicker(
    initial: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    // TV 上除了内部存储，还可能有 /storage/<卷>（U 盘/移动硬盘）、/mnt/media_rw/<卷>（部分盒子）。
    // 按优先级收集可读根目录，同名卷只保留先出现的路径，避免“内部存储 / 0 / U 盘”重复。
    val roots = remember {
        val out = LinkedHashMap<String, java.io.File>()
        val names = HashSet<String>()
        fun addRoot(file: java.io.File?) {
            if (file == null || !file.isDirectory || !file.canRead()) return
            if (!names.add(file.name)) return
            out[file.absolutePath] = file
        }
        runCatching { android.os.Environment.getExternalStorageDirectory() }.getOrNull()?.let { addRoot(it) }
        listOf(
            "/storage",
            "/mnt/media_rw",
            "/mnt/usb",
            "/mnt/udisk",
            "/mnt/usb_storage",
            "/usbhost",
            "/mnt/sdcard",
        ).forEach { base ->
            runCatching { java.io.File(base).listFiles() }
                .getOrNull()
                ?.filter {
                    it.isDirectory && it.canRead() &&
                        !it.name.equals("emulated", true) &&
                        !it.name.equals("self", true)
                }
                ?.sortedBy { it.name.lowercase() }
                ?.forEach { addRoot(it) }
        }
        out.values.toList()
    }
    fun rootLabel(root: java.io.File): String {
        val internal = android.os.Environment.getExternalStorageDirectory()?.absolutePath
        return when {
            root.absolutePath == internal -> "内部存储"
            root.name == "0" && root.parentFile?.name.equals("emulated", true) -> "内部存储"
            else -> root.name
        }
    }
    val startDir = remember(initial) {
        val raw = initial.removePrefix("file://")
        val candidate = if (raw.startsWith("/")) java.io.File(raw) else null
        when {
            candidate != null && candidate.isDirectory -> candidate
            roots.isNotEmpty() -> roots.first()
            else -> java.io.File("/storage")
        }
    }
    var dir by remember { mutableStateOf(startDir) }
    // listFiles() 在无存储权限时返回 null；不能当成“空文件夹”处理。
    val listing = remember(dir) { runCatching { dir.listFiles() } }
    val rawChildren = listing.getOrNull()
    val children = rawChildren
        ?.filter { it.isDirectory && !it.name.startsWith(".") }
        ?.sortedBy { it.name.lowercase() }
        .orEmpty()
    val unreadable = rawChildren == null
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(dir) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }

    // 弹层是独立窗口：用当前主题重新提供 palette，简约/暗黑都能正确显示。
    val isDark = LocalTvosIsDark.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = isDark) {
            val p = LocalTvosPalette.current
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp).fillMaxWidth(0.86f)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "选择目录",
                    style = TvosType.value.copy(fontSize = 30.sp),
                    color = p.label,
                )
                Text(
                    text = middleEllipsis(dir.path, 64),
                    style = TvosType.hint.copy(fontSize = 25.sp),
                    color = p.label2,
                    maxLines = 1,
                )
                if (roots.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        roots.forEach { root ->
                            val selected = dir.absolutePath.startsWith(root.absolutePath)
                            TvosFocusable(
                                selected = selected,
                                shape = RoundedCornerShape(9.dp),
                                selectedColor = p.sel,
                                onClick = { dir = root },
                            ) {
                                Text(
                                    text = rootLabel(root),
                                    style = TvosType.hint.copy(fontSize = 25.sp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    when {
                        unreadable -> {
                            Text(
                                text = "无法读取此文件夹，请在系统设置授予文件访问权限",
                                style = TvosType.hint.copy(fontSize = 28.sp),
                                color = Color(0xFFFF453A),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
                            )
                        }
                        children.isEmpty() -> {
                            Text(
                                text = "此文件夹为空",
                                style = TvosType.hint.copy(fontSize = 28.sp),
                                color = p.label3,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
                            )
                        }
                        else -> children.forEachIndexed { index, child ->
                            TvosFocusable(
                                modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    dir = child
                                },
                            ) { focused ->
                                val rowColor = androidx.compose.material3.LocalContentColor.current
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    androidx.compose.material3.Icon(
                                        androidx.compose.material.icons.Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = rowColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = child.name,
                                        style = TvosType.value.copy(fontSize = 28.sp),
                                        color = rowColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvosActionButton(
                        text = "上一層",
                        onClick = {
                            dir.parentFile?.let { parent -> dir = parent }
                        },
                        minWidth = 150.dp,
                    )
                    Spacer(Modifier.weight(1f))
                    TvosActionButton(
                        text = "取消",
                        onClick = onDismiss,
                        minWidth = 130.dp,
                    )
                    TvosActionButton(
                        text = "选择此目录",
                        onClick = { onPick(dir.path) },
                        style = TvosButtonStyle.Primary,
                        minWidth = 180.dp,
                    )
                }
            }
        }
    }
}

/** 路径中间省略：保留开头与结尾，便于识别当前位置。 */
private fun middleEllipsis(text: String, max: Int): String {
    if (text.length <= max) return text
    val head = max / 2 - 2
    val tail = max - head - 3
    return text.take(head) + "…" + text.takeLast(tail)
}
