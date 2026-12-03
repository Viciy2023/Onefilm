package com.onefilm.android.tv.compose.host

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.design.component.AppDialogAction
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.onefilm.android.tv.compose.R

/**
 * 退出确认使用独立的小卡片，而不是平台默认 AlertDialog。
 * 外间距只保留 12dp，标题/正文/按钮行距压缩，卡片在屏幕正中。
 */
@Composable
fun ExitAppDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.widthIn(min = 340.dp, max = 440.dp),
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_exit_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.app_exit_message),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DialogAction(
                            label = stringResource(R.string.settings_cancel),
                            focusRequester = cancelFocus,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                        DialogAction(
                            label = stringResource(R.string.app_exit_confirm),
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { cancelFocus.requestFocus() }
    }
}

/**
 * 直播页返回弹窗：
 * - 启动即直播（任务根）：退出应用 / 返回到点播 / 取消
 * - 从点播进入直播：返回到点播 / 取消
 * 样式与退出确认弹窗一致，默认焦点在「取消」。
 */
@Composable
fun LiveBackDialog(
    startupLive: Boolean,
    onExitApp: () -> Unit,
    onBackToVod: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    val backFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.widthIn(min = 380.dp, max = 480.dp),
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text(
                        text = stringResource(R.string.live_back_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(if (startupLive) R.string.live_back_message else R.string.live_back_message_vod),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DialogAction(
                            label = stringResource(R.string.live_back_to_vod),
                            focusRequester = if (startupLive) backFocus else null,
                            modifier = Modifier.weight(1f),
                            onClick = onBackToVod,
                        )
                        if (startupLive) {
                            DialogAction(
                                label = stringResource(R.string.live_back_exit_app),
                                modifier = Modifier.weight(1f),
                                onClick = onExitApp,
                            )
                        } else {
                            DialogAction(
                                label = stringResource(R.string.settings_cancel),
                                focusRequester = cancelFocus,
                                modifier = Modifier.weight(1f),
                                onClick = onCancel,
                            )
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        // 冷启动默认焦点在「返回点播」，避免误按退出；从点播进入默认在「取消」
        runCatching { (if (startupLive) backFocus else cancelFocus).requestFocus() }
    }
}

/** 启动即直播失败：显示具体原因，按钮为「取消 / 返回点播」，样式与退出弹窗一致。 */
@Composable
fun LiveStartupErrorDialog(
    message: String,
    onBackToVod: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.widthIn(min = 340.dp, max = 460.dp),
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text(
                        text = stringResource(R.string.live_error_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.app_tip_prefix) + message,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DialogAction(
                            label = stringResource(R.string.settings_cancel),
                            focusRequester = cancelFocus,
                            modifier = Modifier.weight(1f),
                            onClick = onCancel,
                        )
                        DialogAction(
                            label = stringResource(R.string.live_back_to_vod),
                            modifier = Modifier.weight(1f),
                            onClick = onBackToVod,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { cancelFocus.requestFocus() }
    }
}

@Composable
fun StorageIntroDialog(
    onGrant: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dismissFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.widthIn(min = 360.dp, max = 470.dp),
            ) {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_permission_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.app_permission_message),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DialogAction(
                            label = stringResource(R.string.app_permission_later),
                            focusRequester = dismissFocus,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                        DialogAction(
                            label = stringResource(R.string.app_permission_grant),
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = onGrant,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { dismissFocus.requestFocus() }
    }
}

@Composable
fun UpdatePromptDialog(
    version: String,
    notes: String,
    progress: Int,
    error: String?,
    force: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val autoStarted = remember { mutableStateOf(false) }
    val notesFocus = remember { FocusRequester() }
    val notesScroll = rememberScrollState()
    val notesScope = rememberCoroutineScope()
    val downloading = progress >= 0
    Dialog(
        onDismissRequest = { if (!force && !downloading) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = !force,
        ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                ),
                modifier = Modifier.widthIn(min = 360.dp, max = 480.dp),
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    Text(
                        text = stringResource(R.string.app_update_title, version),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (force) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.app_update_force),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = notes,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .heightIn(max = 170.dp)
                            .verticalScroll(notesScroll)
                            .focusRequester(notesFocus)
                            .focusable()
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionUp -> {
                                        notesScope.launch { notesScroll.scrollBy(-70f) }
                                        true
                                    }

                                    Key.DirectionDown -> {
                                        notesScope.launch { notesScroll.scrollBy(70f) }
                                        true
                                    }

                                    else -> false
                                }
                            },
                    )
                    if (downloading) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { (progress.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                        )
                    }
                    if (!error.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = error,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!force) {
                            DialogAction(
                                label = stringResource(R.string.app_update_later),
                                focusRequester = cancelFocus,
                                enabled = !downloading,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )
                        }
                        DialogAction(
                            label = if (downloading) stringResource(R.string.app_update_downloading, progress) else stringResource(R.string.app_update_now),
                            focusRequester = if (force) confirmFocus else null,
                            enabled = !downloading,
                            primary = true,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching {
            if (force) confirmFocus.requestFocus() else cancelFocus.requestFocus()
        }
    }
    LaunchedEffect(force) {
        if (force && !autoStarted.value) {
            autoStarted.value = true
            onConfirm()
        }
    }
}

@Composable
private fun DialogAction(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) = AppDialogAction(
    label = label,
    modifier = modifier,
    primary = primary,
    enabled = enabled,
    focusRequester = focusRequester,
    onClick = onClick,
)
