package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.ThemeController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 交互面板卡片：退出确认 / 直播退出 / 错误提示共用。 */
@Composable
fun TvosDialogCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    width: Dp = 600.dp,
    messageAlign: TextAlign = TextAlign.Center,
    actions: @Composable RowScope.() -> Unit,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .width(width)
            .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha), shape)
            .border(1.dp, p.ring, shape)
            .padding(horizontal = 32.dp, vertical = 30.dp),
    ) {
        Text(
            text = title,
            style = TvosType.heading.copy(fontSize = 30.sp, lineHeight = 30.sp),
            color = p.label,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            style = TvosType.value.copy(lineHeight = 30.sp),
            color = p.label2,
            textAlign = messageAlign,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            content = actions,
        )
    }
}

/**
 * Dialog 是独立窗口，不会继承父级的 LocalDensity / LocalTvosPalette。
 *
 * palette 按 App 的主题设置（简约 / 暗黑 / 跟随系统）重新取，而不是沿用
 * 调用方的 LocalTvosPalette —— 直播页、主界面外层是 Material 主题，沿用会
 * 拿到默认暗色调色板，出现「简约白下弹窗全黑」。
 */
@Composable
private fun TvosDialogWindow(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        // Dialog 是独立窗口：在这里重新进画布，弹窗尺寸才与页面同一套。
        TvosTheme(darkTheme = dark) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
    }
}

