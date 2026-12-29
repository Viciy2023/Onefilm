@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.onefilm.android.tv.compose.feature.search

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.widget.EditText
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosOpacity
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.bridge.SearchRank
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.component.AppDialogAction
import com.onefilm.android.tv.compose.design.component.PosterCard
import com.onefilm.android.tv.compose.design.component.TvTagButton
import com.onefilm.android.tv.compose.navigation.TvBrandRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource

private object SearchFocusState {
    var query: String? = null
    var cardKey: String? = null
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onSearch: (String) -> Unit,
    onRetry: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    history: List<String> = emptyList(),
    hot: List<String> = emptyList(),
    rankings: List<SearchRank> = emptyList(),
    suggestions: List<String> = emptyList(),
    initialQuery: String? = null,
    focusToken: Int = 0,
    onQueryChange: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery.orEmpty()) }
    var showRemote by remember { mutableStateOf(false) }
    val hasInitialQuery = !initialQuery.isNullOrBlank()
    // 原版判定：Idle 且无外部关键词才是搜索落地页。
    val landing = state is SearchUiState.Idle && !hasInitialQuery
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    // 手机推送触发搜索后，state 不再 Idle，自动收起远程搜索弹层。
    LaunchedEffect(state) {
        if (state !is SearchUiState.Idle) showRemote = false
    }

    if (landing) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            val keyboardFocus = remember { FocusRequester() }
            // 进入页面焦点直接落在面板的 A 键（原 TvKeyboard 内行为）。
            LaunchedEffect(Unit) {
                delay(80)
                runCatching { keyboardFocus.requestFocus() }
            }
            Row(
                Modifier.fillMaxSize()
                    .padding(start = 80.dp, end = 80.dp, top = 8.dp, bottom = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                // 左栏：搜索框 + 动作 + 常驻键盘
                Column(
                    Modifier.weight(0.46f).fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                        .padding(24.dp),
                ) {
                    // 输入框本身是原生 EditText（不弹输入法），面板键盘与它写同一个 query。
                    SearchField(query, onQueryChange = {
                        query = it
                        onQueryChange(it)
                    })
                    Spacer(Modifier.height(12.dp))
                    ActionRow(
                        onSearch = { if (query.isNotBlank()) onSearch(query) },
                        onRemote = { showRemote = true },
                        onClear = {
                            query = ""
                            onQueryChange("")
                        },
                        onDelete = {
                            if (query.isNotEmpty()) {
                                query = query.dropLast(1)
                                onQueryChange(query)
                            }
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    TvKeyboard(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        firstKeyFocus = keyboardFocus,
                        onKey = {
                            query += it
                            onQueryChange(query)
                        },
                    )
                }

                // 右栏：历史/热搜/榜单 → 输入后变匹配结果（不承载搜索结果页）
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                        .padding(24.dp),
                ) {
                    when {
                        query.isBlank() -> BrowseContent(
                            history = history,
                            hot = hot,
                            rankings = rankings,
                            onSearch = onSearch,
                            onClearHistory = onClearHistory,
                        )
                        else -> MatchContent(
                            query = query,
                            suggestions = suggestions,
                            onSearch = onSearch,
                        )
                    }
                }
            }
        }
    } else {
        // 独立搜索结果页：包 TvosTheme，按 1920 画布缩放；左栏 300 = 15.6%，与预览一致。
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Column(
                Modifier.fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp),
            ) {
                SearchResults(
                    state = state,
                    focusToken = focusToken,
                    onCardClick = onCardClick,
                    onRetry = onRetry,
                )
            }
        }
    }

    if (showRemote) {
        RemoteSearchDialog(onDismiss = { showRemote = false })
    }
}

/**
 * 远程搜索：显示 9978 网页搜索页（tab=1）的二维码，手机扫码输入关键词后
 * 通过 `/action?do=search` 推送，SearchRoute 订阅 ServerEvent 后直接发起搜索。
 */
