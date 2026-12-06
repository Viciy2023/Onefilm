package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.bridge.SearchSiteItem
import com.onefilm.android.tv.compose.design.tvos.LocalTvosIsDark
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.tvosText
import kotlinx.coroutines.delay

/**
 * 文本编辑弹窗（弹幕屏蔽词 / 自定义 UA）。
 *
 * 输入框复用设置面板的 [TvosField]（与地址二屏同一套外观），不再引入 Material3 OutlinedTextField。
 * 弹层是独立窗口，必须重新提供 palette / 主题，否则简约主题下会变回深色。
 */
@Composable
internal fun TvosTextEditDialog(
    title: String,
    hint: String,
    initial: String,
    placeholder: String,
    confirmLabel: String = "保存",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalTvosIsDark.current
    var draft by remember { mutableStateOf(initial) }
    val fieldFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = isDark) {
            val p = LocalTvosPalette.current
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .width(820.dp)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 26.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(tvosText(title), style = TvosType.heading.copy(fontSize = 28.sp), color = p.label)
                Text(hint, style = TvosType.hint.copy(fontSize = 16.sp), color = p.label2)
                TvosField(
                    label = "内容",
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = placeholder,
                    modifier = Modifier.focusRequester(fieldFocus),
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvosActionButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    TvosActionButton(
                        text = confirmLabel,
                        onClick = { onConfirm(draft.trim()) },
                        style = TvosButtonStyle.Primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { fieldFocus.requestFocus() }
    }
}

/**
 * 参与搜索的站点列表：逐项开关 + 全部启用 / 全部关闭。
 *
 * 站点数量随当前点播接口变化（常见 20–40 个），两列滚动列表，每项带复选框；开关即时写回，
 * 与旧设置页的 SearchSitesDialog 行为一致。
 */
@Composable
internal fun TvosSearchSitesDialog(
    sites: List<SearchSiteItem>,
    loading: Boolean = false,
    onToggle: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalTvosIsDark.current
    val firstFocus = remember { FocusRequester() }
    val enabledCount = sites.count { it.enabled }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = isDark) {
            val p = LocalTvosPalette.current
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .width(1120.dp)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 26.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "参与搜索的站点",
                        style = TvosType.heading.copy(fontSize = 28.sp),
                        color = p.label,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (sites.isEmpty()) (if (loading) "加载中…" else "接口未加载") else "$enabledCount / ${sites.size}",
                        style = TvosType.value.copy(fontSize = 20.sp),
                        color = p.label2,
                    )
                }
                Text(
                    text = "关闭的站点不会参与搜索，回到列表中栏即时显示数量。",
                    style = TvosType.hint.copy(fontSize = 16.sp),
                    color = p.label3,
                )
                if (sites.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (loading) "正在加载接口站点…" else "当前接口没有可搜索的站点",
                            style = TvosType.value.copy(fontSize = 20.sp),
                            color = p.label2,
                        )
                    }
                } else {
                    // 两列布局 + 复选框：取消勾选即不参与搜索，比单列文字更直观。
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().height(520.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(sites, key = { _, item -> item.key }) { index, item ->
                            TvosFocusable(
                                modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                                selected = false,
                                shape = RoundedCornerShape(10.dp),
                                baseColor = p.sel,
                                onClick = { onToggle(item.key, !item.enabled) },
                            ) { focused ->
                                val color = if (focused) {
                                    androidx.compose.material3.LocalContentColor.current
                                } else {
                                    p.label
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TvosCheckbox(checked = item.enabled, color = color)
                                    Text(
                                        text = item.name.ifBlank { item.key },
                                        style = TvosType.value.copy(fontSize = 18.sp),
                                        color = color,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvosActionButton(
                        text = "全部启用",
                        onClick = { onAll(true) },
                        modifier = Modifier.weight(1f),
                    )
                    TvosActionButton(
                        text = "全部关闭",
                        onClick = { onAll(false) },
                        modifier = Modifier.weight(1f),
                    )
                    TvosActionButton(
                        text = "完成",
                        onClick = onDismiss,
                        style = TvosButtonStyle.Primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstFocus.requestFocus() }
    }
}


/** 站点复选框：勾选 = 参与搜索；只用描边 + 勾号，焦点反色时也清晰。 */
@Composable
private fun TvosCheckbox(checked: Boolean, color: Color) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(shape)
            .border(2.dp, if (checked) color else color.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Text(
                text = "✓",
                style = TvosType.small.copy(fontSize = 15.sp),
                color = color,
            )
        }
    }
}