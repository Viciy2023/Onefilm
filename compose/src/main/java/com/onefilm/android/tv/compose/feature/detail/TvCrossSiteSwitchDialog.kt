package com.onefilm.android.tv.compose.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.SourceItem
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import kotlinx.coroutines.delay

/**
 * TV/LITE「跨站换源」面板：布局宽度（980dp）、3 列网格参数、行高（54dp）与右下取消按钮
 * 1:1 对齐首页「请选择首页数据源」TvHomeSitePickerDialog，不挤站点名、取消按钮走统一按钮组件。
 */
@Composable
fun TvCrossSiteSwitchDialog(
    title: String,
    subtitle: String,
    loading: Boolean,
    sources: List<SourceItem>,
    onSelect: (SourceItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        val density = LocalDensity.current
        val shape = RoundedCornerShape(20.dp)
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            CompositionLocalProvider(
                LocalTvosPalette provides p,
                LocalDensity provides density,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .width(980.dp)
                            .background(p.panel, shape)
                            .border(1.dp, p.ring, shape)
                            .padding(horizontal = 32.dp, vertical = 28.dp),
                    ) {
                        Text(
                            text = title,
                            style = TvosType.heading.copy(fontSize = 34.sp),
                            color = p.label,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = subtitle,
                            style = TvosType.hint,
                            color = p.label3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(18.dp))
                        when {
                            loading -> Text("正在跨站搜索可用片源…", style = TvosType.body, color = p.label2)
                            sources.isEmpty() -> Text("未找到其它站点的同名片源", style = TvosType.body, color = p.label2)
                            else -> {
                                val firstFocus = remember(sources) { FocusRequester() }
                                LaunchedEffect(sources) {
                                    delay(120)
                                    runCatching { firstFocus.requestFocus() }
                                }
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 520.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    items(sources, key = { "${it.key}:${it.id}" }) { src ->
                                        val label = src.siteName.ifBlank { src.key }.ifBlank { "未命名站点" }
                                        val modifier = if (src == sources.firstOrNull()) Modifier.focusRequester(firstFocus) else Modifier
                                        TvosFocusable(
                                            modifier = modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            focusScale = 1.02f,
                                            baseColor = p.sel,
                                            contentDescription = label,
                                            onClick = { onSelect(src) },
                                        ) {
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(54.dp)
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = TvosType.value.copy(fontSize = 28.sp),
                                                    color = LocalContentColor.current,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TvosActionButton(
                                text = stringResource(R.string.settings_cancel),
                                onClick = onDismiss,
                            )
                        }
                    }
                }
            }
        }
    }
}
