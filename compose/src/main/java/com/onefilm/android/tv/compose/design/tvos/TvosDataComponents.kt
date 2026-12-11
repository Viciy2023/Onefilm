package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 壁纸卡：16:9 缩略 + 名称；第 5 张网络壁纸传 [net] = true。 */
@Composable
fun TvosWallpaperCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    net: Boolean = false,
    selected: Boolean = false,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier,
        selected = selected,
        shape = RoundedCornerShape(12.dp),
        baseColor = p.sel,
        selectedColor = p.card,
        onClick = onClick,
        contentDescription = label,
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (net) p.track else color ?: p.track),
                contentAlignment = Alignment.Center,
            ) {
                if (net) {
                    Text("壁纸接口", style = TvosType.tiny, color = p.label2)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = TvosType.small,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = LocalContentColor.current,
                )
                if (selected) {
                    Text("✓", style = TvosType.small, color = LocalContentColor.current.copy(alpha = 0.75f))
                }
            }
        }
    }
}

/** ASR 模型行：名称 + 体积 + 状态 + 下载/删除。 */
@Composable
fun TvosModelRow(
    name: String,
    sizeLabel: String,
    installed: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    downloading: Boolean = false,
    progress: Int = 0,
) {
    val p = LocalTvosPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(name, style = TvosType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = p.label, maxLines = 1)
            Text(sizeLabel, style = TvosType.hint, color = p.label2, maxLines = 1)
        }
        Text(
            text = when {
                downloading -> "下载中 $progress%"
                installed -> "已安装"
                else -> "未安装"
            },
            style = TvosType.hint,
            color = if (installed) p.green else p.label2,
        )
        Spacer(Modifier.padding(start = 16.dp))
        TvosFocusable(
            shape = RoundedCornerShape(10.dp),
            baseColor = p.sel,
            selectedColor = p.sel,
            onClick = onAction,
            contentDescription = if (installed) "删除 $name" else "下载 $name",
        ) {
            Box(
                modifier = Modifier
                    .height(42.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (installed) "删除" else "下载",
                    style = TvosType.small,
                    color = if (installed) p.red else LocalContentColor.current,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 网盘空间行：名称 + 类型 · 地址 + 连接状态。 */
@Composable
fun TvosSpaceRow(
    name: String,
    kindLabel: String,
    address: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    connected: Boolean = false,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        onClick = onClick,
        contentDescription = name,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(name, style = TvosType.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = LocalContentColor.current, maxLines = 1)
                Text("$kindLabel · $address", style = TvosType.hint, color = p.label2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = if (connected) "已连接" else "本地",
                style = TvosType.hint,
                color = if (connected) p.green else p.label2,
            )
        }
    }
}
