package com.onefilm.android.tv.mobileui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * MOBILE 统一弹窗（Apple HIG：alerts / modality）。
 *
 * 规格：卡片圆角 20、内距 18、描边 `line`、最大宽 340；标题 16 SemiBold 居中；
 * 说明 13 次级色居中、行高 18；按钮 40 / 圆角 12，Cancel 在左、主动作在右。
 * 预览：`docs/tvos/verify/S13-mobile/preview-mobile-dialogs.html`
 */

enum class MobileDialogButtonStyle { Primary, Secondary, Danger, DangerSolid }

@Composable
fun MobileDialogButton(
    text: String,
    modifier: Modifier = Modifier,
    style: MobileDialogButtonStyle = MobileDialogButtonStyle.Secondary,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = rememberMobileColors()
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        !enabled -> c.fill.copy(alpha = 0.5f)
        style == MobileDialogButtonStyle.Primary -> c.sel
        style == MobileDialogButtonStyle.DangerSolid -> c.danger
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> c.text2
        style == MobileDialogButtonStyle.Primary -> c.selFg
        style == MobileDialogButtonStyle.DangerSolid -> Color.White
        style == MobileDialogButtonStyle.Danger -> c.danger
        else -> c.text
    }
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (style == MobileDialogButtonStyle.Secondary || style == MobileDialogButtonStyle.Danger) {
                    Modifier.border(1.dp, c.line2, shape)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** 弹窗卡片本体：标题 + 可选说明 + 可选内容 + 按钮行。 */
@Composable
fun MobileDialogCard(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    val c = rememberMobileColors()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.line),
        modifier = modifier.fillMaxWidth().widthIn(max = 340.dp),
    ) {
        Column(
            Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.text,
                textAlign = TextAlign.Center,
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = c.text2,
                    textAlign = TextAlign.Center,
                )
            }
            if (content != null) {
                Spacer(Modifier.height(14.dp))
                content()
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = actions,
            )
        }
    }
}

/** 确认弹窗：destructive=true 时确认按钮为实色红（删除/清除）。 */@Composable
fun MobileConfirmDialog(
    title: String,
    confirmText: String,
    cancelText: String,
    message: String? = null,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().padding(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            MobileDialogCard(title = title, message = message) {
                MobileDialogButton(
                    text = cancelText,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                MobileDialogButton(
                    text = confirmText,
                    modifier = Modifier.weight(1f),
                    style = if (destructive) {
                        MobileDialogButtonStyle.DangerSolid
                    } else {
                        MobileDialogButtonStyle.Primary
                    },
                    onClick = onConfirm,
                )
            }
        }
    }
}

/**
 * 二维码弹窗（移动端）：标题 + 说明 + 二维码 + 关闭。
 * 替代共享的 `PanQrDialog`（那套是 TV 的 AppDialog 外观）。
 */
@Composable
fun MobileQrDialog(
    title: String,
    message: String,
    content: String,
    closeText: String,
    onClose: () -> Unit,
) {
    val image = androidx.compose.runtime.remember(content) {
        when {
            content.isBlank() -> null
            com.onefilm.android.tv.compose.bridge.QrCodes.isImage(content) ->
                com.onefilm.android.tv.compose.bridge.QrCodes.bitmapFromDataUri(content)
                    ?.asImageBitmap()
            else -> com.onefilm.android.tv.compose.bridge.QrCodes.bitmap(content)
                ?.asImageBitmap()
        }
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().padding(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            MobileDialogCard(
                title = title,
                message = message,
                content = {
                    if (image != null) {
                        androidx.compose.foundation.Image(
                            bitmap = image,
                            contentDescription = null,
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White),
                        )
                    }
                },
            ) {
                MobileDialogButton(
                    text = closeText,
                    modifier = Modifier.weight(1f),
                    style = MobileDialogButtonStyle.Primary,
                    onClick = onClose,
                )
            }
        }
    }
}
