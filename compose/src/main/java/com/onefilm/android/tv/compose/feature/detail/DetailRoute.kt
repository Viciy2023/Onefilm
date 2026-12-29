package com.onefilm.android.tv.compose.feature.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onefilm.android.tv.compose.bridge.DetailDataSource
import com.onefilm.android.tv.compose.bridge.DetailCache
import com.onefilm.android.tv.compose.bridge.FavoriteStore
import com.onefilm.android.tv.compose.bridge.PlaybackResolver
import com.onefilm.android.tv.compose.bridge.PlaybackHistoryStore
import com.onefilm.android.tv.compose.bridge.SearchDataSource
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@Composable
fun DetailRoute(
    key: String,
    id: String,
    previewTitle: String? = null,
    previewPoster: String? = null,
    dataSource: DetailDataSource,
    favoriteStore: FavoriteStore,
    playbackResolver: PlaybackResolver,
    historyStore: PlaybackHistoryStore,
    onBack: () -> Unit,
    onEnterFullscreen: () -> Unit,
    searchDataSource: SearchDataSource? = null,
    onSwitchSite: ((key: String, id: String, title: String, poster: String?) -> Unit)? = null,
) {
    val viewModel: DetailViewModel = viewModel(
        key = "$key:$id",
        factory = viewModelFactory {
            initializer { DetailViewModel(key, id, dataSource, DetailCache.get(key, id)) }
        },
    )
    val state by viewModel.state.collectAsState()
    var favorite by remember(key, id) { mutableStateOf(false) }
    LaunchedEffect(key, id) {
        // 组合期不直接同步查 DB：移 IO 协程读主键结果后回填心形（LITE 慢闪存友好）
        favorite = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { favoriteStore.isFavorite(key, id) }.getOrDefault(false)
        }
    }
    var playingUrl by rememberSaveable(key, id) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(key, id) {
        if (DetailCache.get(key, id) == null) viewModel.retry()
    }
    var autoStarted by rememberSaveable(key, id) { mutableStateOf(false) }

    // 同源重试、线路切换都失败后，再尝试同名的其他站点（最多 2 次）。
    LaunchedEffect(PlaybackSession.error, key, id) {
        val message = PlaybackSession.error ?: return@LaunchedEffect
        if (PlaybackSession.errorTransient) return@LaunchedEffect
        val source = searchDataSource ?: return@LaunchedEffect
        val switch = onSwitchSite ?: return@LaunchedEffect
        val info = (state as? DetailUiState.Content)?.info ?: return@LaunchedEffect
        SiteFallback.reset(info.title)
        SiteFallback.mark(key)
        if (!SiteFallback.hasBudget()) return@LaunchedEffect
        val candidate = runCatching {
            source.search(info.title)
                .firstOrNull { it.items.isNotEmpty() }
                ?.items
                ?.firstOrNull { it.key.isNotBlank() && it.id.isNotBlank() && it.key != key }
        }.getOrNull() ?: return@LaunchedEffect
        if (!SiteFallback.mark(candidate.key)) return@LaunchedEffect
        switch(candidate.key, candidate.id, candidate.title.ifBlank { info.title }, candidate.posterUrl)
    }

    fun startPlayback(flagName: String?, episodeUrl: String?) {
        val info = (state as? DetailUiState.Content)?.info ?: return
        val history = historyStore.find(key, id)
        var flag = info.flags.firstOrNull { it.name == flagName }
        var episode = flag?.episodes?.firstOrNull { it.url == episodeUrl }
        if (flag == null && history != null) {
            for (candidate in info.flags) {
                val matched = candidate.episodes.firstOrNull { it.url == history.episodeUrl }
                if (matched != null) {
                    flag = candidate
                    episode = matched
                    break
                }
            }
        }
        if (flag == null) flag = info.flags.firstOrNull()
        if (episode == null) episode = flag?.episodes?.firstOrNull()
        if (flag == null || episode == null) return
        val sourceUrl = episode.url
        if (sourceUrl.isBlank()) return
        val index = flag.episodes.indexOf(episode).coerceAtLeast(0)
        val selectedFlag = flag
        // 先更新队列与选中集让界面立即响应，再统一走 playEpisode 的代次、错误与自动换源链路
        PlaybackSession.setQueue(
            key = key,
            id = id,
            vodTitle = info.title,
            vodPoster = info.posterUrl,
            flag = selectedFlag.name,
            episodes = selectedFlag.episodes.map { PlaybackEpisode(it.name, it.url) },
            index = index,
            vodYear = info.year.orEmpty(),
            vodDesc = info.description.orEmpty(),
        )
        PlaybackSession.setAlternatives(
            info.flags.map { detailFlag ->
                detailFlag.name to detailFlag.episodes.map { PlaybackEpisode(it.name, it.url) }
            },
        )
        if (history != null) {
            PlaybackSession.setMarks(history.openingMs, history.endingMs)
        } else {
            PlaybackSession.setMarks(0L, 0L)
        }
        // 解析起播是异步的：必须在 onResult 成功回调里更新小窗门控。同步读 PlaybackSession.url 拿到的是旧值/null，
        // 会让详情页只出声不挂 VideoSurface 或停在「点击播放」，直到手动点剧集才出现画面。
        PlaybackSession.playEpisode(context, index, playbackResolver, onResult = { ok ->
            if (ok && PlaybackSession.siteKey == key && PlaybackSession.vodId == id) {
                playingUrl = PlaybackSession.url
            }
        })
    }

    // 会话播放地址/索引变化时同步小窗显示门控（currentUrl 非 Compose state，借助 currentIndex/error 触发）
    LaunchedEffect(PlaybackSession.currentIndex, PlaybackSession.error, PlaybackSession.siteKey, PlaybackSession.vodId) {
        if (PlaybackSession.siteKey == key && PlaybackSession.vodId == id) {
            playingUrl = PlaybackSession.url
        }
    }

    LaunchedEffect(state, key, id) {
        val info = (state as? DetailUiState.Content)?.info ?: return@LaunchedEffect
        if (autoStarted) return@LaunchedEffect
        autoStarted = true
        if (PlaybackSession.siteKey == key && PlaybackSession.vodId == id && PlaybackSession.player != null) {
            playingUrl = PlaybackSession.url
            return@LaunchedEffect
        }
        delay(150)
        val history = historyStore.find(key, id)
        val flag = history?.let { saved ->
            info.flags.firstOrNull { candidate ->
                candidate.episodes.any { it.url == saved.episodeUrl }
            }
        } ?: info.flags.firstOrNull()
        val episode = flag?.episodes?.firstOrNull { it.url == history?.episodeUrl }
            ?: flag?.episodes?.firstOrNull()
        if (flag != null && episode != null) {
            startPlayback(flag.name, episode.url)
        }
    }

    DetailScreen(
        state = state,
        onRetry = viewModel::retry,
        onBack = onBack,
        onPlay = { flagName, episodeUrl -> startPlayback(flagName, episodeUrl) },
        playingUrl = playingUrl,
        onExpandPlayer = onEnterFullscreen,
        previewTitle = previewTitle,
        previewPoster = previewPoster,
        playingEpisodeUrl = if (PlaybackSession.siteKey == key && PlaybackSession.vodId == id) {
            PlaybackSession.currentEpisode?.url
        } else {
            null
        },
        favorite = favorite,
        onToggleFavorite = {
            val info = (state as? DetailUiState.Content)?.info
            favoriteStore.toggle(
                key = key,
                id = id,
                siteName = "",
                title = info?.title.orEmpty(),
                posterUrl = info?.posterUrl,
            )
            favorite = !favorite
        },
    )
}
