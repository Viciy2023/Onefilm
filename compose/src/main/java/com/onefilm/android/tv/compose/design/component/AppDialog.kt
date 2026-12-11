package com.onefilm.android.tv.compose.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosTheme

/**
 * App 统一弹窗层：所有功能弹窗都走这里（网盘扫码 / 表单 / Emby / 设置等）。
 *
 * 2026-12-07 起与 tvOS 弹窗统一：panel 底色、20dp 圆角、1dp 描边、42% 遮罩、
 * 34sp 标题、20sp 副标题、按钮行 16dp 间距。颜色随 App 主题（简约 / 暗黑 / 跟随系统）。
 *
 * 高度用 BoxWithConstraints 的可用高度来限制（TvosTheme 会缩放 density，
 * 不能用 screenHeightDp，否则卡片会被裁掉一半）。
 */
@Composable
fun AppDialog(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val config = LocalConfiguration.current
    val touch = config.screenWidthDp < 600
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        val density = LocalDensity.current
        val shape = RoundedCornerShape(20.dp)
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            CompositionLocalProvider(
                LocalTvosPalette provides p,
                LocalDensity provides density,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.24f))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BoxWithConstraints(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val maxCardHeight = maxHeight * 0.96f
                        Column(
                            Modifier
                                .widthIn(max = if (touch) 440.dp else 760.dp)
                                .fillMaxWidth(if (touch) 0.92f else 0.62f)
                                .heightIn(max = maxCardHeight)
                                .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha), shape)
                                .border(1.dp, p.ring, shape)
                                .padding(horizontal = 32.dp, vertical = 30.dp),
                        ) {
                            Text(
                                text = title,
                                fontSize = 28.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.label,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = subtitle,
                                    fontSize = 20.sp,
                                    lineHeight = 28.sp,
                                    color = p.label2,
                                )
                            }
                            Column(
                                Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                content()
                            }
                            if (actions != null) {
                                Spacer(Modifier.height(24.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    content = actions,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
