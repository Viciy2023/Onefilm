package com.onefilm.android.tv.mobileui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onefilm.android.tv.R as AppR
import com.onefilm.android.tv.compose.R as ComposeR
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.DetailCache
import com.onefilm.android.tv.compose.bridge.DetailInfo
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.design.KeepScreenOn
import com.onefilm.android.tv.compose.feature.detail.DetailUiState
import com.onefilm.android.tv.compose.feature.detail.DetailViewModel
import com.onefilm.android.tv.compose.feature.player.InlinePlayer
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.detail.SiteFallback
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.mobileui.component.MobileRemoteImage
import com.onefilm.android.tv.mobileui.player.MobileVideoSurface
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * 手机竖屏详情页：
 * - 上半区域是本剧的小播放器（进入详情自动起播，历史集优先）；
 * - 榜单类条目没有播放源时，在本页内搜索可用站点并自动选第一个，结果列在页面下方，可随时换站；
 * - 全程不跳转中间页。
 */
@Composable
fun MobileDetailScreen(
    key: String,
    id: String,
    title: String,
    poster: String?,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: DetailViewModel = viewModel(
        key = "$key:$id",
        factory = viewModelFactory {
            initializer {
                DetailViewModel(key, id, ComposeDependencies.detailDataSource, DetailCache.get(key, id))
            }
        },
    )
    val state by viewModel.state.collectAsState()
    val cachedSite = MobileDetailSiteCache.get(key, id)
    var favorite by remember(key, id) {
        val fk = cachedSite?.key ?: key
        val fi = cachedSite?.id ?: id
        mutableStateOf(runCatching { ComposeDependencies.favoriteStore.isFavorite(fk, fi) }.getOrDefault(false))
    }
    var selectedFlagName by remember(key, id) { mutableStateOf<String?>(null) }
    var selectedEpisodeUrl by remember(key, id) { mutableStateOf<String?>(null) }
    /** 选集倒序：纯展示状态，只影响网格顺序（预览 16）。 */
    var episodeReversed by remember(key, id) { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    var autoStarted by remember(key, id) { mutableStateOf(false) }
    /** 榜单条目在详情页内切换到的可用站点详情（离开详情再回来时恢复，避免重复搜索/切站）。 */
    var siteInfo by remember(key, id) { mutableStateOf(cachedSite) }
    var siteResults by remember(key, id) { mutableStateOf<List<MediaCard>>(emptyList()) }
    var siteSearching by remember { mutableStateOf(false) }
    var siteLoading by remember { mutableStateOf(false) }

    val baseInfo = (state as? DetailUiState.Content)?.info
    val info = siteInfo ?: baseInfo

    LaunchedEffect(key, id) {
        if (DetailCache.get(key, id) == null) viewModel.retry()
    }

    // 换站点：直接在本页加载该站点的详情，不跳转、不重建页面。
    fun selectSite(card: MediaCard, auto: Boolean = false) {
        val currentKey = info?.key ?: key
        val currentId = info?.id ?: id
        if (card.key == currentKey && card.id == currentId) return
        scope.launch {
            siteLoading = true
            val loaded = runCatching {
                ComposeDependencies.detailDataSource.load(card.key, card.id)
            }.getOrNull()
            siteLoading = false
            if (loaded == null || loaded.flags.none { it.episodes.isNotEmpty() }) {
                if (!auto) {
                    android.widget.Toast.makeText(
                        context,
                        context.getString(AppR.string.mobile_no_source),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
                return@launch
            }
            siteInfo = loaded
            MobileDetailSiteCache.put(key, id, loaded)
            favorite = runCatching {
                ComposeDependencies.favoriteStore.isFavorite(loaded.key, loaded.id)
            }.getOrDefault(false)
            selectedFlagName = loaded.flags.firstOrNull()?.name
            selectedEpisodeUrl = loaded.flags.firstOrNull()?.episodes?.firstOrNull()?.url
            autoStarted = false
        }
    }

    // 榜单类条目没有播放源：在详情页内搜索可用站点，结果列在下方，并自动选第一个（不跳页）。
    LaunchedEffect(baseInfo?.key, baseInfo?.id) {
        val base = baseInfo ?: return@LaunchedEffect
        if (base.flags.any { it.episodes.isNotEmpty() } || base.title.isBlank()) return@LaunchedEffect
        if (siteResults.isNotEmpty() || siteSearching) return@LaunchedEffect
        siteSearching = true
        val collected = mutableListOf<MediaCard>()
        runCatching {
            kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                ComposeDependencies.searchDataSource.search(base.title).collect { progress ->
                    if (progress.items.isNotEmpty()) {
                        collected.clear()
                        collected.addAll(progress.items)
                    }
                }
            }
        }
        siteResults = collected
            .filter { it.key.isNotBlank() && it.id.isNotBlank() && !(it.key == key && it.id == id) }
            .distinctBy { "${it.key}@${it.id}" }
            .take(12)
        siteSearching = false
        if (siteInfo == null) {
            siteResults.firstOrNull()?.let { selectSite(it, auto = true) }
        }
    }

    // 详情数据变化（首次加载或换站点）时，重置线路/选集选择。
    LaunchedEffect(info?.key, info?.id) {
        val data = info ?: return@LaunchedEffect
        val playKey = data.key.ifBlank { key }
        val playId = data.id.ifBlank { id }
        val history = runCatching { ComposeDependencies.playbackHistoryStore.find(playKey, playId) }.getOrNull()
        val savedFlag = history?.let { saved ->
            data.flags.firstOrNull { flag -> flag.episodes.any { it.url == saved.episodeUrl } }
        }
        val flag = savedFlag ?: data.flags.firstOrNull()
        selectedFlagName = flag?.name
        selectedEpisodeUrl = flag?.episodes?.firstOrNull { it.url == history?.episodeUrl }?.url
            ?: flag?.episodes?.firstOrNull()?.url
    }

    fun startPlay(episodeUrl: String? = selectedEpisodeUrl, openPlayer: Boolean = true) {
        val data = info ?: return
        val playKey = data.key.ifBlank { key }
        val playId = data.id.ifBlank { id }
        val flag = data.flags.firstOrNull { it.name == selectedFlagName } ?: data.flags.firstOrNull() ?: return
        val episode = flag.episodes.firstOrNull { it.url == episodeUrl } ?: flag.episodes.firstOrNull() ?: return
        val index = flag.episodes.indexOf(episode).coerceAtLeast(0)
        PlaybackSession.setQueue(
            key = playKey,
            id = playId,
            vodTitle = data.title,
            vodPoster = data.posterUrl,
            flag = flag.name,
            episodes = flag.episodes.map { PlaybackEpisode(it.name, it.url) },
            index = index,
            vodYear = data.year.orEmpty(),
            vodDesc = data.description.orEmpty(),
        )
        PlaybackSession.setAlternatives(
            data.flags.map { detailFlag ->
                detailFlag.name to detailFlag.episodes.map { PlaybackEpisode(it.name, it.url) }
            },
        )
        val history = runCatching { ComposeDependencies.playbackHistoryStore.find(playKey, playId) }.getOrNull()
        val start = if (history?.episodeUrl == episode.url) {
            (history.positionMs - 10_000L).coerceAtLeast(0L)
        } else {
            0L
        }
        PlaybackSession.setMarks(history?.openingMs ?: 0L, history?.endingMs ?: 0L)
        starting = true
        // 统一走 playEpisode：享受代次取消（防连点乱序）与 PlaybackSession.error 写入（触发跨站自动换源）
        PlaybackSession.playEpisode(
            context = context,
            index = index,
            resolver = ComposeDependencies.playbackResolver,
            overrideStartMs = start,
            onResult = { ok ->
                starting = false
                if (ok) {
                    if (openPlayer) onOpenPlayer()
                } else {
                    android.widget.Toast.makeText(
                        context,
                        context.getString(ComposeR.string.player_play_failed),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            },
        )
    }

    // 进入详情自动起播（历史集优先）；从全屏返回时同一部剧还在播则不重播。
    LaunchedEffect(info?.key, info?.id, selectedEpisodeUrl) {
        val data = info ?: return@LaunchedEffect
        if (autoStarted) return@LaunchedEffect
        val playKey = data.key.ifBlank { key }
        val playId = data.id.ifBlank { id }
        // 只有底层播放器存活、仍有媒体（非 STATE_IDLE 已释放/清空状态）时才跳过重播；否则重新起播避免黑屏
        val activePlayer = PlaybackSession.player
        val hasLivePlayback = activePlayer != null &&
            activePlayer.playbackState != androidx.media3.common.Player.STATE_IDLE &&
            !PlaybackSession.url.isNullOrBlank()
        if (PlaybackSession.siteKey == playKey && PlaybackSession.vodId == playId && hasLivePlayback) {
            autoStarted = true
            return@LaunchedEffect
        }
        if (data.flags.none { it.episodes.isNotEmpty() }) return@LaunchedEffect
        val episode = selectedEpisodeUrl ?: return@LaunchedEffect
        autoStarted = true
        startPlay(episode, openPlayer = false)
    }

    // 跨站换源：竖屏底部弹窗选源（也供非临时播放错误时自动/手动回退使用）
    var showSiteSwitchSheet by remember { mutableStateOf(false) }
    var siteSwitchCandidates by remember(key, id) { mutableStateOf<List<MediaCard>>(emptyList()) }
    var siteSwitchSearching by remember { mutableStateOf(false) }
    var siteSwitchManual by remember { mutableStateOf(false) }
    var siteSwitchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun openCrossSiteSwitch(autoPick: Boolean, fromManual: Boolean = !autoPick) {
        val data = info ?: return
        if (data.title.isBlank()) return
        siteSwitchJob?.cancel()
        siteSwitchSearching = true
        siteSwitchManual = fromManual
        if (fromManual || !autoPick) {
            // 手动点击立即弹出面板展示搜索进度，边搜边填结果，不再让用户干等 8 秒误以为没反应
            siteSwitchCandidates = emptyList()
            showSiteSwitchSheet = true
        }
        siteSwitchJob = scope.launch {
            if (!fromManual) {
                SiteFallback.reset(data.title)
                SiteFallback.mark(data.key)
            }
            val found = mutableListOf<MediaCard>()
            var lastPush = 0L
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    ComposeDependencies.searchDataSource.search(data.title).collect { progress ->
                        if (progress.items.isNotEmpty()) {
                            found.clear()
                            found.addAll(progress.items)
                            val now = System.currentTimeMillis()
                            if (showSiteSwitchSheet && now - lastPush >= 250L) {
                                lastPush = now
                                siteSwitchCandidates = found.filter { it.key.isNotBlank() && it.id.isNotBlank() && it.key != data.key }.distinctBy { it.key }
                            }
                        }
                    }
                }
            }
            if (siteSwitchJob?.isCancelled == true) return@launch
            val candidates = found
                .filter { it.key.isNotBlank() && it.id.isNotBlank() && it.key != data.key }
                .distinctBy { it.key }
            siteSwitchSearching = false
            siteSwitchCandidates = candidates
            if (autoPick && !fromManual) {
                val target = candidates.firstOrNull { cand ->
                    SiteFallback.hasBudget() && !SiteFallback.isTried(cand.key) && SiteFallback.mark(cand.key)
                }
                if (target != null) {
                    selectSite(target, auto = true)
                    return@launch
                }
            }
            showSiteSwitchSheet = true
        }
    }

    // 非瞬时播放错误且同站线路回退无效时，自动尝试同片名其它站点（受 SiteFallback 预算限制，最多 3 站）
    LaunchedEffect(PlaybackSession.error, info?.key, info?.id) {
        val err = PlaybackSession.error ?: return@LaunchedEffect
        if (PlaybackSession.errorTransient) return@LaunchedEffect
        val data = info ?: return@LaunchedEffect
        if (data.title.isBlank()) return@LaunchedEffect
        SiteFallback.reset(data.title)
        SiteFallback.mark(PlaybackSession.siteKey ?: data.key)
        if (!SiteFallback.hasBudget()) return@LaunchedEffect
        if (!siteSwitchSearching) openCrossSiteSwitch(autoPick = true)
    }

    BackHandler { onBack() }

    // 跨站换源底部弹窗（手机竖屏触控样式，不套 TV 画布）
    if (showSiteSwitchSheet) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { siteSwitchJob?.cancel(); siteSwitchSearching = false; showSiteSwitchSheet = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                androidx.compose.material3.Surface(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text("跨站换源（同片名其它站点）", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (siteSwitchSearching) "正在搜索其它站点…"
                            else if (siteSwitchManual) "选择同片名的其他站点继续播放："
                            else "当前线路播放异常，可选择一个可用站点继续播放：",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        if (siteSwitchCandidates.isEmpty() && !siteSwitchSearching) {
                            Text("未搜到其它可用站点", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 360.dp),
                        ) {
                            items(items = siteSwitchCandidates, key = { c -> "${c.key}:${c.id}" }) { c ->
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                        .clickable {
                                            showSiteSwitchSheet = false
                                            selectSite(c)
                                        }
                                        .padding(12.dp),
                                ) {
                                    Text(
                                        c.title.ifBlank { "未命名" },
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        listOfNotNull(c.siteName, c.subtitle).filter { it.isNotBlank() }.joinToString(" · "),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = stringResource(com.onefilm.android.tv.R.string.dialog_negative),
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                            modifier = Modifier.fillMaxWidth(),
                            height = 44.dp,
                            onClick = { siteSwitchJob?.cancel(); siteSwitchSearching = false; showSiteSwitchSheet = false },
                        )
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        when (val current = state) {
            DetailUiState.Loading -> Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "‹",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 8.dp),
                    )
                    Text(
                        title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    MobileRemoteImage(
                        rawUrl = poster,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                    )
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            is DetailUiState.Error -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(ComposeR.string.detail_load_failed),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { viewModel.retry() }) {
                    Text(stringResource(ComposeR.string.detail_retry))
                }
                TextButton(onClick = onBack) {
                    Text(stringResource(ComposeR.string.common_back))
                }
            }

            is DetailUiState.Content -> {
                val data = info ?: current.info
                val playKey = data.key.ifBlank { key }
                val playId = data.id.ifBlank { id }
                val flag = data.flags.firstOrNull { it.name == selectedFlagName } ?: data.flags.firstOrNull()
                val episodes = flag?.episodes.orEmpty()
                val searchingSite = siteInfo == null &&
                    data.flags.none { it.episodes.isNotEmpty() } &&
                    siteSearching
                val playing = PlaybackSession.siteKey == playKey &&
                    PlaybackSession.vodId == playId &&
                    PlaybackSession.player != null
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "‹",
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onBack)
                                        .padding(horizontal = 8.dp),
                                )
                                Text(
                                    data.title.ifBlank { title },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            if (playing) {
                                // 详情页内嵌播放器同样会长时间播放，播放/缓冲期间必须保持屏幕常亮
                                KeepScreenOn(PlaybackSession.isPlaying || PlaybackSession.isBuffering)
                                InlinePlayer(
                                    onExpand = onOpenPlayer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp)),
                                    video = { MobileVideoSurface(Modifier.fillMaxSize()) },
                                )
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MobileRemoteImage(
                                        rawUrl = data.landscapeUrl?.takeIf { it.isNotBlank() } ?: data.posterUrl ?: poster,
                                        contentDescription = data.title,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (starting || siteLoading || siteSearching) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                modifier = Modifier.size(28.dp),
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                stringResource(ComposeR.string.player_loading_hint),
                                                color = Color.White,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                data.title.ifBlank { title },
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            val meta = listOfNotNull(
                                data.year?.takeIf { it.isNotBlank() },
                                data.area?.takeIf { it.isNotBlank() },
                                data.remarks?.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    meta,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            if (!data.description.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                var descExpanded by remember { mutableStateOf(false) }
                                Text(
                                    data.description.orEmpty(),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    maxLines = if (descExpanded) Int.MAX_VALUE else 5,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                // 只影响本页展示，不写入任何设置
                                Text(
                                    text = stringResource(
                                        if (descExpanded) AppR.string.mobile_desc_collapse
                                        else AppR.string.mobile_desc_expand,
                                    ),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .clickable { descExpanded = !descExpanded },
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                com.onefilm.android.tv.mobileui.design.MobileButton(
                                    text = stringResource(AppR.string.play),
                                    modifier = Modifier.weight(1f),
                                    style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Primary,
                                    enabled = !starting && !siteLoading && !siteSearching && episodes.isNotEmpty(),
                                    onClick = {
                                        val alreadyPlaying = PlaybackSession.siteKey == playKey &&
                                            PlaybackSession.vodId == playId &&
                                            PlaybackSession.player?.let { it.playbackState != androidx.media3.common.Player.STATE_IDLE } == true
                                        if (alreadyPlaying) onOpenPlayer() else startPlay(openPlayer = true)
                                    },
                                )
                                com.onefilm.android.tv.mobileui.design.MobileButton(
                                    text = if (favorite) stringResource(AppR.string.keep_add)
                                    else stringResource(AppR.string.keep),
                                    modifier = Modifier.weight(1f),
                                    style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                                    onClick = {
                                        runCatching {
                                            ComposeDependencies.favoriteStore.toggle(playKey, playId, "", data.title, data.posterUrl)
                                            favorite = ComposeDependencies.favoriteStore.isFavorite(playKey, playId)
                                        }
                                    },
                                )
                            }
                            if (data.flags.size > 1 || data.title.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(AppR.string.mobile_line_title),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (data.title.isNotBlank()) {
                                        com.onefilm.android.tv.mobileui.design.MobileButton(
                                            text = "跨站换源",
                                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                                            height = 44.dp,
                                            enabled = !siteSwitchSearching,
                                            onClick = { openCrossSiteSwitch(autoPick = false) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    data.flags.forEach { item ->
                                        item {
                                            val selected = item.name == (flag?.name ?: data.flags.firstOrNull()?.name)
                                            Text(
                                                item.name,
                                                fontSize = 12.sp,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        if (selected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                    )
                                                    .clickable {
                                                        if (selected) return@clickable
                                                        selectedFlagName = item.name
                                                        val playKeyNow = data.key.ifBlank { key }
                                                        val playIdNow = data.id.ifBlank { id }
                                                        val playerBusy = PlaybackSession.player?.let {
                                                            it.playbackState != androidx.media3.common.Player.STATE_IDLE
                                                        } ?: false
                                                        val playingThisVod = PlaybackSession.siteKey == playKeyNow &&
                                                            PlaybackSession.vodId == playIdNow &&
                                                            !PlaybackSession.url.isNullOrBlank() && playerBusy
                                                        val idx = PlaybackSession.currentIndex
                                                            .coerceIn(0, (item.episodes.size - 1).coerceAtLeast(0))
                                                        val targetUrl = item.episodes.getOrNull(idx)?.url
                                                            ?: item.episodes.firstOrNull()?.url
                                                        selectedEpisodeUrl = targetUrl
                                                        if (playingThisVod && item.episodes.isNotEmpty()) {
                                                            // 正在播放本剧：直接切线路，保持当前集索引与播放进度（D17 代次保护在 playEpisode 内）
                                                            PlaybackSession.setAlternatives(
                                                                data.flags.map { f -> f.name to f.episodes.map { ep -> PlaybackEpisode(ep.name, ep.url) } },
                                                            )
                                                            PlaybackSession.switchLineTo(item.name)
                                                        } else if (targetUrl != null) {
                                                            // 未在播本剧时直接手动起播新线路，不再受 autoStarted 拦截
                                                            startPlay(targetUrl, openPlayer = false)
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (!searchingSite) {
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(ComposeR.string.player_select_episode),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = stringResource(AppR.string.mobile_reverse_order),
                                        fontSize = 13.sp,
                                        fontWeight = if (episodeReversed) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (episodeReversed) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { episodeReversed = !episodeReversed }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                if (episodes.isEmpty()) {
                                    Text(
                                        stringResource(AppR.string.mobile_no_source),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                    val displayEpisodes = if (episodeReversed) {
                        episodes.mapIndexed { index, episode -> index to episode }.reversed()
                    } else {
                        episodes.mapIndexed { index, episode -> index to episode }
                    }
                    itemsIndexed(displayEpisodes) { _, item ->
                        val originalIndex = item.first
                        val episode = item.second
                        val selected = episode.url == selectedEpisodeUrl
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    // 当前集：整格反色填充，远距离也能一眼看出
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable {
                                    selectedEpisodeUrl = episode.url
                                    startPlay(episode.url, openPlayer = false)
                                }
                                .height(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                episode.name.ifBlank { "${originalIndex + 1}" },
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (siteResults.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(top = 10.dp)) {
                                Text(
                                    stringResource(AppR.string.mobile_other_sites),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                                siteResults.forEach { card ->
                                    val selected = card.key == playKey && card.id == playId
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                else Color.Transparent,
                                            )
                                            .clickable { selectSite(card) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                card.siteName ?: card.key,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            Text(
                                                card.title.ifBlank { card.id },
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface,
                                            )
                                            val sub = card.subtitle
                                            if (!sub.isNullOrBlank()) {
                                                Text(
                                                    sub,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Text(
                                                "✓",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 榜单条目选中的站点详情缓存：返回详情页时不再重新搜索/切站。 */
private object MobileDetailSiteCache {
    private val map = java.util.concurrent.ConcurrentHashMap<String, DetailInfo>()

    fun get(key: String, id: String): DetailInfo? = map["$key@$id"]

    fun put(key: String, id: String, info: DetailInfo) {
        map["$key@$id"] = info
    }
}
