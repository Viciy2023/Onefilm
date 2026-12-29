package com.onefilm.android.tv.compose.feature.netdisk

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.NetdiskDataSource
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.bridge.NetdiskEntry
import com.onefilm.android.tv.compose.bridge.NetdiskPlayback
import com.onefilm.android.tv.compose.bridge.NetdiskSort
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosFolderPicker
import com.onefilm.android.tv.compose.design.tvos.TvosTextEditDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* ---------------------------------------------------------------------------
 * 规格来源：`.shots/preview/netdisk-tv-tvos.html` 与 docs/tvos/2026-12-05-netdisk-tvos.md。
 * 尺寸按 1920×1080 设计稿的 px 直接作为 dp；页面包在 TvosTheme 里由它统一等比缩放。
 * ------------------------------------------------------------------------- */

private val SafeH = 80.dp
private val SafeV = 56.dp

private val SpaceRowHeight = 104.dp
private val SpaceTileSize = 64.dp
private val SpaceMoreSize = 52.dp

private val FileRowHeight = 82.dp
private val FileIconWidth = 34.dp
private val FileDateWidth = 190.dp
private val FileTypeWidth = 96.dp
private val FileSizeWidth = 112.dp

private val FormRowHeight = 64.dp
private val FormLabelWidth = 168.dp
private val FormButtonWidth = 232.dp

private val MenuWidth = 400.dp

@Composable
fun NetdiskScreen(
    dataSource: NetdiskDataSource,
    /** 从设置「打开」进入时直接展开该空间。 */
    initialDriveId: Int? = null,
    /** 空间列表再按返回：回到首页（由宿主接线）。 */
    onBackToHome: () -> Unit = {},
    /** 目录连播回调（可选）：带出当前目录列表，供宿主建立原生多集队列。 */
    onPlayQueue: ((NetdiskPlayback, NetdiskEntry, List<NetdiskEntry>, NetdiskDrive?) -> Unit)? = null,
    onPlay: (NetdiskPlayback, NetdiskEntry) -> Unit,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        Box(Modifier.fillMaxSize()) {
            NetdiskContent(
                dataSource = dataSource,
                initialDriveId = initialDriveId,
                onBackToHome = onBackToHome,
                onPlayQueue = onPlayQueue,
                onPlay = onPlay,
            )
        }
    }
}

