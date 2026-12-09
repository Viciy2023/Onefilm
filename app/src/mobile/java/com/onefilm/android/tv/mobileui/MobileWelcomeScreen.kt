package com.onefilm.android.tv.mobileui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.R
import com.onefilm.android.tv.mobileui.design.MobileButton
import com.onefilm.android.tv.mobileui.design.MobileButtonStyle
import com.onefilm.android.tv.mobileui.design.rememberMobileColors
import com.onefilm.android.tv.compose.R as ComposeR

/**
 * 首页无接口 / 加载失败时的欢迎页：移植 TV 的 `TvEmptyState` 结构
 * （字标 → 小标题 → 标题 → 说明 → 主次操作 → 底部提示），字号按 MOBILE 层级重排。
 *
 * 预览：`docs/tvos/verify/S13-mobile/preview-mobile-welcome.html`
 */
@Composable
fun MobileWelcomeScreen(
    errorMessage: String? = null,
    onOpenConfig: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = rememberMobileColors()
    val isError = !errorMessage.isNullOrBlank()
    val eyebrow = if (isError) {
        stringResource(R.string.mobile_home_error_eyebrow)
    } else {
        stringResource(ComposeR.string.home_welcome_eyebrow)
    }
    val title = if (isError) {
        stringResource(R.string.mobile_home_error_title)
    } else {
        stringResource(ComposeR.string.home_welcome_title)
    }
    val body = if (isError) {
        errorMessage.orEmpty().ifBlank { stringResource(R.string.mobile_home_error_desc) }
    } else {
        stringResource(ComposeR.string.home_welcome_body)
    }
    val footer = if (isError) {
        stringResource(R.string.mobile_home_error_footer)
    } else {
        stringResource(ComposeR.string.home_welcome_footer)
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 30.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 七彩字标：与 TV 无接口首页同一个 `mark_onefilm` 资源
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(ComposeR.drawable.mark_onefilm),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.height(84.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = eyebrow,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            color = colors.text3,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = body,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.text2,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MobileButton(
                text = stringResource(ComposeR.string.home_action_config),
                onClick = onOpenConfig,
            )
            MobileButton(
                text = stringResource(ComposeR.string.home_action_retry),
                style = MobileButtonStyle.Secondary,
                onClick = onRetry,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = footer,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = colors.text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
    }
}
