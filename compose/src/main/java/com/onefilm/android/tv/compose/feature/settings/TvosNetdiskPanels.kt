package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import kotlinx.coroutines.delay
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
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.design.tvos.LocalTvosIsDark
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFolderPicker
import com.onefilm.android.tv.compose.design.tvos.TvosField
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedControl
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.tvosText
import org.json.JSONObject

internal fun netdiskTypeLabel(type: Int): String = when (type) {
    0 -> "本地文件夹"
    1 -> "WebDAV"
    2 -> "Alist 网页"
    else -> "网盘"
}

internal fun netdiskAddressOf(drive: NetdiskDrive): String = runCatching {
    val json = JSONObject(drive.configJson)
    json.optString("url").ifBlank { json.optString("uri") }
}.getOrDefault("")

/** 空间详情：类型 · 地址 · 状态 + 打开 / 编辑 / 删除。 */
@Composable
fun TvosNetdiskDetail(
    drive: NetdiskDrive,
    address: String,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Column(
        modifier = modifier.fillMaxWidth().widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.sel)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.card),
                contentAlignment = Alignment.Center,
            ) {
                Text("☁", style = TvosType.value.copy(fontSize = 30.sp), color = p.label)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    drive.name.ifBlank { netdiskTypeLabel(drive.type) },
                    style = TvosType.value.copy(fontSize = 30.sp),
                    color = p.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${tvosText(netdiskTypeLabel(drive.type))} · ${address.ifBlank { "未填写地址" }}",
                    style = TvosType.hint.copy(fontSize = 25.sp),
                    color = p.label2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "已配置",
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = p.green,
                modifier = Modifier
                    .border(1.dp, p.green, RoundedCornerShape(9.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvosActionButton(
                text = "打开",
                onClick = onOpen,
                style = TvosButtonStyle.Primary,
                modifier = Modifier.focusRequester(firstFocus),
            )
            TvosActionButton(text = "编辑", onClick = onEdit)
            Spacer(Modifier.weight(1f))
            TvosActionButton(text = "删除", onClick = onDelete)
        }
        Text(
            "「打开」进入文件浏览；删除会移除这个空间（不影响网盘里的文件）。",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label3,
        )
    }
}

/**
 * 添加 / 编辑网盘空间。
 *
 * 本地文件夹本轮先手填路径（目录选择器在网盘页里，后续接过来）。
 */
@Composable
fun TvosNetdiskEditor(
    initial: NetdiskDrive?,
    onSave: (NetdiskDrive) -> Unit,
    onCancel: () -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    var type by remember(initial?.id) { mutableStateOf(initial?.type ?: 1) }
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial?.id) { mutableStateOf("") }
    var initPath by remember(initial?.id) { mutableStateOf("") }
    var username by remember(initial?.id) { mutableStateOf("") }
    var password by remember(initial?.id) { mutableStateOf("") }
    var token by remember(initial?.id) { mutableStateOf("") }
    var localPath by remember(initial?.id) { mutableStateOf("") }
    var error by remember(initial?.id) { mutableStateOf<String?>(null) }
    var showPicker by remember(initial?.id) { mutableStateOf(false) }

    LaunchedEffect(initial?.id) {
        if (initial != null) {
            runCatching {
                val json = JSONObject(initial.configJson)
                url = json.optString("url")
                initPath = json.optString("initPath")
                username = json.optString("username")
                password = json.optString("password")
                token = json.optString("token")
                localPath = json.optString("uri")
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TvosSegmentedControl(
            options = listOf("本地文件夹", "WebDAV", "Alist 网页"),
            selectedIndex = type,
            onSelect = { type = it; error = null },
        )
        TvosField(
            label = "名称",
            value = name,
            onValueChange = { name = it },
            placeholder = "例如 家庭 NAS",
            modifier = Modifier.focusRequester(firstFocus),
        )
        when (type) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = localPath.ifBlank { "尚未选择目录" },
                        style = TvosType.hint.copy(fontSize = 25.sp),
                        color = if (localPath.isBlank()) p.label3 else p.label,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TvosActionButton(text = "选择目录", onClick = { showPicker = true })
                }
            }
            1 -> {
                TvosField(
                    label = "地址",
                    value = url,
                    onValueChange = { url = it },
                    placeholder = "https://example.com/dav/",
                )
                TvosField(label = "初始路径", value = initPath, onValueChange = { initPath = it }, placeholder = "可留空")
                TvosField(label = "用户名", value = username, onValueChange = { username = it }, placeholder = "可留空")
                TvosField(label = "密码", value = password, onValueChange = { password = it }, placeholder = "可留空", password = true)
            }
            else -> {
                TvosField(
                    label = "地址",
                    value = url,
                    onValueChange = { url = it },
                    placeholder = "https://alist.example.com/",
                )
                TvosField(label = "初始路径", value = initPath, onValueChange = { initPath = it }, placeholder = "可留空")
                TvosField(label = "密码", value = password, onValueChange = { password = it }, placeholder = "可留空", password = true)
                TvosField(label = "Token", value = token, onValueChange = { token = it }, placeholder = "可留空", password = true)
            }
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = TvosType.hint.copy(fontSize = 25.sp), color = Color(0xFFFF453A))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvosActionButton(text = "取消", onClick = onCancel)
            Spacer(Modifier.weight(1f))
            TvosActionButton(
                text = "保存",
                style = TvosButtonStyle.Primary,
                onClick = {
                    when {
                        name.isBlank() -> error = "名称不能为空"
                        type == 0 && localPath.isBlank() -> error = "目录不能为空"
                        type != 0 && url.isBlank() -> error = "地址不能为空"
                        else -> {
                            val json = JSONObject().apply {
                                when (type) {
                                    0 -> put(
                                        "uri",
                                        localPath.trim().let {
                                            if (it.startsWith("file://")) it else "file://$it"
                                        },
                                    )
                                    1 -> {
                                        put("url", url.trim().trimEnd('/') + "/")
                                        put("initPath", initPath.trim().trim('/'))
                                        put("username", username.trim())
                                        put("password", password)
                                    }
                                    else -> {
                                        put("url", url.trim().trimEnd('/') + "/")
                                        put("initPath", initPath.trim().trim('/'))
                                        put("password", password)
                                        put("token", token.trim())
                                    }
                                }
                            }
                            onSave(
                                NetdiskDrive(
                                    id = initial?.id ?: 0,
                                    name = name.trim(),
                                    type = type,
                                    configJson = json.toString(),
                                ),
                            )
                        }
                    }
                },
            )
        }
        Text(
            text = "WebDAV 需含端口与路径；本地文件夹用「选择目录」挑选。",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label3,
        )
    }
    if (showPicker) {
        TvosFolderPicker(
            initial = localPath.removePrefix("file://"),
            onDismiss = { showPicker = false },
            onPick = { picked ->
                localPath = picked.removePrefix("file://")
                if (name.isBlank()) {
                    name = picked.trimEnd('/').substringAfterLast('/')
                }
                showPicker = false
            },
        )
    }
}