@Composable
private fun NetdiskContent(
    dataSource: NetdiskDataSource,
    initialDriveId: Int?,
    onBackToHome: () -> Unit,
    onPlayQueue: ((NetdiskPlayback, NetdiskEntry, List<NetdiskEntry>, NetdiskDrive?) -> Unit)?,
    onPlay: (NetdiskPlayback, NetdiskEntry) -> Unit,
) {
    val p = LocalTvosPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var drives by remember { mutableStateOf(dataSource.listDrives()) }
    var currentDrive by remember {
        mutableStateOf(initialDriveId?.let { id -> drives.firstOrNull { it.id == id } })
    }
    var currentPath by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<NetdiskEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var loadingMore by remember { mutableStateOf(false) }

    var sortKey by remember { mutableIntStateOf(dataSource.sortKey()) }
    var sortAscending by remember { mutableStateOf(dataSource.sortAscending()) }

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<NetdiskDrive?>(null) }
    var menuDrive by remember { mutableStateOf<NetdiskDrive?>(null) }
    var pendingDelete by remember { mutableStateOf<NetdiskDrive?>(null) }

    val shown = remember(entries, sortKey, sortAscending) {
        NetdiskSort.sorted(entries, sortKey, sortAscending)
    }

    val drive = currentDrive
    LaunchedEffect(initialDriveId) {
        if (initialDriveId != null) {
            val match = dataSource.listDrives().firstOrNull { it.id == initialDriveId }
            if (match != null) {
                currentDrive = match
                currentPath = ""
                error = null
            }
        }
    }
    LaunchedEffect(drive?.id, currentPath) {
        val d = drive ?: return@LaunchedEffect
        page = 1
        loading = true
        error = null
        runCatching { dataSource.listEntries(d, currentPath, 1) }
            .onSuccess { entries = it }
            .onFailure { error = it.message ?: context.getString(R.string.netdisk_read_failed) }
        loading = false
    }

    fun back() {
        when {
            adding -> adding = false
            editing != null -> editing = null
            drive == null -> onBackToHome()
            currentPath.isBlank() -> {
                currentDrive = null
                error = null
            }
            else -> {
                // 本地目录是 file:// 绝对路径，不能一路退到 /storage；到达空间根就回空间列表。
                val root = runCatching {
                    if (drive.type == 0) JSONObject(drive.configJson).optString("uri").trimEnd('/') else ""
                }.getOrDefault("")
                val current = currentPath.trimEnd('/')
                when {
                    root.isNotBlank() && (current == root || current == "file://$root") -> {
                        currentDrive = null
                    }
                    else -> {
                        val parent = currentPath.trimEnd('/').substringBeforeLast('/', "")
                        currentPath = if (parent == "file:" || parent == "file://") "" else parent
                    }
                }
                error = null
            }
        }
    }

    // TV/LITE 局部返回逐级消费：表单/目录/空间层级未退到空间列表前不冒泡给宿主直接回首页
    com.onefilm.android.tv.compose.host.RegisterBackIntercept(enabled = true) {
        when {
            adding -> { adding = false; true }
            editing != null -> { editing = null; true }
            currentDrive != null -> { back(); true }
            else -> false
        }
    }

    val inForm = adding || editing != null

    val spaceEntryFocus = remember { FocusRequester() }
    LaunchedEffect(inForm, drives.size) {
        // 进入页面 / 表单关闭后把焦点放回空间列表（第一条空间或「添加网盘」），
        // 否则焦点会落回顶栏的三条杠，遥控器选不中卡片。
        if (!inForm) {
            delay(150)
            runCatching { spaceEntryFocus.requestFocus() }
        }
    }

    // 页面内有返回目标时先走页面层级：表单 → 空间列表；目录 → 上一级 → 空间列表。
    // 空间列表根部不拦截（返回 false），交给宿主（回到首页）。统一由宿主 BackIntercept 分发避免被外层截胡。
    com.onefilm.android.tv.compose.host.RegisterBackIntercept(enabled = true) {
        if (inForm || currentDrive != null) {
            back()
            true
        } else {
            false
        }
    }

    Column(Modifier.fillMaxSize().padding(start = SafeH, end = SafeH, top = 8.dp, bottom = SafeV)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BackChip(onClick = { back() })
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = when {
                        inForm -> if (adding) {
                            stringResource(R.string.netdisk_add)
                        } else {
                            stringResource(R.string.netdisk_edit_title)
                        }
                        drive == null -> stringResource(R.string.netdisk_title)
                        else -> drive.name.ifBlank { typeLabel(drive.type) }
                    },
                    fontSize = 30.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    color = p.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        inForm -> stringResource(R.string.netdisk_form_hint)
                        drive == null -> stringResource(R.string.netdisk_space_count, drives.size)
                        else -> stringResource(
                            R.string.netdisk_path_count,
                            currentPath.removePrefix("file://").ifBlank { stringResource(R.string.netdisk_root) },
                            shown.size,
                        )
                    },
                    fontSize = 30.sp,
                    lineHeight = 30.sp,
                    color = p.label2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(26.dp))

        error?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                fontSize = 28.sp,
                color = p.red,
                modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
            )
        }

        when {
            inForm -> DriveForm(
                drive = editing,
                onCancel = { adding = false; editing = null },
                onSave = { saved ->
                    runCatching { dataSource.saveDrive(saved) }
                    drives = dataSource.listDrives()
                    adding = false
                    editing = null
                },
            )

            drive == null -> SpaceList(
                drives = drives,
                menuDriveId = menuDrive?.id,
                onOpen = { item ->
                    menuDrive = null
                    currentDrive = item
                    currentPath = ""
                    error = null
                },
                onAction = { menuDrive = it },
                onDismissMenu = { menuDrive = null },
                onMenuEdit = { item ->
                    menuDrive = null
                    editing = item
                },
                onMenuDelete = { item ->
                    menuDrive = null
                    pendingDelete = item
                },
                onAdd = { adding = true },
                firstFocus = spaceEntryFocus,
            )

            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.settings_loading), fontSize = 30.sp, color = p.label2)
            }

            shown.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.netdisk_empty_dir), fontSize = 30.sp, color = p.label2)
            }

            else -> FileList(
                shown = shown,
                sortKey = sortKey,
                sortAscending = sortAscending,
                onSort = { key ->
                    sortKey = key
                    dataSource.setSortKey(key)
                    sortAscending = true
                    dataSource.setSortAscending(true)
                },
                onToggleOrder = {
                    sortAscending = !sortAscending
                    dataSource.setSortAscending(sortAscending)
                },
                onEntry = { entry ->
                    if (entry.isDirectory) {
                        currentPath = entry.path
                        error = null
                    } else {
                        loading = true
                        error = null
                        scope.launch {
                            runCatching { dataSource.resolve(drive, entry) }
                                .onSuccess {
                                    if (onPlayQueue != null) onPlayQueue(it, entry, shown, drive)
                                    else onPlay(it, entry)
                                }
                                .onFailure { error = it.message ?: context.getString(R.string.netdisk_parse_failed) }
                            loading = false
                        }
                    }
                },
                loadMoreVisible = drive.type == 2 && entries.size >= 100,
                loadingMore = loadingMore,
                onLoadMore = {
                    if (!loadingMore) {
                        loadingMore = true
                        scope.launch {
                            runCatching { dataSource.listEntries(drive, currentPath, page + 1) }
                                .onSuccess {
                                    entries = entries + it
                                    page += 1
                                }
                                .onFailure { error = it.message ?: context.getString(R.string.netdisk_load_more_failed) }
                            loadingMore = false
                        }
                    }
                },
            )
        }
    }

    val del = pendingDelete
    if (del != null) {
        val name = del.name.ifBlank { typeLabel(del.type) }
        TvosConfirmDialog(
            title = stringResource(R.string.netdisk_delete_title, name),
            message = stringResource(R.string.netdisk_delete_message, typeLabel(del.type)),
            confirmLabel = stringResource(R.string.common_delete),
            confirmStyle = TvosButtonStyle.Danger,
            onConfirm = {
                pendingDelete = null
                runCatching { dataSource.deleteDrive(del.id) }
                drives = dataSource.listDrives()
                if (currentDrive?.id == del.id) currentDrive = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/* ----------------------------- 顶栏 ----------------------------- */

@Composable
private fun BackChip(onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(14.dp),
        baseColor = p.card,
        focusScale = 1.05f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Icon(
            imageVector = Icons.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
            tint = LocalContentColor.current,
            modifier = Modifier.size(26.dp),
        )
    }
}

/* --------------------------- 空间列表 --------------------------- */

@Composable
private fun SpaceList(
    drives: List<NetdiskDrive>,
    menuDriveId: Int?,
    onOpen: (NetdiskDrive) -> Unit,
    onAction: (NetdiskDrive) -> Unit,
    onDismissMenu: () -> Unit,
    onMenuEdit: (NetdiskDrive) -> Unit,
    onMenuDelete: (NetdiskDrive) -> Unit,
    onAdd: () -> Unit,
    firstFocus: FocusRequester,
) {
    val p = LocalTvosPalette.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(
            text = stringResource(R.string.netdisk_group_space),
            fontSize = 28.sp,
            color = p.label2,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha)),
        ) {
            if (drives.isEmpty()) {
                EmptySpaceRow()
                RowSeparator()
            } else {
                drives.forEachIndexed { index, item ->
                    if (index > 0) RowSeparator()
                    SpaceRow(
                        drive = item,
                        menuOpen = menuDriveId == item.id,
                        onOpen = { onOpen(item) },
                        onAction = { onAction(item) },
                        onMenuDismiss = onDismissMenu,
                        onMenuEdit = { onMenuEdit(item) },
                        onMenuDelete = { onMenuDelete(item) },
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
                RowSeparator()
            }
            AddSpaceRow(
                onAdd = onAdd,
                modifier = if (drives.isEmpty()) Modifier.focusRequester(firstFocus) else Modifier,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.netdisk_list_hint),
            fontSize = 28.sp,
            lineHeight = 30.sp,
            color = p.label2,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun RowSeparator() {
    val p = LocalTvosPalette.current
    Box(
        Modifier
            .padding(start = 24.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(p.sep),
    )
}

@Composable
private fun SpaceRow(
    drive: NetdiskDrive,
    menuOpen: Boolean,
    onOpen: () -> Unit,
    onAction: () -> Unit,
    onMenuDismiss: () -> Unit,
    onMenuEdit: () -> Unit,
    onMenuDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val address = remember(drive.configJson) { addressOf(drive) }
    TvosFocusable(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        focusScale = 1.02f,
        onClick = onOpen,
    ) { focused ->
        val fg = if (focused) p.focusFg else p.label
        val fg2 = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label2
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = SpaceRowHeight)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(
                Modifier
                    .size(SpaceTileSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (focused) p.focusFg.copy(alpha = 0.07f) else p.icoBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = driveIcon(drive.type),
                    contentDescription = null,
                    tint = if (focused) p.focusFg else p.icoFg,
                    modifier = Modifier.size(32.dp),
                )
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = drive.name.ifBlank { stringResource(R.string.netdisk_unnamed) },
                    fontSize = 28.sp,
                    lineHeight = 30.sp,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "${typeLabel(drive.type)} · ${address.ifBlank { "—" }}",
                    fontSize = 20.sp,
                    lineHeight = 30.sp,
                    color = fg2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(p.green),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.netdisk_status_configured),
                    fontSize = 20.sp,
                    lineHeight = 30.sp,
                    color = fg2,
                    maxLines = 1,
                )
            }
            SpaceMoreButton(rowFocused = focused, onClick = onAction)
            if (menuOpen) {
                DriveMenu(
                    onOpen = onOpen,
                    onEdit = onMenuEdit,
                    onDelete = onMenuDelete,
                    onDismiss = onMenuDismiss,
                )
            }
        }
    }
}

@Composable
private fun SpaceMoreButton(rowFocused: Boolean, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.size(SpaceMoreSize),
        shape = CircleShape,
        baseColor = if (rowFocused) p.focusFg.copy(alpha = 0.08f) else p.sel,
        baseForeground = if (rowFocused) p.focusFg else p.label2,
        focusScale = 1.1f,
        contentAlignment = Alignment.Center,
        contentDescription = stringResource(R.string.netdisk_more_actions),
        onClick = onClick,
    ) {
        Icon(
            imageVector = Icons.Outlined.MoreHoriz,
            contentDescription = null,
            tint = LocalContentColor.current,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun EmptySpaceRow() {
    val p = LocalTvosPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = SpaceRowHeight)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Box(
            Modifier
                .size(SpaceTileSize)
                .clip(RoundedCornerShape(16.dp))
                .background(p.icoBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = null, tint = p.icoFg, modifier = Modifier.size(32.dp))
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.netdisk_empty_title),
                fontSize = 28.sp,
                color = p.label,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.netdisk_empty_hint),
                fontSize = 20.sp,
                color = p.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AddSpaceRow(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        focusScale = 1.02f,
        onClick = onAdd,
    ) { focused ->
        val fg = if (focused) p.focusFg else p.label
        val fg2 = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label2
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = SpaceRowHeight)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(
                Modifier
                    .size(SpaceTileSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (focused) p.focusFg.copy(alpha = 0.07f) else p.icoBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (focused) p.focusFg else p.icoFg,
                    modifier = Modifier.size(32.dp),
                )
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.netdisk_add),
                    fontSize = 28.sp,
                    color = fg,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.netdisk_add_types),
                    fontSize = 20.sp,
                    color = fg2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label3,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/* ----------------------------- 空间菜单 ----------------------------- */

@Composable
private fun DriveMenu(
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val first = remember { FocusRequester() }
    val offsetY = with(LocalDensity.current) { (SpaceRowHeight + 8.dp).roundToPx() }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { first.requestFocus() }
    }
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        val dark = when (com.onefilm.android.tv.compose.design.ThemeController.mode) {
            0 -> false
            1 -> true
            else -> androidx.compose.foundation.isSystemInDarkTheme()
        }
        // Popup 是独立窗口：重新进画布，否则菜单会按手机原生密度渲染成大字。
        com.onefilm.android.tv.compose.design.tvos.TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        Column(
            Modifier
                .width(MenuWidth)
                .clip(RoundedCornerShape(18.dp))
                .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                .border(1.dp, p.sep, RoundedCornerShape(18.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MenuItem(
                label = stringResource(R.string.netdisk_open),
                danger = false,
                modifier = Modifier.focusRequester(first),
                onClick = onOpen,
            )
            MenuItem(
                label = stringResource(R.string.netdisk_edit),
                danger = false,
                onClick = onEdit,
            )
            MenuItem(
                label = stringResource(R.string.netdisk_delete_action),
                danger = true,
                onClick = onDelete,
            )
        }
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    danger: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        baseColor = Color.Transparent,
        baseForeground = if (danger) p.red else p.label,
        focusBackground = if (danger) p.red else null,
        focusForeground = if (danger) Color.White else null,
        focusScale = 1f,
        contentAlignment = Alignment.CenterStart,
        onClick = onClick,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 24.sp, color = LocalContentColor.current)
        }
    }
}

