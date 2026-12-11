package com.onefilm.android.tv.compose.design.tvos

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * S2 组件验证页（仅 debug 可执行包可见）。
 *
 * 入口：
 * adb shell am start -n com.onefilm.android.tv/.compose.host.ComposeMainActivity \
 *   --ez tvosGallery true
 *
 * 发布前可删除本文件与 ComposeMainActivity 中的入口。
 */
@Composable
fun TvosGalleryScreen() {
    TvosTheme(darkTheme = true) {
        val p = LocalTvosPalette.current
        val firstFocus = remember { FocusRequester() }
        var segment by remember { mutableIntStateOf(0) }
        var compactSegment by remember { mutableIntStateOf(2) }
        var grid by remember { mutableIntStateOf(1) }

        LaunchedEffect(Unit) {
            delay(120)
            runCatching { firstFocus.requestFocus() }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.canvas),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 80.dp, vertical = 56.dp),
            ) {
                Text("TVOS · S2 组件验证", style = TvosType.page, color = p.label)
                Spacer(Modifier.height(6.dp))
                Text(
                    "暗黑 token / 焦点胶囊 / 描边环 / 分段 / 网格 / 面板 / 预览框",
                    style = TvosType.small,
                    color = p.label2,
                )
                val catalogLine = remember {
                    val c = com.onefilm.android.tv.compose.bridge.ComposeDependencies.tvosCatalog
                    if (c == null) {
                        "S3 数据：catalog 未注入"
                    } else {
                        "S3 数据：DoH ${c.dohOptions().size} · 壁纸 ${c.wallpaperOptions().size} · " +
                            "模型 ${c.aiModelOptions().size} · 网盘空间 ${c.netdiskSpaces().size}"
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(catalogLine, style = TvosType.hint, color = p.green)

                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Swatch("画布", p.canvas)
                    Swatch("面板", p.panel)
                    Swatch("选中", p.sel)
                    Swatch("焦点", p.focus)
                    Swatch("开关", p.green)
                    Swatch("删除", p.red)
                }

                Spacer(Modifier.height(26.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Label("分段 · 3 段")
                        TvosSegmentedControl(
                            options = listOf("简约", "暗黑", "跟随系统"),
                            selectedIndex = segment,
                            onSelect = { segment = it },
                        )
                        Spacer(Modifier.height(20.dp))

                        Label("分段 · 6 段（自动缩字号）")
                        TvosSegmentedControl(
                            options = listOf("-40", "-20", "0", "+20", "+40", "+60"),
                            selectedIndex = compactSegment,
                            onSelect = { compactSegment = it },
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                        Spacer(Modifier.height(20.dp))

                        Label("选项网格 · 2 列")
                        TvosOptionGrid(
                            options = listOf("本地文件夹", "WebDAV", "Alist 网页", "SMB 共享"),
                            selectedIndex = grid,
                            onSelect = { grid = it },
                            columns = 2,
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Label("按钮")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvosActionButton("保存", onClick = {}, style = TvosButtonStyle.Primary)
                            TvosActionButton("取消", onClick = {})
                            TvosActionButton("删除", onClick = {}, style = TvosButtonStyle.Danger)
                        }

                        Spacer(Modifier.height(22.dp))
                        Label("面板容器")
                        TvosPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(22.dp)) {
                                Text("网络接口", style = TvosType.row, color = p.label)
                                Spacer(Modifier.height(4.dp))
                                Text("http://192.168.1.81:8899/onefilm/stable.json", style = TvosType.hint, color = p.label2)
                            }
                        }

                        Spacer(Modifier.height(22.dp))
                        Label("16:9 预览框")
                        TvosPreviewFrame {
                            Text(
                                "这一段字幕用来预览效果",
                                style = TvosType.heading,
                                color = Color.White,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Label("壁纸卡 · 5 张之一")
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvosWallpaperCard(
                                label = "纯色 1",
                                onClick = {},
                                color = Color(0xFFE7F1EC),
                                selected = true,
                                modifier = Modifier.weight(1f),
                            )
                            TvosWallpaperCard(
                                label = "网络壁纸",
                                onClick = {},
                                net = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(20.dp))

                        Label("网盘空间")
                        TvosSpaceRow(
                            name = "家庭 NAS",
                            kindLabel = "WebDAV",
                            address = "https://nas.local:5006/",
                            onClick = {},
                            connected = true,
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Label("ASR 模型库")
                        TvosModelRow(
                            name = "普通话",
                            sizeLabel = "150 MB",
                            installed = true,
                            onAction = {},
                        )
                        TvosModelRow(
                            name = "英语（精简）",
                            sizeLabel = "30 MB",
                            installed = false,
                            onAction = {},
                            downloading = true,
                            progress = 42,
                        )
                        TvosModelRow(
                            name = "日语",
                            sizeLabel = "10 MB",
                            installed = false,
                            onAction = {},
                        )
                    }
                }

                Spacer(Modifier.height(26.dp))
                Label("统一提示（非模态）")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvosTip("本片广告过滤成功，祝您观影愉快！", tone = TvosTipTone.Success)
                    TvosTip("已保存")
                    TvosTip("导出失败，请检查存储权限", tone = TvosTipTone.Error)
                }

                Spacer(Modifier.height(26.dp))
                Text(
                    "↑ ↓ ← → 移动焦点 · OK 触发 · 返回退出",
                    style = TvosType.hint,
                    color = p.label2,
                )
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = TvosType.small, color = LocalTvosPalette.current.label2, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun Swatch(name: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(92.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color),
        )
        Spacer(Modifier.height(4.dp))
        Text(name, style = TvosType.tiny, color = LocalTvosPalette.current.label2)
    }
}
