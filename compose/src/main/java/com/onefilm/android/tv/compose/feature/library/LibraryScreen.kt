package com.onefilm.android.tv.compose.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.zIndex
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.LibraryData
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.component.AppLogoLoading
import com.onefilm.android.tv.compose.design.component.RemoteImage
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import kotlinx.coroutines.delay

/** 历史 / 收藏页：只重画 UI，四个删除回调与 onCardClick 保持原样。 */
@Composable
fun LibraryScreen(
    data: LibraryData?,
    onCardClick: (MediaCard) -> Unit,
    initialTab: Int = 0,
    onDeleteFavorite: (MediaCard) -> Unit = {},
    onClearFavorites: () -> Unit = {},
    onDeleteHistory: (MediaCard) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    val historyMode = initialTab == 1
    val entries = if (historyMode) data?.history.orEmpty() else data?.favorites.orEmpty()
    var deleteMode by remember(historyMode) { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MediaCard?>(null) }
    var pendingClear by remember { mutableStateOf(false) }
    var menuCard by remember { mutableStateOf<MediaCard?>(null) }
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var lastFocusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    // 卡片按「上」回到标题行的删除动作，而不是跳到顶栏。
    val actionsFocus = remember { FocusRequester() }

    // 从详情返回时恢复上次的卡片焦点。
    LaunchedEffect(entries.size) {
        if (entries.isEmpty()) return@LaunchedEffect
        // 从抽屉进入时，抽屉消失后焦点会被系统还回顶栏三横；
        // 连续请求几次，确保最终落在卡片上。
        repeat(3) { attempt ->
            delay(if (attempt == 0) 120 else 220)
            runCatching {
                val target = lastFocusedKey?.let { focusRequesters[it] }
                    ?: entries.firstOrNull()?.let { focusRequesters["${it.key}:${it.id}"] }
                target?.requestFocus()
            }
        }
    }

    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        Column(
            Modifier.fillMaxSize()
                .padding(start = 80.dp, end = 80.dp, top = 8.dp, bottom = 56.dp),
        ) {

            when {
                data == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AppLogoLoading(size = 84.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.player_loading_hint), fontSize = 28.sp, color = p.label2)
                    }
                }

                entries.isEmpty() -> Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        LibraryActions(
                            historyMode = historyMode,
                            deleteMode = deleteMode,
                            enabled = false,
                            onToggleDelete = { deleteMode = !deleteMode },
                            onClear = { pendingClear = true },
                        )
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (historyMode) Icons.Outlined.History else Icons.Outlined.Star,
                                contentDescription = null,
                                tint = p.label3,
                                modifier = Modifier.size(56.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = if (historyMode) {
                                    stringResource(R.string.library_empty_history)
                                } else {
                                    stringResource(R.string.library_empty_favorites)
                                },
                                fontSize = 30.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.label,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (historyMode) stringResource(R.string.library_history_empty) else stringResource(R.string.library_fav_empty),
                                fontSize = 28.sp,
                                color = p.label2,
                            )
                        }
                    }
                }

                else -> {
                    val hint = if (deleteMode) {
                        if (historyMode) {
                            stringResource(R.string.library_hint_delete_record)
                        } else {
                            stringResource(R.string.library_hint_delete_favorite)
                        }
                    } else {
                        if (historyMode) stringResource(R.string.library_hint_history) else stringResource(R.string.library_hint_favorites)
                    }
                    // 标题、数量、说明同一行；右侧是删除类动作（用户要求说明不再单独占一行）。
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (historyMode) "继续观看" else stringResource(R.string.library_watchlist_title),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.label,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (historyMode) stringResource(R.string.library_history_count, entries.size) else stringResource(R.string.library_fav_count, entries.size),
                            fontSize = 25.sp,
                            color = p.label2,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(hint, fontSize = 25.sp, color = p.label2, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        LibraryActions(
                            historyMode = historyMode,
                            deleteMode = deleteMode,
                            enabled = entries.isNotEmpty(),
                            onToggleDelete = { deleteMode = !deleteMode },
                            onClear = { pendingClear = true },
                            firstFocus = actionsFocus,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    if (historyMode) {
                        // 分组阈值跟随「历史保留天数」，改了设置回历史页立即按新天数分组。
                        val recentDays = remember {
                            runCatching {
                                com.onefilm.android.tv.compose.bridge.ComposeDependencies
                                    .settingsDataSource.load().cacheDays
                            }.getOrDefault(7).coerceAtLeast(1)
                        }
                        val threshold = System.currentTimeMillis() - recentDays * 24L * 3600 * 1000
                        val recent = entries.filter { it.lastPlayedAt <= 0L || it.lastPlayedAt >= threshold }
                        val earlier = entries.filter { it.lastPlayedAt > 0L && it.lastPlayedAt < threshold }
                        LibraryRow(
                            entries = recent,
                            historyMode = true,
                            deleteMode = deleteMode,
                            focusRequesters = focusRequesters,
                            onFocusedKey = { lastFocusedKey = it },
                            onOpen = { card -> if (deleteMode) pendingDelete = card else if (menuCard == null) onCardClick(card) },
                            onLongPress = { card -> if (!deleteMode) menuCard = card },
                            upFocus = actionsFocus,
                        )
                        if (earlier.isNotEmpty()) {
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.library_older),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.label,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.library_older_days, recentDays), fontSize = 25.sp, color = p.label2)
                            Spacer(Modifier.height(14.dp))
                            LibraryRow(
                                entries = earlier,
                                historyMode = true,
                                deleteMode = deleteMode,
                                focusRequesters = focusRequesters,
                                onFocusedKey = { lastFocusedKey = it },
                                onOpen = { card -> if (deleteMode) pendingDelete = card else if (menuCard == null) onCardClick(card) },
                                onLongPress = { card -> if (!deleteMode) menuCard = card },
                            upFocus = actionsFocus,
                            )
                        }
                    } else {
                        LibraryRow(
                            entries = entries,
                            historyMode = false,
                            deleteMode = deleteMode,
                            focusRequesters = focusRequesters,
                            onFocusedKey = { lastFocusedKey = it },
                            onOpen = { card -> if (deleteMode) pendingDelete = card else if (menuCard == null) onCardClick(card) },
                            onLongPress = { card -> if (!deleteMode) menuCard = card },
                            upFocus = actionsFocus,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { card ->
        TvosConfirmDialog(
            title = if (historyMode) {
                stringResource(R.string.library_delete_history_title)
            } else {
                stringResource(R.string.library_delete_favorites)
            },
            message = stringResource(R.string.library_confirm_delete, card.title),
            confirmLabel = stringResource(R.string.common_delete),
            confirmStyle = TvosButtonStyle.Danger,
            onConfirm = {
                if (historyMode) onDeleteHistory(card) else onDeleteFavorite(card)
                pendingDelete = null
                if (entries.size <= 1) deleteMode = false
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (pendingClear) {
        TvosConfirmDialog(
            title = if (historyMode) {
                stringResource(R.string.library_delete_all_history_title)
            } else {
                stringResource(R.string.library_delete_all_favorites_title)
            },
            message = if (historyMode) {
                stringResource(R.string.library_confirm_delete_all_history)
            } else {
                stringResource(R.string.library_confirm_delete_all_favorites)
            },
            confirmLabel = stringResource(R.string.library_delete_all_confirm),
            confirmStyle = TvosButtonStyle.Danger,
            onConfirm = {
                if (historyMode) onClearHistory() else onClearFavorites()
                pendingClear = false
                deleteMode = false
            },
            onDismiss = { pendingClear = false },
        )
    }

    menuCard?.let { card ->
        LibraryCardMenu(
            historyMode = historyMode,
            title = card.title,
            onOpen = {
                menuCard = null
                onCardClick(card)
            },
            onRemove = {
                menuCard = null
                pendingDelete = card
            },
            onDismiss = { menuCard = null },
        )
    }
}

@Composable
private fun LibraryRow(
    entries: List<MediaCard>,
    historyMode: Boolean,
    deleteMode: Boolean,
    focusRequesters: MutableMap<String, FocusRequester>,
    onFocusedKey: (String) -> Unit,
    onOpen: (MediaCard) -> Unit,
    onLongPress: (MediaCard) -> Unit,
    upFocus: FocusRequester? = null,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 4.dp,
            end = 4.dp,
            top = 6.dp,
            bottom = 12.dp,
        ),
    ) {
        items(
            count = entries.size,
            key = { index -> "${entries[index].key}:${entries[index].id}:$index" },
        ) { index ->
            val card = entries[index]
            val cardKey = "${card.key}:${card.id}"
            val requester = focusRequesters.getOrPut(cardKey) { FocusRequester() }
            LibraryCard(
                card = card,
                historyMode = historyMode,
                deleteMode = deleteMode,
                modifier = Modifier
                    .focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) onFocusedKey(cardKey) }
                    .then(
                        if (upFocus != null) {
                            Modifier.focusProperties { up = upFocus }
                        } else {
                            Modifier
                        },
                    ),
                onOpen = { onOpen(card) },
                onLongPress = { onLongPress(card) },
            )
        }
    }
}

