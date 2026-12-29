package com.onefilm.android.tv.mobileui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.R as AppR
import com.onefilm.android.tv.mobileui.design.MobileDialogButton
import com.onefilm.android.tv.mobileui.design.MobileDialogButtonStyle
import com.onefilm.android.tv.mobileui.design.MobileDialogCard
import com.onefilm.android.tv.mobileui.design.rememberMobileColors

/**
 * 手机端更新弹窗（竖屏 / 触控），使用统一弹窗卡片。
 *
 * `force = true` 时不提供任何关闭入口：返回键、点击外部、「稍后」按钮全部禁用，
 * 必须下载安装后才能继续使用。
 */
@Composable
fun MobileUpdateDialog(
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
    val percent = progress.coerceIn(0, 100)
    val colors = rememberMobileColors()
    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier.fillMaxSize().padding(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            MobileDialogCard(
                title = stringResource(R.string.app_update_title, version),
                content = {
                    Column(Modifier.fillMaxWidth()) {
                        if (force) {
                            Text(
                                text = stringResource(R.string.app_update_force),
                                fontSize = 13.sp,
                                color = colors.danger,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        if (notes.isNotBlank()) {
                            Text(
                                text = notes,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = colors.text2,
                                modifier = Modifier
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        if (downloading) {
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.app_update_downloading, percent),
                                fontSize = 12.sp,
                                color = colors.text2,
                            )
                        }
                        if (!error.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(text = error, fontSize = 13.sp, color = colors.danger)
                        }
                    }
                },
            ) {
                if (canDismiss) {
                    MobileDialogButton(
                        text = stringResource(R.string.app_update_later),
                        modifier = Modifier.weight(1f),
                        enabled = !downloading,
                        onClick = onDismiss,
                    )
                }
                MobileDialogButton(
                    text = if (installReady) stringResource(AppR.string.mobile_update_reopen_apk) else stringResource(R.string.app_update_now),
                    modifier = Modifier.weight(1f),
                    style = MobileDialogButtonStyle.Primary,
                    enabled = !downloading,
                    onClick = onConfirm,
                )
            }
        }
    }
}
