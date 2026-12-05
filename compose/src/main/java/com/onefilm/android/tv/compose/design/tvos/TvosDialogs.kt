package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import kotlinx.coroutines.delay

/** 交互面板卡片：退出确认 / 直播退出 / 错误提示共用。 */
@Composable
fun TvosDialogCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    width: Dp = 600.dp,
    actions: @Composable RowScope.() -> Unit,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .width(width)
            .background(p.panel, shape)
            .border(1.dp, p.ring, shape)
            .padding(horizontal = 32.dp, vertical = 30.dp),
    ) {
        Text(
            text = title,
            style = TvosType.heading.copy(fontSize = 38.sp, lineHeight = 44.sp),
            color = p.label,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            style = TvosType.value.copy(lineHeight = 32.sp),
            color = p.label2,
            textAlign = TextAlign.Center,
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
 * 这里在 Dialog 内部重新提供父级的 palette 与已缩放的 density，否则手机会把 600dp 放大 2.6 倍。
 */
@Composable
private fun TvosDialogWindow(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = LocalTvosPalette.current
    val density = LocalDensity.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        CompositionLocalProvider(
            LocalTvosPalette provides palette,
            LocalDensity provides density,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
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
) {
    val cancelFocus = remember { FocusRequester() }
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
) {
    val cancelFocus = remember { FocusRequester() }
    TvosDialogWindow(onDismiss = onCancel) {
        TvosDialogCard(
            title = stringResource(R.string.live_start_fail_title),
            message = message,
        ) {
            TvosActionButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            TvosActionButton(
                text = stringResource(R.string.live_back_to_vod),
                onClick = onBackToVod,
                style = TvosButtonStyle.Primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { cancelFocus.requestFocus() }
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
            style = TvosType.body.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            color = p.label,
        )
    }
}