@Composable
private fun LibraryActions(
    historyMode: Boolean,
    deleteMode: Boolean,
    enabled: Boolean,
    onToggleDelete: () -> Unit,
    onClear: () -> Unit,
    firstFocus: FocusRequester? = null,
) {
    TvosActionButton(
        text = if (deleteMode) {
            stringResource(R.string.library_exit_delete)
        } else if (historyMode) {
            stringResource(R.string.library_delete_records)
        } else {
            stringResource(R.string.library_delete_favorites)
        },
        enabled = enabled,
        onClick = onToggleDelete,
        modifier = if (firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
    )
    if (historyMode) {
        Spacer(Modifier.width(10.dp))
        TvosActionButton(
            text = stringResource(R.string.library_delete_all),
            enabled = enabled,
            onClick = onClear,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryCard(
    card: MediaCard,
    historyMode: Boolean,
    deleteMode: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    // 收藏页跟随设置里的海报样式（横版 16:9 / 竖版 2:3），历史页保持原样。
    val favoritesHorizontal = !historyMode && com.onefilm.android.tv.compose.design.PosterStyleController.horizontal
    val cardWidth = if (historyMode || favoritesHorizontal) 420.dp else 260.dp
    val cardHeight = if (historyMode || favoritesHorizontal) 236.dp else 390.dp
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.1f else 1f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 320f,
            visibilityThreshold = 0.0005f,
        ),
        label = "library-focus",
    )
    Box(
        modifier
            .width(cardWidth)
            .height(cardHeight)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.shape = shape
                clip = true
                ambientShadowColor = Color.Black
                spotShadowColor = Color.Black
                shadowElevation = if (focused) 18.dp.toPx() else 0f
            }
            .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
            .border(if (focused) 3.dp else 0.dp, Color.White, shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpen,
                onLongClick = onLongPress,
            ),
    ) {
        val landscape = card.landscapeUrl?.takeIf { it.isNotBlank() && it != card.posterUrl }
        val topAlignedFallback = (historyMode || favoritesHorizontal) &&
            landscape == null &&
            !card.posterUrl.isNullOrBlank()
        RemoteImage(
            rawUrl = landscape ?: card.posterUrl,
            contentDescription = card.title,
            contentScale = ContentScale.Crop,
            alignment = if (topAlignedFallback) Alignment.TopCenter else Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0x22000000), Color(0xD9000000)),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
        ) {
            Text(
                text = card.title.ifBlank { stringResource(R.string.detail_unnamed) },
                fontSize = if (historyMode) 30.sp else 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitleText = if (historyMode && card.durationMs > 0) {
                stringResource(R.string.library_progress, formatTime(card.positionMs), formatTime(card.durationMs))
            } else {
                card.subtitle
            }
            subtitleText?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = it,
                    fontSize = 25.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (historyMode) {
                val progress = card.progress?.coerceIn(0f, 1f)
                if (progress != null && progress > 0f) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.24f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(Color.White),
                        )
                    }
                }
            }
        }
        if (deleteMode) {
            Box(
                Modifier.fillMaxSize().background(p.red.copy(alpha = 0.38f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.library_delete_selected),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun LibraryCardMenu(
    historyMode: Boolean,
    title: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    // 长按弹出后焦点直接落在「播放」，避免还要先按方向键。
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { playFocus.requestFocus() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .width(640.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                        .border(1.dp, p.ring, RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
                    )
                    MenuRow(stringResource(R.string.common_play), false, onOpen, modifier = Modifier.focusRequester(playFocus))
                    MenuRow(
                        text = if (historyMode) stringResource(R.string.library_continue_remove) else stringResource(R.string.library_watchlist_remove),
                        danger = true,
                        onClick = onRemove,
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    text: String,
    danger: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        baseColor = Color.Transparent,
        baseForeground = if (danger) p.red else p.label,
        focusBackground = if (danger) p.red else null,
        focusForeground = if (danger) Color.White else null,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, fontSize = 30.sp, color = androidx.compose.material3.LocalContentColor.current)
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