/* ----------------------------- 文件列表 ----------------------------- */

@Composable
private fun FileList(
    shown: List<NetdiskEntry>,
    sortKey: Int,
    sortAscending: Boolean,
    onSort: (Int) -> Unit,
    onToggleOrder: () -> Unit,
    onEntry: (NetdiskEntry) -> Unit,
    loadMoreVisible: Boolean,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val headName = remember { FocusRequester() }
    val headDate = remember { FocusRequester() }
    val headType = remember { FocusRequester() }
    val headSize = remember { FocusRequester() }
    val firstRow = remember { FocusRequester() }
    val heads = remember { listOf(headName, headDate, headType, headSize) }
    var lastHead by remember { mutableIntStateOf(0) }

    // D-pad：列头 ↔ 文件列表；进入页面时焦点落在第一行，空目录落在「名称」列头。
    LaunchedEffect(Unit) {
        delay(150)
        runCatching {
            if (shown.isNotEmpty()) firstRow.requestFocus() else headName.requestFocus()
        }
    }
    val downToRow = if (shown.isNotEmpty()) {
        Modifier.focusProperties { down = firstRow }
    } else {
        Modifier
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SortHeader(
                label = stringResource(R.string.netdisk_sort_name),
                active = sortKey == 0,
                ascending = sortAscending,
                modifier = Modifier.weight(1f).padding(start = 44.dp),
                alignStart = true,
                focusModifier = Modifier.focusRequester(headName).then(downToRow),
                onFocused = { lastHead = 0 },
                onClick = { if (sortKey == 0) onToggleOrder() else onSort(0) },
            )
            SortHeader(
                label = stringResource(R.string.netdisk_sort_date),
                active = sortKey == 1,
                ascending = sortAscending,
                modifier = Modifier.width(FileDateWidth),
                focusModifier = Modifier.focusRequester(headDate).then(downToRow),
                onFocused = { lastHead = 1 },
                onClick = { if (sortKey == 1) onToggleOrder() else onSort(1) },
            )
            SortHeader(
                label = stringResource(R.string.netdisk_sort_type),
                active = sortKey == 2,
                ascending = sortAscending,
                modifier = Modifier.width(FileTypeWidth),
                focusModifier = Modifier.focusRequester(headType).then(downToRow),
                onFocused = { lastHead = 2 },
                onClick = { if (sortKey == 2) onToggleOrder() else onSort(2) },
            )
            SortHeader(
                label = stringResource(R.string.netdisk_sort_size),
                active = sortKey == 3,
                ascending = sortAscending,
                modifier = Modifier.width(FileSizeWidth),
                alignEnd = true,
                focusModifier = Modifier.focusRequester(headSize).then(downToRow),
                onFocused = { lastHead = 3 },
                onClick = { if (sortKey == 3) onToggleOrder() else onSort(3) },
            )
        }
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha)),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(0.dp),
            ) {
                itemsIndexed(
                    items = shown,
                    key = { _, entry -> "${entry.path}:${entry.name}" },
                ) { index, entry ->
                    FileRow(
                        entry = entry,
                        modifier = if (index == 0) {
                            Modifier
                                .focusRequester(firstRow)
                                .focusProperties { up = heads[lastHead] }
                        } else {
                            Modifier
                        },
                        onClick = { onEntry(entry) },
                    )
                    if (index < shown.lastIndex) RowSeparator()
                }
                if (loadMoreVisible) {
                    item {
                        RowSeparator()
                        LoadMoreRow(loading = loadingMore, onClick = onLoadMore)
                    }
                }
            }
        }
    }
}

