package com.onefilm.android.tv.compose.feature.home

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
import com.onefilm.android.tv.compose.bridge.HomeSiteOption
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import kotlinx.coroutines.delay

/**
 * TV 端「请选择首页数据源」面板（tvOS 卡片）。
 *
 * 与手机共用的 [HomeSitePickerDialog] 分开维护，避免把 TV 的 1920 画布
 * 字号、焦点逻辑带进手机端（见 AGENTS 第 3 节）。
 */
@Composable
fun TvHomeSitePickerDialog(
    options: List<HomeSiteOption>,
    onPick: (String) -> Unit,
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
                            text = stringResource(R.string.home_pick_site),
                            style = TvosType.heading.copy(fontSize = 34.sp),
                            color = p.label,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_pick_site_hint),
                            style = TvosType.hint,
                            color = p.label3,
                        )
                        Spacer(Modifier.height(18.dp))
                        if (options.isEmpty()) {
                            Text(
                                text = stringResource(R.string.home_pick_site_empty),
                                style = TvosType.body,
                                color = p.label2,
                            )
                        } else {
                            SiteGrid(options = options, onPick = onPick)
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

@Composable
private fun SiteGrid(
    options: List<HomeSiteOption>,
    onPick: (String) -> Unit,
) {
    val initial = remember(options) { options.firstOrNull { it.current } ?: options.first() }
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(options) {
        delay(120)
        runCatching { initialFocus.requestFocus() }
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
        items(options, key = { it.key }) { option ->
            SiteRow(
                option = option,
                onPick = onPick,
                modifier = if (option.key == initial.key) Modifier.focusRequester(initialFocus) else Modifier,
            )
        }
    }
}

@Composable
private fun SiteRow(
    option: HomeSiteOption,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    // 站点名可能为空（接口没给 name）：退化到 key，再退化到占位，避免出现空白行。
    val label = option.name.ifBlank { option.key }.ifBlank { "未命名站点" }
    TvosFocusable(
        modifier = modifier.fillMaxWidth(),
        selected = option.current,
        shape = RoundedCornerShape(10.dp),
        focusScale = 1.02f,
        baseColor = p.sel,
        contentDescription = label,
        onClick = { onPick(option.key) },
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
                style = TvosType.value.copy(
                    fontSize = 28.sp,
                    fontWeight = if (option.current) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = androidx.compose.material3.LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (option.current) {
                Text(
                    text = stringResource(R.string.home_pick_site_current),
                    style = TvosType.small.copy(fontSize = 24.sp),
                    color = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
    }
}
