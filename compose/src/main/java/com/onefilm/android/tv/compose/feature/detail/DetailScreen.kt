package com.onefilm.android.tv.compose.feature.detail


import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.onefilm.android.tv.compose.bridge.DetailInfo
import com.onefilm.android.tv.compose.design.KeepScreenOn
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.component.AppLogoLoading
import com.onefilm.android.tv.compose.design.component.RemoteImage
import com.onefilm.android.tv.compose.design.tvos.LocalTvosIsDark
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.feature.player.InlinePlayer
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import kotlinx.coroutines.delay
import com.onefilm.android.tv.compose.R
import androidx.compose.ui.res.stringResource

@Composable
fun DetailScreen(
    state: DetailUiState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onPlay: (flagName: String?, episodeUrl: String?) -> Unit,
    favorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    playingUrl: String? = null,
    onExpandPlayer: () -> Unit = {},
    previewTitle: String? = null,
    previewPoster: String? = null,
    playingEpisodeUrl: String? = null,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        var showSwitchPanel by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
    when (state) {
        DetailUiState.Loading -> DetailContent(
            info = previewDetailInfo(previewTitle, previewPoster, stringResource(R.string.detail_unnamed)),
            onBack = onBack,
            onPlay = onPlay,
            favorite = favorite,
            onToggleFavorite = onToggleFavorite,
            playingUrl = null,
            onExpandPlayer = onExpandPlayer,
            playingEpisodeUrl = null,
            loading = true,
        )
        is DetailUiState.Error -> DetailContent(
            info = previewDetailInfo(previewTitle, previewPoster, stringResource(R.string.detail_unnamed)),
            onBack = onBack,
            onPlay = onPlay,
            favorite = favorite,
            onToggleFavorite = onToggleFavorite,
            playingUrl = null,
            onExpandPlayer = onExpandPlayer,
            playingEpisodeUrl = null,
            errorMessage = stringResource(R.string.detail_load_failed),
            onRetry = onRetry,
        )
        is DetailUiState.Content -> DetailContent(
            state.info,
            onBack,
            onPlay,
            favorite,
            onToggleFavorite,
            playingUrl,
            onExpandPlayer,
            playingEpisodeUrl,
            onCrossSiteSwitch = { showSwitchPanel = true },
        )
    }

        // 手动「跨站换源」候选面板（TV D-pad 列表，复用受控 sourceDataSource 搜索）
        if (showSwitchPanel) {
            val curTitle = (state as? DetailUiState.Content)?.info?.title.orEmpty()
            var switchSources by androidx.compose.runtime.remember(curTitle) {
                androidx.compose.runtime.mutableStateOf<List<com.onefilm.android.tv.compose.bridge.SourceItem>?>(null)
            }
            var switchLoading by androidx.compose.runtime.remember(curTitle) { androidx.compose.runtime.mutableStateOf(true) }
            val switchScope = androidx.compose.runtime.rememberCoroutineScope()
            val switchContext = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.runtime.LaunchedEffect(curTitle) {
                switchLoading = true
                switchSources = kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                    runCatching { com.onefilm.android.tv.compose.bridge.ComposeDependencies.sourceDataSource.load(curTitle) }.getOrNull()
                }
                switchLoading = false
            }
            com.onefilm.android.tv.compose.design.component.AppDialog(
                title = stringResource(R.string.detail_cross_site_switch),
                subtitle = "为「$curTitle」选择其它站点源（选中后立即换源起播首集）",
                onDismiss = { showSwitchPanel = false },
                actions = {
                    com.onefilm.android.tv.compose.design.component.AppDialogAction(
                        label = stringResource(R.string.settings_cancel),
                        autoFocus = false,
                        onClick = { showSwitchPanel = false },
                    )
                },
            ) {
                val listNow = switchSources
                val switchFirstFocus = remember(curTitle) { FocusRequester() }
                when {
                    switchLoading -> androidx.compose.material3.Text("正在跨站搜索可用片源…", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = p.label2)
                    listNow.isNullOrEmpty() -> androidx.compose.material3.Text("未找到其它站点的同名片源", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge, color = p.label2)
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                        ) {
                            itemsIndexed(listNow, key = { _, src -> "${src.key}:${src.id}" }) { index, src ->
                                TvosFocusable(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .then(if (index == 0) Modifier.focusRequester(switchFirstFocus) else Modifier),
                                    shape = RoundedCornerShape(12.dp),
                                    baseColor = p.card,
                                    baseForeground = p.label,
                                    showOutline = true,
                                    focusScale = 1.03f,
                                    contentAlignment = Alignment.Center,
                                    onClick = {
                                        val picked = src
                                        switchScope.launch {
                                            val nd = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    com.onefilm.android.tv.compose.bridge.ComposeDependencies.detailDataSource.load(picked.key, picked.id)
                                                }.getOrNull()
                                            }
                                            val flag = nd?.flags?.firstOrNull { it.episodes.isNotEmpty() } ?: nd?.flags?.firstOrNull()
                                            if (nd != null && flag != null && flag.episodes.isNotEmpty()) {
                                                com.onefilm.android.tv.compose.feature.player.PlaybackSession.setQueue(
                                                    key = picked.key,
                                                    id = picked.id,
                                                    vodTitle = nd.title.ifBlank { picked.title },
                                                    vodPoster = nd.posterUrl,
                                                    flag = flag.name,
                                                    episodes = flag.episodes.map { ep ->
                                                        com.onefilm.android.tv.compose.feature.player.PlaybackEpisode(ep.name.ifBlank { "播放" }, ep.url)
                                                    },
                                                    index = 0,
                                                )
                                                com.onefilm.android.tv.compose.feature.player.PlaybackSession.playEpisode(
                                                    switchContext, 0, com.onefilm.android.tv.compose.bridge.ComposeDependencies.playbackResolver,
                                                )
                                                showSwitchPanel = false
                                                onExpandPlayer()
                                            } else {
                                                android.widget.Toast.makeText(switchContext, "该源详情加载失败，请换其它站点", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                ) {
                                    androidx.compose.material3.Text(
                                        (src.siteName.ifBlank { src.key }) + " · " + src.title,
                                        color = p.label,
                                        fontSize = 28.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 22.dp),
                                    )
                                }
                            }
                        }
                        LaunchedEffect(switchLoading, switchSources) {
                            delay(100)
                            runCatching { switchFirstFocus.requestFocus() }
                        }
                    }
                }
            }
        }
        }
    }
}