@Composable
private fun SortHeader(
    label: String,
    active: Boolean,
    ascending: Boolean,
    modifier: Modifier = Modifier,
    alignStart: Boolean = false,
    alignEnd: Boolean = false,
    focusModifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    // 外层只负责列宽/对齐；焦点块包住文字本身，避免「名称」聚焦时拉成一整条。
    Box(
        modifier = modifier.height(48.dp),
        contentAlignment = when {
            alignStart -> Alignment.CenterStart
            alignEnd -> Alignment.CenterEnd
            else -> Alignment.Center
        },
    ) {
        TvosFocusable(
            modifier = focusModifier
                // D-pad 中心键显式排序：不依赖 clickable 的按键分发，避免焦点块变窄后 OK 落到列表首行。
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown &&
                        (event.key == Key.DirectionCenter || event.key == Key.Enter)
                    ) {
                        onClick()
                        true
                    } else {
                        false
                    }
                }
                .onFocusChanged { if (it.isFocused) onFocused() },
            shape = RoundedCornerShape(10.dp),
            focusScale = 1.04f,
            contentAlignment = Alignment.Center,
            onClick = onClick,
        ) { focused ->
            Text(
                text = if (active) label + if (ascending) " ↑" else " ↓" else label,
                fontSize = 28.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    focused -> LocalContentColor.current
                    active -> p.label
                    else -> p.label2
                },
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun FileRow(entry: NetdiskEntry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        focusScale = 1.02f,
        onClick = onClick,
    ) { focused ->
        val primary = if (focused) p.focusFg else p.label
        val secondary = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label2
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = FileRowHeight)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(Modifier.width(FileIconWidth), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Movie,
                    contentDescription = null,
                    tint = secondary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = entry.name,
                fontSize = 30.sp,
                lineHeight = 30.sp,
                fontWeight = if (entry.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (entry.modified > 0L) modifiedText(entry.modified) else "—",
                fontSize = 28.sp,
                color = secondary,
                maxLines = 1,
                modifier = Modifier.width(FileDateWidth),
            )
            Text(
                text = entryTypeLabel(entry),
                fontSize = 28.sp,
                color = secondary,
                maxLines = 1,
                modifier = Modifier.width(FileTypeWidth),
            )
            Text(
                text = if (entry.isDirectory) "—" else NetdiskSort.formatSize(entry.size),
                fontSize = 28.sp,
                color = secondary,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(FileSizeWidth),
            )
        }
    }
}