@Composable
private fun RemoteSearchDialog(onDismiss: () -> Unit) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    val url = remember { runCatching { ComposeDependencies.settingsDataSource.searchPushUrl() }.getOrDefault("") }
    val qr by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, url) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            if (url.isBlank()) null else runCatching { ComposeDependencies.settingsDataSource.qrBitmap(url, 720) }.getOrNull()
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.24f)).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .width(760.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.panel.copy(alpha = TvosOpacity.alpha))
                        .border(1.dp, p.ring, RoundedCornerShape(20.dp))
                        .padding(horizontal = 32.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.search_remote),
                        style = TvosType.heading,
                        color = p.label,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.search_remote_hint),
                        style = TvosType.value,
                        color = p.label2,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(18.dp))
                    if (qr != null) {
                        Box(
                            Modifier
                                .size(300.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(14.dp),
                        ) {
                            Image(
                                bitmap = qr!!.asImageBitmap(),
                                contentDescription = stringResource(R.string.search_remote),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Text(
                            text = url.ifBlank { "-" },
                            style = TvosType.small,
                            color = p.label2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AppDialogAction(
                            label = stringResource(R.string.common_close),
                            primary = true,
                            autoFocus = true,
                            modifier = Modifier.width(220.dp),
                            onClick = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 搜索框：原生 EditText + `setShowSoftInputOnFocus(false)`。
 *
 * 这正是上游 TVBox（FongMi/TV）的做法——输入行是一个 EditText，由自绘面板通过
 * `getSelectionStart()` 在光标处插入字符。这里额外关掉软键盘：
 * 获得焦点不会弹出任何输入法，但光标、长按粘贴菜单、外接键盘 Ctrl+V 都仍然可用。
 * 面板每个键 → [query] 变化 → update 里 setText 并把光标放到末尾。
 */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    val p = LocalTvosPalette.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val latestQuery = rememberUpdatedState(query)
    val latestOnChange = rememberUpdatedState(onQueryChange)
    // 遥控器焦点（Compose 焦点）和 EditText 焦点是两套：只用 EditText 的 onFocusChange
    // 会出现「焦点移上去不高亮，按确认才亮」。两者任一成立就算聚焦。
    var composeFocused by remember { mutableStateOf(false) }
    var viewFocused by remember { mutableStateOf(false) }
    // 用普通 holder 存 EditText 引用：factory 在组合期间执行，不能在里面写 Snapshot 状态。
    val editTextHolder = remember { arrayOfNulls<EditText>(1) }
    val focused = composeFocused || viewFocused
    val fg = if (focused) p.focusFg else p.label
    // 聚焦时整块背景反色（白底），文字必须跟着变成反色前景，否则白底白字看不见。
    val textColor = fg
    val hintColor = if (focused) p.focusFg.copy(alpha = 0.55f) else p.label3
    val hint = stringResource(R.string.search_hint)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (focused) p.focus else p.sel),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (query.isBlank() && !focused) p.label3 else fg,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            AndroidView(
                factory = { ctx ->
                    EditText(ctx).apply {
                        // 关键：获得焦点也不弹系统输入法（Android 官方 API，21+）。
                        setShowSoftInputOnFocus(false)
                        isSingleLine = true
                        background = null
                        inputType = InputType.TYPE_CLASS_TEXT
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, 0, 0, 0)
                        includeFontPadding = false
                        // 按 Compose 画布密度换算成像素：画布 density=1.0 时 30sp=30px。
                        setTextSize(TypedValue.COMPLEX_UNIT_PX, 30f * density.density)
                        setHint(hint)
                        // 保存引用：Compose 焦点进来时要把它转成 View 焦点，否则只有按确认才高亮。
                        editTextHolder[0] = this
                        setOnFocusChangeListener { _, hasFocus -> viewFocused = hasFocus }
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                            override fun afterTextChanged(s: Editable?) {
                                val text = s?.toString().orEmpty()
                                // 程序调用 setText 同步面板输入时不回环。
                                if (text != latestQuery.value) latestOnChange.value(text)
                            }
                        })
                        // 上下键交还焦点系统，左右键留给光标（与行内输入框一致）。
                        setOnKeyListener { _, keyCode, event ->
                            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                            when (keyCode) {
                                KeyEvent.KEYCODE_DPAD_UP -> {
                                    scope.launch { focusManager.moveFocus(FocusDirection.Up) }
                                    true
                                }
                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                    scope.launch { focusManager.moveFocus(FocusDirection.Down) }
                                    true
                                }
                                else -> false
                            }
                        }
                    }
                },
                update = { view ->
                    view.setTextColor(textColor.toArgb())
                    view.setHintTextColor(hintColor.toArgb())
                    val text = query
                    if (view.text.toString() != text) {
                        view.setText(text)
                        view.setSelection(text.length)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    // 焦点必须由 Compose 节点承载，遥控器才走得到这一格；
                    // EditText 的焦点只在按确认键时再转入（拿光标/粘贴菜单）。
                    // 之前焦点一进来就 requestFocus，导致方向遍历把这一格跳过了。
                    .onFocusChanged { state -> composeFocused = state.isFocused }
                    .clickable { editTextHolder[0]?.requestFocus() }
                    .focusable(),
            )
        }
    }
}

