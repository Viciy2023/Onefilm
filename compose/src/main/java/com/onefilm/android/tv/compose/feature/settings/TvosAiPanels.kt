package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.AiSubtitleStyle
import com.onefilm.android.tv.compose.bridge.TvosAiModelOption
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosAiSubtitlePreview
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosType

/** AI 字幕设置项的可选值（与 SettingsScreen 的旧实现保持一致）。 */
internal val TvosAiProviders = listOf("有道翻译", "MTranServer", "大模型", "腾讯翻译", "Bing翻译")
internal val TvosAiColors = listOf("白", "红", "绿", "黄", "随机")
internal val TvosAiSizes = listOf(0.8f, 1.0f, 1.2f, 1.4f, 1.6f)
internal val TvosAiPositions = listOf(-40, -20, 0, 20, 40, 60)
internal val TvosAiStrokes = listOf("阴影", "描边", "无")
internal val TvosAiFonts = listOf("默认", "圆体", "衬线")

internal fun tvosAiProviderLabel(index: Int): String = TvosAiProviders.getOrElse(index) { "有道翻译" }

internal fun tvosAiPositionLabel(dp: Int): String = if (dp > 0) "+$dp" else dp.toString()

/**
 * 模型库：11 个模型 + 当前语种模型的下载/删除。
 *
 * 宿主只暴露“当前语种”一个模型的下载与删除（AiModelBridge），
 * 所以行内只展示名称/体积/是否当前，操作按钮只针对当前语种，避免假装能单独下载别的模型。
 */
@Composable
fun TvosAiModelLibrary(
    options: List<TvosAiModelOption>,
    currentCode: String,
    installed: Boolean,
    downloading: Boolean,
    progressPct: Int,
    installedBytesLabel: String,
    error: String?,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Column(modifier = modifier.fillMaxWidth().widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.sel),
        ) {
            options.forEachIndexed { index, model ->
                val isCurrent = model.code == currentCode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = model.label,
                        style = TvosType.value.copy(fontSize = 20.sp),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = model.sizeLabel.ifBlank { "—" },
                        style = TvosType.hint.copy(fontSize = 16.sp),
                        color = p.label2,
                    )
                    if (isCurrent) {
                        Text(
                            text = if (installed) "已安装" else "未安装",
                            style = TvosType.hint.copy(fontSize = 15.sp),
                            color = if (installed) p.green else p.label3,
                            modifier = Modifier
                                .border(1.dp, if (installed) p.green else p.label3, RoundedCornerShape(9.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Text(
                            text = "当前",
                            style = TvosType.hint.copy(fontSize = 15.sp),
                            color = p.label2,
                        )
                    } else {
                        Text(
                            text = "—",
                            style = TvosType.hint.copy(fontSize = 15.sp),
                            color = p.label3,
                        )
                    }
                }
                if (index != options.lastIndex) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .height(1.dp)
                            .background(p.track),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    downloading -> "下载中 $progressPct%"
                    installed -> "当前语种已安装 · $installedBytesLabel"
                    else -> "当前语种未安装"
                },
                style = TvosType.hint.copy(fontSize = 16.sp),
                color = p.label2,
                modifier = Modifier.weight(1f),
            )
            TvosActionButton(
                modifier = actionModifier,
                text = when {
                    downloading -> "$progressPct%"
                    installed -> "删除模型"
                    else -> "下载模型"
                },
                onClick = { if (installed) onDelete() else onDownload() },
                enabled = !downloading,
                style = if (installed) TvosButtonStyle.Secondary else TvosButtonStyle.Primary,
            )
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = TvosType.hint.copy(fontSize = 15.sp), color = Color(0xFFFF453A))
        }
        Text(
            text = "识别语言决定下载哪一个模型；换语言后需要重新安装对应模型。",
            style = TvosType.hint.copy(fontSize = 14.sp),
            color = p.label3,
        )
    }
}

/** 测试翻译：按钮 + 结果（成功含译文与耗时）。 */
@Composable
fun TvosAiTestSection(
    testing: Boolean,
    result: String?,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Column(modifier = modifier.fillMaxWidth().widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "用固定英文样本测试当前翻译通道，不会改动正在播放的内容。",
            style = TvosType.hint.copy(fontSize = 16.sp),
            color = p.label2,
        )
        TvosActionButton(
            modifier = buttonModifier,
            text = if (testing) "测试中…" else "开始测试",
            onClick = onTest,
            enabled = !testing,
            style = TvosButtonStyle.Primary,
        )
        result?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = TvosType.hint.copy(fontSize = 16.sp),
                color = if (it.startsWith("✓")) p.label else Color(0xFFFF453A),
            )
        }
    }
}

/** 字幕样式预览：所有样式项共用一张实时预览。 */
@Composable
fun TvosAiStylePreview(
    style: AiSubtitleStyle,
    mode: Int,
    modifier: Modifier = Modifier,
) {
    TvosAiSubtitlePreview(style = style, mode = mode, modifier = modifier)
}
