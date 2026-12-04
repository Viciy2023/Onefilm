package com.onefilm.android.tv.compose.feature.detail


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
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.onefilm.android.tv.compose.design.component.AppLogoLoading
import com.onefilm.android.tv.compose.design.component.RemoteImage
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
        )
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
) {
    var selectedFlagIndex by remember(info.title) { mutableIntStateOf(0) }
    var manualFlagSelection by remember(info.title) { mutableStateOf(false) }
    var reversed by remember(info.title) { mutableStateOf(false) }
    var inlineReady by remember(info.title) { mutableStateOf(false) }
    val firstActionFocus = remember { FocusRequester() }
    LaunchedEffect(info.title) {
        delay(120)
        runCatching { firstActionFocus.requestFocus() }
    }
    LaunchedEffect(playingUrl, info.title) {
        inlineReady = false
        if (playingUrl != null) {
            delay(250)
            inlineReady = true
        }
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

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().weight(1.15f),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                Modifier
                    .weight(0.40f)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black),
            ) {
                if (loading) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLogoLoading(size = 48.dp)
                    }
                } else if (errorMessage != null) {
                    Column(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(errorMessage, color = Color.White, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRetry) { Text(stringResource(R.string.detail_retry)) }
                    }
                } else if (playingUrl != null) {
                    if (inlineReady) {
                        // 详情页内嵌播放同样可能长时间观看，播放/缓冲期间保持屏幕常亮
                        KeepScreenOn(PlaybackSession.isPlaying || PlaybackSession.isBuffering)
                        InlinePlayer(onExpand = onExpandPlayer, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                            AppLogoLoading(size = 64.dp)
                        }
                    }
                } else {
                    val heroUrl = hdSlide(info.landscapeUrl?.takeIf { it.isNotBlank() } ?: info.posterUrl)
                    if (!heroUrl.isNullOrBlank()) {
                        RemoteImage(
                            rawUrl = heroUrl,
                            contentDescription = info.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0xAA000000)))),
                    )
                    Text(
                        text = stringResource(R.string.detail_click_play),
                        color = Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clickable {
                                onPlay(selectedFlag?.name, episodes.firstOrNull()?.url)
                            },
                    )
                }
            }

            Column(Modifier.weight(0.60f).fillMaxHeight()) {
                Text(
                    text = info.title.ifBlank { stringResource(R.string.detail_unnamed) },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    if (!info.sourceName.isNullOrBlank()) add(stringResource(R.string.detail_source, info.sourceName))
                    if (!info.year.isNullOrBlank()) add(stringResource(R.string.detail_year, info.year))
                    if (!info.area.isNullOrBlank()) add(stringResource(R.string.detail_area, info.area))
                    if (!info.remarks.isNullOrBlank()) add(info.remarks.orEmpty())
                }.joinToString("    ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    info.actor?.let {
                        Text(stringResource(R.string.detail_actor, it), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    info.director?.let {
                        Text(stringResource(R.string.detail_director, it), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val address = selectedFlag?.episodes?.firstOrNull()?.url ?: info.playUrl
                    if (!address.isNullOrBlank()) {
                        Text(
                            stringResource(R.string.detail_play_url, address),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    info.description?.let {
                        Text(
                            stringResource(R.string.detail_content, it),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailAction(
                        label = if (reversed) stringResource(R.string.detail_asc_order) else stringResource(R.string.detail_desc_order),
                        modifier = Modifier.focusRequester(firstActionFocus),
                    ) {
                        reversed = !reversed
                    }
                    DetailAction(
                        label = if (favorite) stringResource(R.string.detail_favorited) else stringResource(R.string.detail_add_favorite),
                        active = favorite,
                        onClick = onToggleFavorite,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.detail_lines), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(52.dp))
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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

@Composable
private fun DetailAction(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .height(32.dp)
            .clip(shape)
            .background(
                if (focused) {
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    )
                },
            )
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (focused) MaterialTheme.colorScheme.background
            else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DetailLineChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Text(
        text = label,
        color = when {
            focused -> MaterialTheme.colorScheme.background
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    focused -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                    selected -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        ),
                    )
                    else -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    )
                },
            )
            .border(
                if (focused || selected) 2.dp else 1.dp,
                when {
                    focused -> MaterialTheme.colorScheme.primary
                    selected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun EpisodeButton(
    label: String,
    playing: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(shape)
            .background(
                when {
                    focused -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                    playing -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        ),
                    )
                    else -> Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ),
                    )
                },
            )
            .border(
                when {
                    focused -> 2.dp
                    playing -> 2.dp
                    else -> 1.dp
                },
                when {
                    focused -> MaterialTheme.colorScheme.primary
                    playing -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                },
                shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                focused -> MaterialTheme.colorScheme.background
                playing -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontSize = 13.sp,
            fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 详情页头图优先横版；豆瓣 /view/photo/m/ 升级为 /view/photo/l/ 高清。 */
private fun hdSlide(url: String?): String? =
    url?.replace("/view/photo/m/", "/view/photo/l/")