@Composable
private fun ActionRow(
    onSearch: () -> Unit,
    onRemote: () -> Unit,
    onClear: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TvActionButton(stringResource(R.string.search_action), Modifier.weight(1f), true, onSearch)
        TvActionButton(stringResource(R.string.search_remote), Modifier.weight(1f), false, onRemote)
        TvActionButton(stringResource(R.string.search_clear), Modifier.weight(1f), false, onClear)
        TvActionButton(stringResource(R.string.search_delete), Modifier.weight(1f), false, onDelete)
    }
}

@Composable
private fun TvActionButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.height(56.dp).tvKeyClick(onClick),
        shape = RoundedCornerShape(12.dp),
        baseColor = if (primary) p.focus else p.sel,
        baseForeground = if (primary) p.focusFg else p.label,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 28.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = LocalContentColor.current,
            maxLines = 1,
        )
    }
}

@Composable
private fun TvKeyboard(
    modifier: Modifier = Modifier,
    firstKeyFocus: FocusRequester,
    onKey: (String) -> Unit,
) {
    val keys = ('A'..'Z').map { it.toString() } + (0..9).map { it.toString() }
    // 正方形按键：按可用宽/高取最小值，整块键盘居中，不再拉成一条条长条。
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxHeight()) {
        val gap = 12.dp
        val columns = 6
        val rows = (keys.size + columns - 1) / columns
        val byWidth = (maxWidth - gap * (columns - 1)) / columns
        val byHeight = (maxHeight - gap * (rows - 1)) / rows
        val keySize = if (byWidth < byHeight) byWidth else byHeight
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            keys.chunked(columns).forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEachIndexed { colIndex, key ->
                        val keyModifier = Modifier.size(keySize).then(
                            if (rowIndex == 0 && colIndex == 0) {
                                Modifier.focusRequester(firstKeyFocus)
                            } else {
                                Modifier
                            },
                        )
                        TvKey(key, keyModifier) { onKey(key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvKey(key: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.tvKeyClick(onClick),
        shape = RoundedCornerShape(12.dp),
        baseColor = p.sel,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = key,
            fontSize = 30.sp,
            color = LocalContentColor.current,
        )
    }
}

@Composable
private fun BrowseContent(
    history: List<String>,
    hot: List<String>,
    rankings: List<SearchRank>,
    onSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var historyExpanded by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        SectionGroup(
            title = stringResource(R.string.search_history),
            // 默认只显示最近 15 条，点「更多」展开全部（用户 2026-12-08）。
            words = if (historyExpanded) history else history.take(15),
            onSearch = onSearch,
            action = if (history.isNotEmpty()) stringResource(R.string.search_clear) else null,
            onAction = onClearHistory,
            action2 = when {
                historyExpanded -> "收起"
                history.size > 15 -> "更多"
                else -> null
            },
            onAction2 = { historyExpanded = !historyExpanded },
            emptyText = stringResource(R.string.search_history_empty),
        )
        SectionGroup(
            title = stringResource(R.string.search_hot),
            words = hot.take(30),
            onSearch = onSearch,
            hint = stringResource(R.string.search_source_updated),
        )
        rankings.forEach { rank ->
            SectionGroup(
                title = rank.title,
                words = rank.words.take(30),
                onSearch = onSearch,
            )
        }
    }
}

@Composable
private fun SectionGroup(
    title: String,
    words: List<String>,
    onSearch: (String) -> Unit,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    action2: String? = null,
    onAction2: (() -> Unit)? = null,
    hint: String? = null,
    emptyText: String? = null,
) {
    val p = LocalTvosPalette.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.label,
            )
            if (hint != null) {
                Spacer(Modifier.width(12.dp))
                Text(hint, fontSize = 25.sp, color = p.label2)
            }
            Spacer(Modifier.weight(1f))
            if (action2 != null && onAction2 != null) {
                TvosFocusable(
                    modifier = Modifier.height(44.dp).tvKeyClick(onAction2),
                    shape = RoundedCornerShape(10.dp),
                    onClick = onAction2,
                ) {
                    Text(
                        text = action2,
                        fontSize = 28.sp,
                        color = LocalContentColor.current,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            if (action != null && onAction != null) {
                TvosFocusable(
                    modifier = Modifier.height(44.dp).tvKeyClick(onAction),
                    shape = RoundedCornerShape(10.dp),
                    onClick = onAction,
                ) {
                    Text(
                        text = action,
                        fontSize = 28.sp,
                        color = LocalContentColor.current,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (words.isEmpty()) {
            if (emptyText != null) {
                Text(emptyText, fontSize = 28.sp, color = p.label2)
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                words.forEach { word ->
                    WordChip(word, onSearch)
                }
            }
        }
    }
}

@Composable
private fun WordChip(text: String, onSearch: (String) -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.height(56.dp).tvKeyClick { onSearch(text) },
        shape = RoundedCornerShape(12.dp),
        baseColor = p.sel,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = { onSearch(text) },
    ) {
        Text(
            text = text,
            fontSize = 28.sp,
            color = LocalContentColor.current,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}

@Composable
private fun MatchContent(
    query: String,
    suggestions: List<String>,
    onSearch: (String) -> Unit,
) {
    val p = LocalTvosPalette.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.search_match_result),
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.label,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = query,
                fontSize = 28.sp,
                color = p.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (suggestions.isEmpty()) {
            Text(
                text = stringResource(R.string.search_matching),
                fontSize = 28.sp,
                color = p.label2,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                suggestions.take(40).forEach { word ->
                    WordChip(word, onSearch)
                }
            }
        }
    }
}

/** 短焦点块的 D-pad 中心键显式处理，避免 OK 落到别的节点。 */
private fun Modifier.tvKeyClick(onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.key == Key.DirectionCenter || event.key == Key.Enter) {
        // 只在这里触发一次；KeyUp 也必须消费。Compose 1.6.8（LITE）的 clickable
        // 收到 KeyUp 就触发 onClick、不检查自己有没有收到 KeyDown，KeyDown 被这里
        // 吃掉后放行 KeyUp 会再触发一次（按一次输入两个字符）。1.12（TV）无此问题，
        // 两端一致：KeyDown 执行，KeyUp 只消费。
        if (event.type == KeyEventType.KeyDown) onClick()
        true
    } else {
        false
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    focusToken: Int = 0,
    onCardClick: (MediaCard) -> Unit,
    onRetry: () -> Unit = {},
) {
    val content = state as? SearchUiState.Content
    val items = content?.items.orEmpty()
    val sites = remember(content?.keyword, items.size) {
        items.map { it.siteName?.takeIf { name -> name.isNotBlank() } ?: it.key }
            .filter { it.isNotBlank() }
            .distinct()
    }
    var selectedSite by remember(content?.keyword) { mutableStateOf<String?>(null) }
    val visibleItems = if (selectedSite == null) items else items.filter {
        (it.siteName?.takeIf { name -> name.isNotBlank() } ?: it.key) == selectedSite
    }
    val cardFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var restoreComplete by remember(focusToken) { mutableStateOf(false) }
    var autoFocusedKeyword by remember { mutableStateOf<String?>(null) }
    val restoringCard = !restoreComplete &&
        SearchFocusState.cardKey != null &&
        SearchFocusState.query == content?.keyword
    LaunchedEffect(focusToken, content?.keyword, visibleItems.size, selectedSite) {
        if (SearchFocusState.query != content?.keyword) {
            SearchFocusState.cardKey = null
        }
        val target = SearchFocusState.cardKey
        if (target != null && SearchFocusState.query == content?.keyword) {
            // 返回详情回原卡片：仅立即一次 + 100ms 兜底一次（原连拽 8 次达 480ms 会把刚移动的焦点反复拽回）
            runCatching { cardFocusRequesters[target]?.requestFocus() }
            delay(100)
            runCatching { cardFocusRequesters[target]?.requestFocus() }
            restoreComplete = true
        } else {
            restoreComplete = true
            // 新关键词的首批结果到达后，把初始焦点从左侧站点栏移到第一张卡片。
            // 只在关键词变化时执行一次，切换站点筛选不会反复抢焦点。
            val keyword = content?.keyword
            if (keyword != null && visibleItems.isNotEmpty() && autoFocusedKeyword != keyword) {
                autoFocusedKeyword = keyword
                delay(120)
                val firstKey = "${visibleItems.first().key}:${visibleItems.first().id}"
                runCatching { cardFocusRequesters[firstKey]?.requestFocus() }
            }
        }
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            Modifier
                .width(320.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_source),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = content?.let { "${it.completed}/${it.total}" } ?: "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 25.sp,
                )
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SiteButton(
                    text = stringResource(R.string.search_show_all),
                    selected = selectedSite == null,
                    focusEnabled = !restoringCard,
                    onClick = { selectedSite = null },
                )
                sites.forEach { site ->
                    SiteButton(
                        text = site,
                        selected = selectedSite == site,
                        focusEnabled = !restoringCard,
                        onClick = { selectedSite = site },
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (state) {
                SearchUiState.Idle, SearchUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { com.onefilm.android.tv.compose.design.component.AppLoadingState() }
                is SearchUiState.Empty -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.search_no_result, state.keyword),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.search_empty_hint),
                        fontSize = 28.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is SearchUiState.Error -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.search_error),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        state.message.ifBlank { stringResource(R.string.search_load_failed) },
                        fontSize = 28.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    TvosActionButton(text = stringResource(R.string.detail_retry), onClick = onRetry)
                }
                is SearchUiState.Content -> LazyVerticalGrid(
                    columns = GridCells.Fixed(if (PosterStyleController.horizontal) 4 else 5),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (PosterStyleController.horizontal) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (PosterStyleController.horizontal) 12.dp else 22.dp),
                ) {
                    itemsIndexed(
                        items = visibleItems,
                        key = { index, card -> "${card.key}:${card.id}:$index" },
                    ) { _, card ->
                        val cardKey = "${card.key}:${card.id}"
                        val requester = cardFocusRequesters.getOrPut(cardKey) { FocusRequester() }
                        PosterCard(
                            title = card.title,
                            posterUrl = card.posterUrl,
                            landscapeUrl = card.landscapeUrl,
                            subtitle = card.subtitle,
                            modifier = Modifier.fillMaxWidth().focusRequester(requester),
                            sourceLabel = card.siteName?.takeIf { it.isNotBlank() } ?: card.key,
                            onClick = {
                                SearchFocusState.query = content?.keyword
                                SearchFocusState.cardKey = cardKey
                                onCardClick(card)
                            },
                            titleSize = 26.sp,
                            subtitleSize = 22.sp,
                            sourceSize = 20.sp,
                            focusScale = 1.06f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteButton(
    text: String,
    selected: Boolean,
    focusEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    // 与「首页数据源」弹窗同一套样式：p.sel 浅底卡片、无分隔线、无复选框。
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.fillMaxWidth(),
        focusable = focusEnabled,
        selected = selected,
        shape = RoundedCornerShape(10.dp),
        focusScale = 1.02f,
        baseColor = p.sel,
        contentDescription = text,
        onClick = onClick,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = LocalContentColor.current,
                fontSize = 28.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Text(
                    text = "✓",
                    color = LocalContentColor.current.copy(alpha = 0.65f),
                    fontSize = 25.sp,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}