private fun previewDetailInfo(title: String?, posterUrl: String?, fallbackTitle: String): DetailInfo = DetailInfo(
    key = "",
    id = "",
    title = title.orEmpty().ifBlank { fallbackTitle },
    posterUrl = posterUrl,
    description = null,
    year = null,
    area = null,
    remarks = null,
    flags = emptyList(),
)

@Composable
private fun DetailContent(
    info: DetailInfo,
    onBack: () -> Unit,
    onPlay: (String?, String?) -> Unit,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    playingUrl: String?,
    onExpandPlayer: () -> Unit,
    playingEpisodeUrl: String?,
    loading: Boolean = false,
    errorMessage: String? = null,
    onRetry: () -> Unit = {},
    onCrossSiteSwitch: (() -> Unit)? = null,
) {
    val p = LocalTvosPalette.current
    var selectedFlagIndex by remember(info.title) { mutableIntStateOf(0) }
    var manualFlagSelection by remember(info.title) { mutableStateOf(false) }
    var reversed by remember(info.title) { mutableStateOf(false) }
    var inlineReady by remember(info.title) { mutableStateOf(false) }
    var initialFocusAssigned by remember(info.title) { mutableStateOf(false) }
    val firstActionFocus = remember { FocusRequester() }
    // 仅首次进入详情页时把焦点放到左侧小屏播放器一次；用户后续手动点集不再把焦点拉回小窗。
    LaunchedEffect(info.title, inlineReady) {
        if (inlineReady && !initialFocusAssigned) {
            initialFocusAssigned = true
            runCatching { firstActionFocus.requestFocus() }
        }
    }
    // inlineReady 只随影片变化延迟组合一次播放器容器，切集不销毁重建容器（由播放器内部换流）
    LaunchedEffect(info.title) {
        inlineReady = false
        delay(250)
        inlineReady = true
    }
    val selectedFlag = info.flags.getOrNull(selectedFlagIndex) ?: info.flags.firstOrNull()
    val playingFlagIndex = info.flags.indexOfFirst { flag -> flag.episodes.any { it.url == playingEpisodeUrl } }
    val episodes = selectedFlag?.episodes.orEmpty()
    val visibleEpisodes = if (reversed) episodes.reversed() else episodes

    LaunchedEffect(playingEpisodeUrl) {
        if (!manualFlagSelection && playingEpisodeUrl != null) {
            val index = info.flags.indexOfFirst { flag -> flag.episodes.any { it.url == playingEpisodeUrl } }
            if (index >= 0) selectedFlagIndex = index
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 80.dp, end = 80.dp, top = 52.dp, bottom = 56.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(396.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                Modifier
                    .weight(0.40f)
                    .fillMaxHeight()
                    .shadow(18.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(1.dp, p.ring, RoundedCornerShape(16.dp)),
            ) {
                if (loading) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLogoLoading(size = 64.dp)
                    }
                } else if (errorMessage != null) {
                    Column(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(errorMessage, color = Color.White, fontSize = 28.sp)
                        Spacer(Modifier.height(10.dp))
                        TvosActionButton(text = stringResource(R.string.detail_retry), onClick = onRetry)
                    }
                } else if (playingUrl != null) {
                    if (inlineReady) {
                        KeepScreenOn(PlaybackSession.isPlaying || PlaybackSession.isBuffering)
                        InlinePlayer(
                            onExpand = onExpandPlayer,
                            modifier = Modifier.fillMaxSize(),
                            focusRequester = firstActionFocus,
                        )
                    } else {
                        InlineCompactLoading()
                    }
                } else if (PlaybackSession.error != null) {
                    // 自动起播解析失败：小窗内给清晰的重试入口（按钮复用详情统一 TvosActionButton），不再无限转圈
                    Column(
                        Modifier.fillMaxSize().background(Color.Black),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = PlaybackSession.error.orEmpty(),
                            color = Color.White,
                            fontSize = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        TvosActionButton(
                            text = stringResource(R.string.detail_retry),
                            onClick = { onPlay(selectedFlag?.name, episodes.getOrNull(0)?.url) },
                        )
                    }
                } else {
                    // 进入详情已自动发起解析：直接显示适配小屏的紧凑加载态（不先闪「点击播放」封面再切加载，消除跳变卡顿感）
                    InlineCompactLoading()
                }
            }

            Column(Modifier.weight(0.60f).fillMaxHeight()) {
                Text(
                    text = info.title.ifBlank { stringResource(R.string.detail_unnamed) },
                    fontSize = 30.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp,
                    color = p.label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                val seriesLabel = stringResource(R.string.detail_type_series)
                val meta = buildList {
                    if (!info.year.isNullOrBlank()) add(info.year.orEmpty())
                    if (episodes.size > 1) {
                        add(seriesLabel)
                    } else if (!info.area.isNullOrBlank()) {
                        add(info.area.orEmpty())
                    }
                    if (!info.remarks.isNullOrBlank()) add(info.remarks.orEmpty())
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = p.label2,
                        fontSize = 30.sp,
                        lineHeight = 30.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val actorLabel = info.actor?.takeIf { it.isNotBlank() }?.let {
                    stringResource(R.string.detail_actor, it)
                }
                val directorLabel = info.director?.takeIf { it.isNotBlank() }?.let {
                    stringResource(R.string.detail_director, it)
                }
                val people = listOfNotNull(actorLabel, directorLabel).joinToString(" · ")
                if (people.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = people,
                        color = p.label2,
                        fontSize = 28.sp,
                        lineHeight = 30.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val playAddress = selectedFlag?.episodes?.firstOrNull()?.url ?: info.playUrl
                if (!playAddress.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.detail_play_url, playAddress),
                        fontSize = 28.sp,
                        lineHeight = 30.sp,
                        color = p.label2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                info.description?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = it,
                        fontSize = 26.sp,
                        lineHeight = 36.sp,
                        color = p.label2,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 1000.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailAction(
                        label = if (favorite) {
                            stringResource(R.string.detail_favorited)
                        } else {
                            stringResource(R.string.detail_add_favorite)
                        },
                        active = favorite,
                        onClick = onToggleFavorite,
                    )
                    DetailAction(
                        label = if (reversed) {
                            stringResource(R.string.detail_asc_order)
                        } else {
                            stringResource(R.string.detail_desc_order)
                        },
                    ) {
                        reversed = !reversed
                    }
                    if (onCrossSiteSwitch != null && info.title.isNotBlank()) {
                        DetailAction(
                            label = stringResource(R.string.detail_cross_site_switch),
                            active = false,
                            onClick = { onCrossSiteSwitch.invoke() },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.detail_lines),
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.label2,
                modifier = Modifier.width(76.dp),
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(info.flags) { index, flag ->
                    DetailLineChip(
                        label = flag.name.ifBlank { stringResource(R.string.detail_default_line) },
                        selected = index == selectedFlagIndex ||
                            (!manualFlagSelection && index == playingFlagIndex),
                        onClick = {
                            selectedFlagIndex = index
                            manualFlagSelection = true
                            reversed = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(visibleEpisodes) { _, episode ->
                EpisodeButton(
                    label = episode.name.ifBlank { stringResource(R.string.detail_unnamed) },
                    playing = playingEpisodeUrl != null && episode.url == playingEpisodeUrl,
                    onClick = { onPlay(selectedFlag?.name, episode.url) },
                )
            }
        }
    }
}

/** 详情内嵌小窗的紧凑加载态：与 PlayerControls inline buffering 尺寸一致（56dp 图标 + 14sp 单行文字）。 */
@Composable
private fun InlineCompactLoading() {
    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppLogoLoading(size = 56.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.player_loading_hint),
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailAction(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    // 选中/已收藏：暗色用中灰 #3A3A3C，浅色用 #E2E2E7，与默认底 p.card 有明显色差
    val selectedFill = if (dark) Color(0xFF3A3A3C) else Color(0xFFE2E2E7)
    TvosFocusable(
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        baseColor = if (active) selectedFill else p.card,
        baseForeground = p.label,
        showOutline = true,
        focusScale = 1.03f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 30.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 26.dp),
        )
    }
}

@Composable
private fun DetailLineChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    val shape = RoundedCornerShape(12.dp)
    val selectedFill = if (dark) Color(0xFF3A3A3C) else Color(0xFFE2E2E7)
    val selectedBorder = if (dark) Color(0xB3FFFFFF) else Color(0x661C1C1E)
    // 选中态包一圈 2dp 描边：电视上远距离也能一眼看出当前线路
    Box(Modifier.border(if (selected) 2.dp else 0.dp, selectedBorder, shape)) {
    TvosFocusable(
        modifier = Modifier.height(56.dp),
        shape = shape,
        selected = selected,
        selectedColor = selectedFill,
        baseColor = p.card,
        focusScale = 1.03f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 28.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 22.dp),
        )
    }
    }
}

@Composable
private fun EpisodeButton(
    label: String,
    playing: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    val shape = RoundedCornerShape(12.dp)
    val selectedFill = if (dark) Color(0xFF3A3A3C) else Color(0xFFE2E2E7)
    val selectedBorder = if (dark) Color(0xB3FFFFFF) else Color(0x661C1C1E)
    Box(Modifier.border(if (playing) 2.dp else 0.dp, selectedBorder, shape)) {
    TvosFocusable(
        modifier = Modifier.fillMaxWidth().height(84.dp),
        shape = shape,
        selected = playing,
        selectedColor = selectedFill,
        baseColor = p.card,
        focusScale = 1.03f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 30.sp,
            fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    }
}

/** 详情页头图优先横版；豆瓣 /view/photo/m/ 升级为 /view/photo/l/ 高清。 */
private fun hdSlide(url: String?): String? =
    url?.replace("/view/photo/m/", "/view/photo/l/")
