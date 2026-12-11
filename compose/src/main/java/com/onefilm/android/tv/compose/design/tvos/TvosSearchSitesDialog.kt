package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.delay

/**
 * 参与搜索的站点面板（TVOS 共享组件）。
 *
 * 站点数量随当前点播接口变化（常见 20–40 个），两列滚动列表，每项带复选框；开关即时写回。
 * 任何 TV/LITE 页面需要「选择参与搜索的站点」，都必须复用它，不得再写第二套列表。
 */
@Composable
fun TvosSearchSitesDialog(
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
                        style = TvosType.heading.copy(fontSize = 30.sp),
                        color = p.label,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (sites.isEmpty()) {
                            if (loading) "加载中…" else "接口未加载"
                        } else {
                            "$enabledCount / ${sites.size}"
                        },
                        style = TvosType.value.copy(fontSize = 28.sp),
                        color = p.label2,
                    )
                }
                Text(
                    text = "关闭的站点不会参与搜索，回到列表中栏即时显示数量。",
                    style = TvosType.hint.copy(fontSize = 25.sp),
                    color = p.label3,
                )
                if (sites.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (loading) "正在加载接口站点…" else "当前接口没有可搜索的站点",
                            style = TvosType.value.copy(fontSize = 28.sp),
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
                            TvosSearchSiteCell(
                                item = item,
                                focusRequester = if (index == 0) firstFocus else null,
                                onToggle = onToggle,
                            )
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

/**
 * 单个站点行：复选框 + 名称。对话框与设置页内嵌列表共用同一套样式。
 */
@Composable
internal fun TvosSearchSiteCell(
    item: SearchSiteItem,
    focusRequester: FocusRequester? = null,
    onToggle: (String, Boolean) -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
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
                style = TvosType.value.copy(fontSize = 28.sp),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 设置页右栏内嵌的站点选择：全部启用 / 全部关闭 / 完成在上，站点两列多行占满剩余高度。
 *
 * 与 [TvosSearchSitesDialog] 共用 [TvosSearchSiteCell]，避免第二套站点样式。
 */
@Composable
fun TvosSearchSitesInline(
    sites: List<SearchSiteItem>,
    loading: Boolean,
    onToggle: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit,
    onDone: () -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                onClick = onDone,
                style = TvosButtonStyle.Primary,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        if (sites.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (loading) "正在加载接口站点…" else "当前接口没有可搜索的站点",
                    style = TvosType.value,
                    color = p.label2,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(sites, key = { _, item -> item.key }) { index, item ->
                    TvosSearchSiteCell(
                        item = item,
                        focusRequester = if (index == 0) firstFocus else null,
                        onToggle = onToggle,
                    )
                }
            }
        }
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
                style = TvosType.small.copy(fontSize = 25.sp),
                color = color,
            )
        }
    }
}
