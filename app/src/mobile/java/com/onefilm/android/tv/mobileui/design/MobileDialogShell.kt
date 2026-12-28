package com.onefilm.android.tv.mobileui.design

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import com.onefilm.android.tv.compose.design.component.AppDialog

/**
 * 手机端竖屏弹窗容器外壳（MobileDialog 容器）。
 *
 * 复用统一弹窗的表单/按钮结构与配色，但不套用 TV 1920 画布缩放（useTvCanvas=false），
 * 使用宿主原生手机密度与宽度，按钮原生触控高度、自动加 imePadding 防键盘遮挡。
 * TV/LITE 仍走默认 useTvCanvas=true，完全隔离互不影响。
 */
@Composable
fun MobileDialogShell(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppDialog(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        actions = actions,
        content = content,
        useTvCanvas = false,
    )
}