@Composable
private fun LoadMoreRow(loading: Boolean, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        shape = RoundedCornerShape(14.dp),
        focusScale = 1.02f,
        enabled = !loading,
        onClick = onClick,
    ) { focused ->
        val color = if (focused) p.focusFg else p.label2
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = FileRowHeight)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(Modifier.width(FileIconWidth), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
            }
            Text(
                text = if (loading) {
                    stringResource(R.string.settings_loading)
                } else {
                    stringResource(R.string.netdisk_load_more)
                },
                fontSize = 30.sp,
                color = color,
                maxLines = 1,
            )
        }
    }
}

/* ----------------------------- 添加 / 编辑 ----------------------------- */

private enum class NdField { Name, Url, InitPath, Username, Password, Token }

@Composable
private fun DriveForm(
    drive: NetdiskDrive?,
    onCancel: () -> Unit,
    onSave: (NetdiskDrive) -> Unit,
) {
    val p = LocalTvosPalette.current
    val context = LocalContext.current
    var type by remember(drive?.id) { mutableStateOf(drive?.type ?: 1) }
    var name by remember(drive?.id) { mutableStateOf(drive?.name.orEmpty()) }
    var url by remember(drive?.id) { mutableStateOf("") }
    var initPath by remember(drive?.id) { mutableStateOf("") }
    var username by remember(drive?.id) { mutableStateOf("") }
    var password by remember(drive?.id) { mutableStateOf("") }
    var token by remember(drive?.id) { mutableStateOf("") }
    var localPath by remember(drive?.id) { mutableStateOf("") }
    var error by remember(drive?.id) { mutableStateOf<String?>(null) }
    var showPicker by remember(drive?.id) { mutableStateOf(false) }

    // 表单焦点链：类型 → 空间名称 → 其余字段 → 保存/取消。
    // 之前是纯几何搜索，按「下」会直接跳到保存按钮、按「上」要先回到本地目录再到名称。
    val typeFocus = remember { FocusRequester() }
    val fieldFocus = remember { List(5) { FocusRequester() } }
    val saveFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val fieldCount = if (type == 0) 2 else 5
    val formScope = rememberCoroutineScope()

    fun fieldModifier(index: Int): Modifier = Modifier
        .focusRequester(fieldFocus[index])
        .focusProperties {
            up = if (index == 0) typeFocus else fieldFocus[index - 1]
            down = if (index + 1 < fieldCount) fieldFocus[index + 1] else saveFocus
        }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { fieldFocus[0].requestFocus() }
    }

    LaunchedEffect(drive?.id) {
        if (drive != null) {
            runCatching {
                JSONObject(drive.configJson).let { json ->
                    url = json.optString("url")
                    initPath = json.optString("initPath")
                    username = json.optString("username")
                    password = json.optString("password")
                    token = json.optString("token")
                    localPath = json.optString("uri").removePrefix("file://")
                }
            }
        }
    }

    fun valueOf(field: NdField): String = when (field) {
        NdField.Name -> name
        NdField.Url -> url
        NdField.InitPath -> initPath
        NdField.Username -> username
        NdField.Password -> password
        NdField.Token -> token
    }

    fun setValue(field: NdField, value: String) {
        when (field) {
            NdField.Name -> name = value
            NdField.Url -> url = value
            NdField.InitPath -> initPath = value
            NdField.Username -> username = value
            NdField.Password -> password = value
            NdField.Token -> token = value
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.netdisk_type_label),
                fontSize = 28.sp,
                color = p.label2,
                modifier = Modifier.width(76.dp),
            )
            TypeChip(
                label = stringResource(R.string.netdisk_local_dir),
                selected = type == 0,
                modifier = Modifier.focusRequester(typeFocus),
            ) {
                type = 0
                error = null
                formScope.launch { delay(60); runCatching { fieldFocus[0].requestFocus() } }
            }
            TypeChip(
                label = stringResource(R.string.netdisk_type_webdav),
                selected = type == 1,
            ) {
                type = 1
                error = null
                formScope.launch { delay(60); runCatching { fieldFocus[0].requestFocus() } }
            }
            TypeChip(
                label = stringResource(R.string.netdisk_type_alist),
                selected = type == 2,
            ) {
                type = 2
                error = null
                formScope.launch { delay(60); runCatching { fieldFocus[0].requestFocus() } }
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.netdisk_group_space),
            fontSize = 28.sp,
            color = p.label2,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha)),
        ) {
            InlineFieldRow(
                label = stringResource(R.string.netdisk_space_name),
                value = name,
                onValueChange = { name = it },
                placeholder = stringResource(R.string.netdisk_name_hint),
                modifier = fieldModifier(0),
            )
            RowSeparator()
            when (type) {
                0 -> {
                    FormRow(
                        label = stringResource(R.string.netdisk_local_dir),
                        value = localPath,
                        placeholder = stringResource(R.string.netdisk_no_dir),
                        onClick = { showPicker = true },
                        modifier = fieldModifier(1),
                    )
                }
                1 -> {
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_webdav_url),
                        value = url,
                        onValueChange = { url = it },
                        placeholder = "https://example.com/dav/",
                        modifier = fieldModifier(1),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_init_path),
                        value = initPath,
                        onValueChange = { initPath = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        modifier = fieldModifier(2),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_username),
                        value = username,
                        onValueChange = { username = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        modifier = fieldModifier(3),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_password),
                        value = password,
                        onValueChange = { password = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        masked = true,
                        modifier = fieldModifier(4),
                    )
                }
                else -> {
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_alist_url),
                        value = url,
                        onValueChange = { url = it },
                        placeholder = "https://alist.example.com/",
                        modifier = fieldModifier(1),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_init_path),
                        value = initPath,
                        onValueChange = { initPath = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        modifier = fieldModifier(2),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_password),
                        value = password,
                        onValueChange = { password = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        masked = true,
                        modifier = fieldModifier(3),
                    )
                    RowSeparator()
                    InlineFieldRow(
                        label = stringResource(R.string.netdisk_token_label),
                        value = token,
                        onValueChange = { token = it },
                        placeholder = stringResource(R.string.netdisk_optional),
                        modifier = fieldModifier(4),
                    )
                }
            }
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, fontSize = 28.sp, color = p.red)
        }
        Spacer(Modifier.height(32.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            NetdiskButton(
                text = stringResource(R.string.settings_save),
                primary = true,
                modifier = Modifier
                    .focusRequester(saveFocus)
                    .focusProperties { up = fieldFocus[fieldCount - 1] },
            ) {
                when {
                    name.isBlank() -> error = context.getString(R.string.netdisk_name_required)
                    type == 0 && localPath.isBlank() -> error = context.getString(R.string.netdisk_dir_required)
                    type != 0 && url.isBlank() -> error = context.getString(R.string.netdisk_url_required)
                    else -> {
                        val json = JSONObject().apply {
                            when (type) {
                                0 -> put(
                                    "uri",
                                    localPath.trim().let {
                                        if (it.startsWith("file://")) it else "file://$it"
                                    },
                                )
                                1 -> {
                                    put("url", url.trim().trimEnd('/') + "/")
                                    put("initPath", initPath.trim().trim('/'))
                                    put("username", username.trim())
                                    put("password", password)
                                }
                                else -> {
                                    put("url", url.trim().trimEnd('/') + "/")
                                    put("initPath", initPath.trim().trim('/'))
                                    put("password", password)
                                    put("token", token.trim())
                                }
                            }
                        }
                        onSave(
                            NetdiskDrive(
                                id = drive?.id ?: 0,
                                name = name.trim(),
                                type = type,
                                configJson = json.toString(),
                            ),
                        )
                    }
                }
            }
            NetdiskButton(
                text = stringResource(R.string.settings_cancel),
                primary = false,
                modifier = Modifier
                    .focusRequester(cancelFocus)
                    .focusProperties { up = fieldFocus[fieldCount - 1] },
            ) {
                onCancel()
            }
        }
    }

    if (showPicker) {
        TvosFolderPicker(
            initial = localPath,
            onDismiss = { showPicker = false },
            onPick = { picked ->
                localPath = picked.removePrefix("file://")
                if (name.isBlank()) {
                    name = picked.trimEnd('/').substringAfterLast('/')
                }
                showPicker = false
            },
        )
    }

}