/** 通用确认弹窗：默认焦点在「取消」。破坏性确认请传 Secondary。 */
@Composable
fun TvosConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelLabel: String = stringResource(R.string.settings_cancel),
    confirmStyle: TvosButtonStyle = TvosButtonStyle.Secondary,
    settingsStyle: Boolean = false,
) {
    val cancelFocus = remember { FocusRequester() }
    if (settingsStyle) {
        TvosSettingsNeutralConfirm(title = title, message = message, confirmLabel = confirmLabel, cancelLabel = cancelLabel, confirmStyle = confirmStyle, onConfirm = onConfirm, onDismiss = onDismiss, cancelFocus = cancelFocus)
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { cancelFocus.requestFocus() }
        }
        return
    }
    TvosDialogWindow(onDismiss = onDismiss) {
        TvosDialogCard(title = title, message = message) {
            TvosActionButton(
                text = cancelLabel,
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(cancelFocus),
            )
            TvosActionButton(
                text = confirmLabel,
                onClick = onConfirm,
                style = confirmStyle,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { cancelFocus.requestFocus() }
    }
}

/** 点播模式退出确认（对齐 ExitAppDialog 文案）。 */
@Composable
fun TvosExitDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    TvosConfirmDialog(
        title = stringResource(R.string.app_exit_title),
        message = stringResource(R.string.app_exit_message),
        confirmLabel = stringResource(R.string.app_exit_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmStyle = TvosButtonStyle.Primary,
    )
}

/**
 * 直播返回确认（对齐 LiveBackDialog）：
 * - startupLive = true：启动即直播 → 退出应用 / 返回到点播，默认焦点「返回到点播」；
 * - startupLive = false：从点播进直播 → 取消 / 返回到点播，默认焦点「取消」。
 */
@Composable
fun TvosLiveBackDialog(
    startupLive: Boolean,
    onExitApp: () -> Unit,
    onBackToVod: () -> Unit,
    onCancel: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    TvosDialogWindow(onDismiss = onCancel) {
        TvosDialogCard(
            title = stringResource(R.string.live_back_title),
            message = stringResource(
                if (startupLive) R.string.live_back_message else R.string.live_back_message_vod,
            ),
        ) {
            if (startupLive) {
                TvosActionButton(
                    text = stringResource(R.string.live_back_exit_app),
                    onClick = onExitApp,
                    modifier = Modifier.weight(1f),
                )
                TvosActionButton(
                    text = stringResource(R.string.live_back_to_vod),
                    onClick = onBackToVod,
                    style = TvosButtonStyle.Primary,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstFocus),
                )
            } else {
                TvosActionButton(
                    text = stringResource(R.string.settings_cancel),
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstFocus),
                )
                TvosActionButton(
                    text = stringResource(R.string.live_back_to_vod),
                    onClick = onBackToVod,
                    style = TvosButtonStyle.Primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { firstFocus.requestFocus() }
    }
}

/** 直播启动失败提示（信息类，非破坏性）。 */
@Composable
fun TvosLiveErrorDialog(
    message: String,
    onBackToVod: () -> Unit,
    onCancel: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    val cancelFocus = remember { FocusRequester() }
    TvosDialogWindow(onDismiss = onCancel) {
        TvosDialogCard(
            title = stringResource(R.string.live_start_fail_title),
            message = message,
            width = if (onRetry != null) 720.dp else 600.dp,
        ) {
            if (onRetry != null) {
                TvosActionButton(
                    text = stringResource(R.string.config_line_retry),
                    onClick = onRetry,
                    style = TvosButtonStyle.Primary,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(cancelFocus),
                )
            }
            TvosActionButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .then(if (onRetry == null) Modifier.focusRequester(cancelFocus) else Modifier),
            )
            TvosActionButton(
                text = stringResource(R.string.live_back_to_vod),
                onClick = onBackToVod,
                style = if (onRetry == null) TvosButtonStyle.Primary else TvosButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { cancelFocus.requestFocus() }
    }
}

/** 线路加载超时/失败：重试 / 换线路 / 去配置。 */
@Composable
fun TvosLineLoadErrorDialog(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onChangeLine: () -> Unit,
    onOpenConfig: () -> Unit,
) {
    val retryFocus = remember { FocusRequester() }
    TvosDialogWindow(onDismiss = onChangeLine) {
        TvosDialogCard(
            title = title,
            message = message,
            width = 760.dp,
        ) {
            TvosActionButton(
                text = stringResource(R.string.config_line_retry),
                onClick = onRetry,
                style = TvosButtonStyle.Primary,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(retryFocus),
            )
            TvosActionButton(
                text = stringResource(R.string.config_line_change),
                onClick = onChangeLine,
                modifier = Modifier.weight(1f),
            )
            TvosActionButton(
                text = stringResource(R.string.config_line_go_config),
                onClick = onOpenConfig,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { retryFocus.requestFocus() }
    }
}

enum class TvosTipTone { Neutral, Success, Error }

/**
 * 统一非模态提示：底部胶囊，前缀「ONEFILM 提示您：」。
 * 广告过滤、已保存、测试结果、导出完成等都走这一个组件。
 */
@Composable
fun TvosTip(
    text: String,
    modifier: Modifier = Modifier,
    tone: TvosTipTone = TvosTipTone.Neutral,
    withPrefix: Boolean = true,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .background(p.panel.copy(alpha = 0.96f), shape)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (tone != TvosTipTone.Neutral) {
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .height(10.dp)
                    .background(
                        color = if (tone == TvosTipTone.Success) p.green else p.red,
                        shape = RoundedCornerShape(5.dp),
                    ),
            )
        }
        Text(
            text = (if (withPrefix) stringResource(R.string.app_tip_prefix) else "") + text,
            style = TvosType.body.copy(fontSize = 30.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            color = p.label,
        )
    }
}

/** 首次启动的存储权限说明：正文左对齐，默认焦点「稍后」。 */
@Composable
fun TvosStorageDialog(
    onGrant: () -> Unit,
    onDismiss: () -> Unit,
) {
    val laterFocus = remember { FocusRequester() }
    TvosDialogWindow(onDismiss = onDismiss) {
        TvosDialogCard(
            title = stringResource(R.string.app_permission_title),
            message = stringResource(R.string.app_permission_message),
            width = 660.dp,
            messageAlign = TextAlign.Start,
        ) {
            TvosActionButton(
                text = stringResource(R.string.app_permission_later),
                onClick = onDismiss,
                modifier = Modifier.weight(1f).focusRequester(laterFocus),
            )
            TvosActionButton(
                text = stringResource(R.string.app_permission_grant),
                onClick = onGrant,
                style = TvosButtonStyle.Primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { laterFocus.requestFocus() }
    }
}

/**
 * 发现新版本 / 下载中 / 强制更新。
 *
 * 说明区支持遥控器上下滚动（与旧实现一致），并给出滚动提示，
 * 避免用户以为说明被截断。
 */
@Composable
fun TvosUpdateDialog(
    version: String,
    notes: String,
    progress: Int,
    error: String?,
    force: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    installReady: Boolean = false,
) {
    val downloading = progress >= 0
    val canDismiss = com.onefilm.android.tv.compose.bridge.UpdateDialogPolicy.canDismiss(force, downloading, !error.isNullOrBlank(), installReady)
    TvosDialogWindow(
        onDismiss = { if (canDismiss) onDismiss() },
    ) {
        val p = LocalTvosPalette.current
        val notesScroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val cancelFocus = remember { FocusRequester() }
        val confirmFocus = remember { FocusRequester() }
        val notesFocus = remember { FocusRequester() }
        val autoStarted = remember { mutableStateOf(false) }
        val shape = RoundedCornerShape(20.dp)

        Column(
            Modifier
                .width(700.dp)
                .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha), shape)
                .border(1.dp, p.ring, shape)
                .padding(horizontal = 32.dp, vertical = 30.dp),
        ) {
            Text(
                text = stringResource(R.string.app_update_title, version),
                style = TvosType.heading.copy(fontSize = 30.sp, lineHeight = 30.sp),
                color = p.label,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (force) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.app_update_force),
                    style = TvosType.small,
                    color = p.red,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .focusRequester(notesFocus)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            // 滚到边界就把按键交还给焦点系统，避免卡在说明区出不去。
                            Key.DirectionUp -> {
                                if (notesScroll.value > 0) {
                                    scope.launch { notesScroll.scrollBy(-90f) }
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionDown -> {
                                if (notesScroll.value < notesScroll.maxValue) {
                                    scope.launch { notesScroll.scrollBy(90f) }
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    },
            ) {
                Text(
                    text = notes,
                    style = TvosType.body.copy(lineHeight = 30.sp),
                    color = p.label2,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.verticalScroll(notesScroll),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.update_scroll_hint),
                style = TvosType.tiny,
                color = p.label3,
            )
            if (downloading) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(p.track, RoundedCornerShape(3.dp)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((progress.coerceIn(0, 100)) / 100f)
                            .height(6.dp)
                            .background(p.focus, RoundedCornerShape(3.dp)),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.app_update_downloading, progress),
                    style = TvosType.small,
                    color = p.label2,
                )
            }
            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(text = error, style = TvosType.small, color = p.red)
            }
            Spacer(Modifier.height(26.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (canDismiss) {
                    TvosActionButton(
                        text = stringResource(R.string.app_update_later),
                        onClick = onDismiss,
                        enabled = !downloading,
                        modifier = Modifier.weight(1f).focusRequester(cancelFocus),
                    )
                }
                TvosActionButton(
                    text = if (downloading) {
                        stringResource(R.string.app_update_downloading, progress)
                    } else {
                        stringResource(R.string.app_update_now)
                    },
                    onClick = onConfirm,
                    enabled = !downloading,
                    style = TvosButtonStyle.Primary,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (force) Modifier.focusRequester(confirmFocus) else Modifier),
                )
            }
        }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { if (force) confirmFocus.requestFocus() else cancelFocus.requestFocus() }
        }
        LaunchedEffect(force) {
            if (force && !autoStarted.value) {
                autoStarted.value = true
                onConfirm()
            }
        }
    }
}

/**
 * 统一轻提示（Toast 版）。
 *
 * Java 页面（Notify、直播 Activity）与 Compose 页面共用同一套视觉：
 * panel 底、12dp 圆角、1dp 描边、22sp 文字、「ONEFILM 提示您：」前缀。
 */
object TvosToast {
    @JvmStatic
    @JvmOverloads
    fun show(
        context: Context,
        text: String,
        duration: Int = Toast.LENGTH_LONG,
        textSizeSp: Float = 22f,
    ) {
        if (text.isBlank()) return
        val dark = when (ThemeController.mode) {
            0 -> false
            1 -> true
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val panel = if (dark) 0xFF1C1C1E.toInt() else 0xFFFFFFFF.toInt()
        val label = if (dark) 0xFFF5F5F7.toInt() else 0xFF1C1C1E.toInt()
        val ring = if (dark) 0x1AFFFFFF else 0x293C3C43
        val metrics = context.resources.displayMetrics
        val view = TextView(context).apply {
            this.text = context.getString(R.string.app_tip_prefix) + text
            setTextColor(label)
            textSize = textSizeSp
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(26, metrics), dp(16, metrics), dp(26, metrics), dp(16, metrics))
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            background = GradientDrawable().apply {
                cornerRadius = dp(12, metrics).toFloat()
                setColor(panel)
                setStroke(dp(1, metrics), ring)
            }
        }
        Toast(context.applicationContext).apply {
            this.duration = duration
            this.view = view
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, dp(120, metrics))
            show()
        }
    }

    private fun dp(value: Int, metrics: DisplayMetrics): Int = TypedValue
        .applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), metrics)
        .toInt()
}

