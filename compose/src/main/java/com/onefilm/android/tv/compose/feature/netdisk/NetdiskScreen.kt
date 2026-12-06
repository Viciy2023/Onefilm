package com.onefilm.android.tv.compose.feature.netdisk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.NetdiskDataSource
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.bridge.NetdiskEntry
import com.onefilm.android.tv.compose.bridge.NetdiskPlayback
import com.onefilm.android.tv.compose.bridge.NetdiskSort
import com.onefilm.android.tv.compose.design.component.TvTagButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 弹窗里左侧标题列的宽度，标题与右侧输入框共用同一列宽。 */
private val FieldLabelWidth = 110.dp

/** 空间行 / 文件行高度（10 尺距离可读）。 */
private val SpaceRowHeight = 72.dp
private val FileRowHeight = 56.dp

/** 文件列表列宽：修改时间 / 类型 / 大小。 */
private val FileDateWidth = 150.dp
private val FileTypeWidth = 84.dp
private val FileSizeWidth = 92.dp

@Composable
fun NetdiskScreen(
    dataSource: NetdiskDataSource,
    /** 从设置「打开」进入时直接展开该空间。 */
    initialDriveId: Int? = null,
    onPlay: (NetdiskPlayback, NetdiskEntry) -> Unit,
) {
    var drives by remember { mutableStateOf(dataSource.listDrives()) }
    var currentDrive by remember {
        mutableStateOf(initialDriveId?.let { id -> drives.firstOrNull { it.id == id } })
    }
    var currentPath by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<NetdiskEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<NetdiskDrive?>(null) }
    var adding by remember { mutableStateOf(false) }
    var actionDrive by remember { mutableStateOf<NetdiskDrive?>(null) }
    var pendingDelete by remember { mutableStateOf<NetdiskDrive?>(null) }
    var page by remember { mutableStateOf(1) }
    var loadingMore by remember { mutableStateOf(false) }
    // 排序：默认「文件夹优先 + 名称升序」，与资源管理器一致。
    var sortKey by remember { mutableIntStateOf(dataSource.sortKey()) }
    var sortAscending by remember { mutableStateOf(dataSource.sortAscending()) }
    val shown = remember(entries, sortKey, sortAscending) {
        NetdiskSort.sorted(entries, sortKey, sortAscending)
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val drive = currentDrive
    LaunchedEffect(drive?.id, currentPath) {
        if (drive == null) return@LaunchedEffect
        page = 1
        loading = true
        error = null
        runCatching { dataSource.listEntries(drive, currentPath, 1) }
            .onSuccess { entries = it }
            .onFailure { error = it.message ?: context.getString(R.string.netdisk_read_failed) }
        loading = false
    }

    val inForm = adding || editing != null
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            when {
                inForm -> {
                    HeaderBack { adding = false; editing = null }
                    Text(
                        text = if (adding) stringResource(R.string.netdisk_add) else stringResource(R.string.netdisk_edit),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                drive == null -> {
                    Text(stringResource(R.string.netdisk_title), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.netdisk_space_count, drives.size),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    HeaderBack {
                        error = null
                        if (currentPath.isBlank()) currentDrive = null
                        else currentPath = currentPath.substringBeforeLast('/', "")
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(
                            text = drive.name.ifBlank { netdiskDriveTypeLabel(drive.type) },
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.netdisk_path_count,
                                currentPath.ifBlank { "/" },
                                shown.size,
                            ),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }

        when {
            inForm -> DriveForm(
                drive = editing,
                onCancel = { adding = false; editing = null },
                onSave = {
                    dataSource.saveDrive(it)
                    drives = dataSource.listDrives()
                    adding = false
                    editing = null
                },
            )
            drive == null -> SpaceList(
                drives = drives,
                onOpen = {
                    currentDrive = it
                    currentPath = ""
                    error = null
                },
                onAction = { actionDrive = it },
                onAdd = { adding = true },
            )
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.onefilm.android.tv.compose.design.component.AppLoadingState()
            }
            shown.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.netdisk_empty_dir), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    } else {
                        loading = true
                        error = null
                        scope.launch {
                            runCatching { dataSource.resolve(drive, entry) }
                                .onSuccess { onPlay(it, entry) }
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

    actionDrive?.let { item ->
        DriveActionDialog(
            drive = item,
            onOpen = {
                actionDrive = null
                currentDrive = item
                currentPath = ""
                error = null
            },
            onEdit = {
                actionDrive = null
                editing = item
            },
            onDelete = {
                actionDrive = null
                pendingDelete = item
            },
            onDismiss = { actionDrive = null },
        )
    }
    pendingDelete?.let { item ->
        TvosConfirmDialog(
            title = stringResource(R.string.netdisk_delete_title),
            message = stringResource(R.string.netdisk_delete_message, item.name.ifBlank { netdiskDriveTypeLabel(item.type) }),
            confirmLabel = stringResource(R.string.common_delete),
            confirmStyle = TvosButtonStyle.Danger,
            onConfirm = {
                pendingDelete = null
                dataSource.deleteDrive(item.id)
                drives = dataSource.listDrives()
                if (currentDrive?.id == item.id) currentDrive = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun HeaderBack(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
            tint = if (focused) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SpaceList(
    drives: List<NetdiskDrive>,
    onOpen: (NetdiskDrive) -> Unit,
    onAction: (NetdiskDrive) -> Unit,
    onAdd: () -> Unit,
) {
    if (drives.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.netdisk_no_config), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(
            text = stringResource(R.string.netdisk_group_space),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
        ) {
            drives.forEachIndexed { index, drive ->
                SpaceRow(drive = drive, onOpen = { onOpen(drive) }, onAction = { onAction(drive) })
                if (index != drives.lastIndex) {
                    Box(
                        Modifier
                            .padding(start = 24.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                }
            }
            AddSpaceRow(onAdd)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.netdisk_list_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun SpaceRow(
    drive: NetdiskDrive,
    onOpen: () -> Unit,
    onAction: () -> Unit,
) {
    val url = remember(drive.configJson) {
        runCatching { JSONObject(drive.configJson).optString("url") }.getOrDefault("")
    }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(SpaceRowHeight)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(
                if (focused) MaterialTheme.colorScheme.onSurface
                else Color.Transparent,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOpen,
            )
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val content = if (focused) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (focused) MaterialTheme.colorScheme.background.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = driveIcon(drive.type),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = drive.name.ifBlank { stringResource(R.string.netdisk_unnamed) },
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${netdiskDriveTypeLabel(drive.type)} · ${url.ifBlank { localPathOf(drive) }}",
                fontSize = 13.sp,
                color = content.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SpaceActionButton(onClick = onAction, focusedRow = focused)
    }
}

@Composable
private fun SpaceActionButton(onClick: () -> Unit, focusedRow: Boolean) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = when {
        focused -> MaterialTheme.colorScheme.background
        focusedRow -> MaterialTheme.colorScheme.background.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.MoreHoriz,
            contentDescription = stringResource(R.string.netdisk_more_actions),
            tint = content,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AddSpaceRow(onAdd: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = if (focused) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .height(SpaceRowHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onAdd)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (focused) MaterialTheme.colorScheme.background.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.netdisk_add),
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.netdisk_add_types),
                fontSize = 13.sp,
                color = content.copy(alpha = 0.68f),
                maxLines = 1,
            )
        }
    }
}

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
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SortHeaderCell(
                label = stringResource(R.string.netdisk_sort_name),
                active = sortKey == 0,
                ascending = sortAscending,
                modifier = Modifier.weight(1f),
                onClick = { if (sortKey == 0) onToggleOrder() else onSort(0) },
                alignStart = true,
            )
            SortHeaderCell(
                label = stringResource(R.string.netdisk_sort_date),
                active = sortKey == 1,
                ascending = sortAscending,
                modifier = Modifier.width(FileDateWidth),
                onClick = { if (sortKey == 1) onToggleOrder() else onSort(1) },
            )
            SortHeaderCell(
                label = stringResource(R.string.netdisk_sort_type),
                active = sortKey == 2,
                ascending = sortAscending,
                modifier = Modifier.width(FileTypeWidth),
                onClick = { if (sortKey == 2) onToggleOrder() else onSort(2) },
            )
            SortHeaderCell(
                label = stringResource(R.string.netdisk_sort_size),
                active = sortKey == 3,
                ascending = sortAscending,
                modifier = Modifier.width(FileSizeWidth),
                onClick = { if (sortKey == 3) onToggleOrder() else onSort(3) },
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(shown, key = { "${it.path}:${it.name}" }) { entry ->
                FileRow(entry) { onEntry(entry) }
            }
            if (loadMoreVisible) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        TvTagButton(
                            text = if (loadingMore) stringResource(R.string.settings_loading) else stringResource(R.string.netdisk_load_more),
                            enabled = !loadingMore,
                            onClick = onLoadMore,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortHeaderCell(
    label: String,
    active: Boolean,
    ascending: Boolean,
    modifier: Modifier = Modifier,
    alignStart: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val foreground = when {
        focused -> MaterialTheme.colorScheme.background
        active -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(
            text = if (active) label + if (ascending) " ↑" else " ↓" else label,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground,
            textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun FileRow(entry: NetdiskEntry, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .height(FileRowHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val content = if (focused) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface
        val secondary = if (focused) content.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(
            imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Movie,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = entry.name,
            fontSize = 17.sp,
            fontWeight = if (entry.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = if (entry.modified > 0L) rememberModified(entry.modified) else "—",
            fontSize = 14.sp,
            color = secondary,
            maxLines = 1,
            modifier = Modifier.width(FileDateWidth),
        )
        Text(
            text = netdiskTypeLabel(entry),
            fontSize = 14.sp,
            color = secondary,
            maxLines = 1,
            modifier = Modifier.width(FileTypeWidth),
        )
        Text(
            text = if (entry.isDirectory) "" else NetdiskSort.formatSize(entry.size),
            fontSize = 14.sp,
            color = secondary,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.width(FileSizeWidth),
        )
    }
}

@Composable
private fun DriveForm(
    drive: NetdiskDrive?,
    onCancel: () -> Unit,
    onSave: (NetdiskDrive) -> Unit,
) {
    val context = LocalContext.current
    var type by remember(drive?.id) { mutableStateOf(drive?.type ?: 1) }
    var name by remember(drive?.id) { mutableStateOf(drive?.name.orEmpty()) }
    var url by remember(drive?.id) { mutableStateOf("") }
    var initPath by remember(drive?.id) { mutableStateOf("") }
    var username by remember(drive?.id) { mutableStateOf("") }
    var password by remember(drive?.id) { mutableStateOf("") }
    var token by remember(drive?.id) { mutableStateOf("") }
    var localUri by remember(drive?.id) { mutableStateOf("") }
    var showFolderPicker by remember(drive?.id) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(drive?.id) {
        if (drive != null) {
            runCatching {
                JSONObject(drive.configJson).let { json ->
                    url = json.optString("url")
                    initPath = json.optString("initPath")
                    username = json.optString("username")
                    password = json.optString("password")
                    token = json.optString("token")
                    localUri = json.optString("uri")
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth(0.82f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.netdisk_form_hint),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.netdisk_type_label),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(FieldLabelWidth),
            )
            listOf(
                0 to stringResource(R.string.netdisk_local_dir),
                1 to stringResource(R.string.netdisk_type_webdav),
                2 to stringResource(R.string.netdisk_type_alist),
            ).forEach { (value, label) ->
                TvTagButton(
                    text = label,
                    selected = type == value,
                    onClick = { type = value; error = null },
                )
            }
        }
        FieldRow(stringResource(R.string.netdisk_space_name)) {
            SettingsField(name, stringResource(R.string.netdisk_name_hint), { name = it })
        }
        when (type) {
            0 -> FieldRow(stringResource(R.string.netdisk_local_dir)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = localUri.ifBlank { stringResource(R.string.netdisk_no_dir) },
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(10.dp))
                    TvTagButton(text = stringResource(R.string.netdisk_select_dir), onClick = { showFolderPicker = true })
                }
            }
            1 -> {
                FieldRow(stringResource(R.string.netdisk_webdav_url)) { SettingsField(url, "https://example.com/dav/", { url = it }) }
                FieldRow(stringResource(R.string.netdisk_init_path)) { SettingsField(initPath, stringResource(R.string.netdisk_init_path_hint), { initPath = it }) }
                FieldRow(stringResource(R.string.netdisk_username)) { SettingsField(username, stringResource(R.string.netdisk_optional), { username = it }) }
                FieldRow(stringResource(R.string.netdisk_password)) { SettingsField(password, stringResource(R.string.netdisk_optional), { password = it }) }
            }
            else -> {
                FieldRow(stringResource(R.string.netdisk_alist_url)) { SettingsField(url, "https://alist.example.com/", { url = it }) }
                FieldRow(stringResource(R.string.netdisk_init_path)) { SettingsField(initPath, stringResource(R.string.netdisk_init_path_hint), { initPath = it }) }
                FieldRow(stringResource(R.string.netdisk_password)) { SettingsField(password, stringResource(R.string.netdisk_optional), { password = it }) }
                FieldRow(stringResource(R.string.netdisk_alist_token)) { SettingsField(token, stringResource(R.string.netdisk_alist_token_hint), { token = it }) }
            }
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = context.getString(R.string.netdisk_name_required)
                    } else if (type == 0 && localUri.isBlank()) {
                        error = context.getString(R.string.netdisk_dir_required)
                    } else if (type != 0 && url.isBlank()) {
                        error = context.getString(R.string.netdisk_url_required)
                    } else {
                        val json = JSONObject().apply {
                            when (type) {
                                0 -> put("uri", localUri)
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
                },
                modifier = Modifier.widthIn(min = 160.dp).height(46.dp),
            ) {
                Text(stringResource(R.string.settings_save), fontSize = 16.sp)
            }
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.widthIn(min = 140.dp).height(46.dp),
            ) {
                Text(stringResource(R.string.settings_cancel), fontSize = 16.sp)
            }
        }
    }

    if (showFolderPicker) {
        LocalFolderPicker(
            initial = localUri,
            onDismiss = { showFolderPicker = false },
            onPick = { path ->
                localUri = if (path.startsWith("file://")) path else "file://$path"
                if (name.isBlank()) name = File(path).name
                showFolderPicker = false
            },
        )
    }
}

@Composable
private fun DriveActionDialog(
    drive: NetdiskDrive,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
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
                    .width(440.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    // 吞掉卡片内的点击，避免点空白处误触外层的关闭遮罩。
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = drive.name.ifBlank { netdiskDriveTypeLabel(drive.type) },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DialogMenuRow(stringResource(R.string.netdisk_open), false, onOpen)
                DialogMenuRow(stringResource(R.string.netdisk_edit), false, onEdit)
                DialogMenuRow(stringResource(R.string.common_delete), true, onDelete)
                DialogMenuRow(stringResource(R.string.settings_cancel), false, onDismiss)
            }
        }
    }
}

@Composable
private fun DialogMenuRow(label: String, danger: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val foreground = when {
        danger -> MaterialTheme.colorScheme.error
        focused -> MaterialTheme.colorScheme.background
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 17.sp, color = foreground)
    }
}

@Composable
private fun rememberModified(millis: Long): String {
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    return remember(millis) { formatter.format(Date(millis)) }
}

@Composable
private fun netdiskTypeLabel(entry: NetdiskEntry): String {
    if (entry.isDirectory) return stringResource(R.string.netdisk_folder)
    val ext = entry.name.substringAfterLast('.', "").uppercase(Locale.getDefault())
    return ext.ifBlank { stringResource(R.string.netdisk_file) }
}

@Composable
private fun netdiskDriveTypeLabel(type: Int): String = when (type) {
    0 -> stringResource(R.string.netdisk_local_dir)
    1 -> stringResource(R.string.netdisk_type_webdav)
    else -> stringResource(R.string.netdisk_type_alist)
}

private fun driveIcon(type: Int): ImageVector = when (type) {
    0 -> Icons.Outlined.Storage
    1 -> Icons.Outlined.Cloud
    else -> Icons.Outlined.Cloud
}

private fun localPathOf(drive: NetdiskDrive): String =
    runCatching { JSONObject(drive.configJson).optString("uri").removePrefix("file://") }
        .getOrDefault("")

@Composable
internal fun LocalFolderPicker(
    initial: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val startDir = remember(initial) {
        val raw = initial.removePrefix("file://")
        val candidate = if (raw.startsWith("/")) File(raw) else null
        if (candidate != null && candidate.isDirectory) candidate
        else android.os.Environment.getExternalStorageDirectory() ?: File("/storage")
    }
    var dir by remember { mutableStateOf(startDir) }
    val children = remember(dir) {
        runCatching {
            dir.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        }.getOrDefault(emptyList())
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxWidth(0.5f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.netdisk_select_dir), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    dir.absolutePath,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvTagButton(
                        text = stringResource(R.string.netdisk_parent_dir),
                        onClick = { dir.parentFile?.let { parent -> dir = parent } },
                    )
                    TvTagButton(
                        text = stringResource(R.string.netdisk_use_dir),
                        selected = true,
                        onClick = { onPick(dir.absolutePath) },
                    )
                    TvTagButton(text = stringResource(R.string.settings_cancel), onClick = onDismiss)
                }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(children) { file ->
                        TvTagButton(
                            text = file.name,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { dir = file },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldRow(label: String, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(FieldLabelWidth),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun SettingsField(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 34.dp)
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            )
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(10.dp),
            ),
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isBlank()) {
                        Text(
                            hint,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