@Composable
private fun TypeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(12.dp),
        selected = selected,
        selectedColor = p.sel,
        baseColor = p.card,
        focusScale = 1.05f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 28.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = LocalContentColor.current,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 22.dp),
        )
    }
}

@Composable
private fun InlineFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    masked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = FormRowHeight)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = label,
            fontSize = 22.sp,
            color = p.label2,
            maxLines = 1,
            modifier = Modifier.width(FormLabelWidth),
        )
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, color = p.label),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(p.label),
            visualTransformation = if (masked) {
                androidx.compose.ui.text.input.PasswordVisualTransformation()
            } else {
                androidx.compose.ui.text.input.VisualTransformation.None
            },
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(p.sel)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isBlank()) {
                        Text(
                            text = placeholder,
                            fontSize = 20.sp,
                            color = p.label3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun FormRow(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        focusScale = 1.02f,
        onClick = onClick,
    ) { focused ->
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = FormRowHeight)
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Text(
                text = label,
                fontSize = 28.sp,
                color = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label2,
                maxLines = 1,
                modifier = Modifier.width(FormLabelWidth),
            )
            Text(
                text = value.ifBlank { placeholder },
                fontSize = 30.sp,
                color = when {
                    focused -> p.focusFg.copy(alpha = 0.62f)
                    value.isBlank() -> p.label3
                    else -> p.label2
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = if (focused) p.focusFg.copy(alpha = 0.62f) else p.label3,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/* 预览按钮：高 64、最小宽 232、row2 底、焦点白底黑字。
 * TvosActionButton 是 60 高 + 焦点环，尺寸与焦点表现都不同，故在本页单独实现。 */
@Composable
private fun NetdiskButton(
    text: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.height(64.dp).widthIn(min = FormButtonWidth),
        shape = RoundedCornerShape(12.dp),
        baseColor = if (primary) p.sel else p.card,
        baseForeground = p.label,
        showOutline = true,
        focusScale = 1.05f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = text,
            fontSize = 30.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = LocalContentColor.current,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 38.dp),
        )
    }
}

/* ----------------------------- 工具 ----------------------------- */

@Composable
private fun typeLabel(type: Int): String = when (type) {
    0 -> stringResource(R.string.netdisk_local_dir)
    1 -> stringResource(R.string.netdisk_type_webdav)
    else -> stringResource(R.string.netdisk_type_alist)
}

@Composable
private fun entryTypeLabel(entry: NetdiskEntry): String {
    if (entry.isDirectory) return stringResource(R.string.netdisk_folder)
    val ext = entry.name.substringAfterLast('.', "").uppercase(Locale.getDefault())
    return ext.ifBlank { stringResource(R.string.netdisk_file) }
}

@Composable
private fun modifiedText(millis: Long): String {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    return remember(millis) { formatter.format(Date(millis)) }
}

private fun driveIcon(type: Int): ImageVector = when (type) {
    0 -> Icons.Outlined.Storage
    1 -> Icons.Outlined.Cloud
    else -> Icons.Outlined.Dns
}

private fun addressOf(drive: NetdiskDrive): String = runCatching {
    val json = JSONObject(drive.configJson)
    json.optString("url").ifBlank { json.optString("uri").removePrefix("file://") }
}.getOrDefault("")