/** 设置面板专属黑白灰分组白卡确认弹窗（settingsStyle=true 时调用；其它页面走原分支不变）。 */
@Composable
private fun TvosSettingsNeutralConfirm(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    confirmStyle: TvosButtonStyle,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancelFocus: FocusRequester,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            val shape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .width(720.dp)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 32.dp, vertical = 26.dp),
            ) {
                Text(text = tvosText(title), style = TvosType.heading.copy(fontSize = 28.sp), color = p.label)
                Spacer(Modifier.height(12.dp))
                Text(text = tvosText(message), style = TvosType.value.copy(fontSize = 22.sp, lineHeight = 30.sp), color = p.label2)
                Spacer(Modifier.height(26.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvosActionButton(
                        text = cancelLabel,
                        onClick = onDismiss,
                        style = TvosButtonStyle.Secondary,
                        modifier = Modifier.weight(1f).focusRequester(cancelFocus),
                    )
                    if (confirmStyle == TvosButtonStyle.Danger) {
                        TvosFocusable(
                            shape = RoundedCornerShape(12.dp),
                            baseColor = p.card,
                            baseForeground = p.red,
                            focusBackground = p.focus,
                            focusForeground = p.focusFg,
                            showOutline = true,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm,
                        ) {
                            Box(Modifier.fillMaxWidth().height(TvosDimens.buttonHeight), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text(text = tvosText(confirmLabel), style = TvosType.body.copy(fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = androidx.compose.material3.LocalContentColor.current)
                            }
                        }
                    } else {
                        TvosActionButton(
                            text = confirmLabel,
                            onClick = onConfirm,
                            style = TvosButtonStyle.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
