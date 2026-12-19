package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosType

/** AI 字幕设置项的可选值（与 SettingsScreen 的旧实现保持一致）。 */
internal val TvosAiProviders = listOf("有道翻译", "MTranServer", "大模型", "腾讯翻译", "Bing翻译")

/**
 * 选项下标 → provider 值。
 *
 * 目前与下标一一对应（0/1/2/3/4），保留这张表是为了以后增删通道时：
 * 列表下标可以直接前移，而 provider 的持久化值不用变。
 */
internal val TvosAiProviderValues = listOf(0, 1, 2, 3, 4)
internal val TvosAiColors = listOf("白", "红", "绿", "黄", "随机")
internal val TvosAiSizes = listOf(0.8f, 1.0f, 1.2f, 1.4f, 1.6f)
internal val TvosAiPositions = listOf(
    -40, -20, 0, 20, 40, 60, 80, com.onefilm.android.tv.compose.bridge.AI_SUBTITLE_POSITION_CENTER,
)
internal val TvosAiStrokes = listOf("阴影", "描边", "无")
internal val TvosAiFonts = listOf("默认", "圆体", "衬线")

internal fun tvosAiProviderLabel(provider: Int): String =
    TvosAiProviders.getOrElse(TvosAiProviderValues.indexOf(provider)) { "有道翻译" }

internal fun tvosAiPositionLabel(dp: Int): String =
    com.onefilm.android.tv.compose.bridge.aiSubtitlePositionLabel(dp)

/** 带单位的展示值：数字后面补 dp，「居中」不补。 */
internal fun tvosAiPositionValue(dp: Int): String =
    if (dp == com.onefilm.android.tv.compose.bridge.AI_SUBTITLE_POSITION_CENTER) {
        tvosAiPositionLabel(dp)
    } else {
        tvosAiPositionLabel(dp) + " dp"
    }

/**
 * 模型库：全部语种模型（含精简变体）+ 当前语种模型的下载/删除。
 *
 * 宿主只暴露“当前语种”一个模型的下载与删除（AiModelBridge），
 * 所以行内只展示名称/体积/是否当前，操作按钮只针对当前语种，避免假装能单独下载别的模型。
 */
@Composable
fun TvosAiModelLibrary(
    options: List<TvosAiModelOption>,
    currentCode: String,
    installedCodes: Set<String>,
    downloadingCode: String?,
    progressPct: Int,
    error: String?,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 选择框占满「第三栏顶标题与下方说明行之间」的全部剩余高度（同网络接口的已保存线路框），
        // 模型行超出时只在框内上下滑动，由遥控器上下移动焦点自动带入。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(p.sel),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEachIndexed { index, model ->
                    val isCurrent = model.code == currentCode
                    val installed = model.code in installedCodes
                    val isDownloading = model.code == downloadingCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = model.label,
                            style = TvosType.value.copy(fontSize = 28.sp),
                            // 暗色主题下这里没有 TvosFocusable 提供 LocalContentColor，必须显式给白色。
                            color = p.label,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = model.sizeLabel.ifBlank { "—" },
                            style = TvosType.hint.copy(fontSize = 25.sp),
                            color = p.label2,
                        )
                        if (isCurrent) {
                            Text(
                                text = "当前",
                                style = TvosType.hint.copy(fontSize = 25.sp),
                                color = p.label2,
                                modifier = Modifier
                                    .border(1.dp, p.label3, RoundedCornerShape(9.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = when {
                                isDownloading -> "$progressPct%"
                                installed -> "已安装"
                                else -> "未安装"
                            },
                            style = TvosType.hint.copy(fontSize = 25.sp),
                            color = when {
                                isDownloading -> p.label
                                installed -> p.green
                                else -> p.label3
                            },
                            modifier = Modifier.widthIn(min = 44.dp),
                        )
                        // 每行一个独立按钮：未安装 → 下载；已安装 → 删除；下载中 → 进度。
                        TvosFocusable(
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(9.dp),
                            baseColor = if (installed) Color.Transparent else p.card,
                            onClick = {
                                if (isDownloading) return@TvosFocusable
                                if (installed) onDelete(model.code) else onDownload(model.code)
                            },
                            modifier = if (index == 0) actionModifier else Modifier,
                        ) { focused ->
                            Text(
                                text = when {
                                    isDownloading -> "$progressPct%"
                                    installed -> "删除"
                                    else -> "下载"
                                },
                                style = TvosType.hint.copy(fontSize = 25.sp),
                                color = when {
                                    isDownloading -> p.label2
                                    installed -> Color(0xFFFF453A)
                                    // 聚焦时底色反白，文字必须用反色，否则下载按钮会白字白底看不见。
                                    focused -> p.focusFg
                                    else -> p.label
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                    if (isDownloading) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 2.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.track),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((progressPct.coerceIn(0, 100) / 100f))
                                    .fillMaxHeight()
                                    .background(p.focus),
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
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = TvosType.hint.copy(fontSize = 25.sp), color = Color(0xFFFF453A))
        }
        Text(
            text = "每行独立下载/删除；「当前」是正在使用的识别语言模型。下载进度显示在该行。",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label3,
        )
    }
}

private data class AiProviderInfo(
    val name: String,
    val badge: String,
    val color: Color,
    val note: String,
)

/**
 * 翻译服务供应商预览：品牌色卡 + 名称 + 端点说明。
 *
 * 仓库里没有各家的官方 LOGO 素材，这里用品牌色 + 缩写徽章，避免伪造商标；
 * 拿到 LOGO 后只需替换徽章内容。
 */
@Composable
fun TvosAiProviderPreview(provider: Int, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    val info = when (provider) {
        1 -> AiProviderInfo(
            "MTranServer", "MT", Color(0xFF1E6FFF),
            "自建/局域网翻译服务，地址在「网络接口」里配置",
        )
        2 -> AiProviderInfo(
            "大模型", "AI", Color(0xFF6B4DFF),
            "OpenAI 兼容接口，需要地址、密钥与模型名",
        )
        3 -> AiProviderInfo(
            "腾讯翻译", "腾", Color(0xFF0052D9),
            "需要腾讯云翻译服务的密钥",
        )
        4 -> AiProviderInfo(
            "Bing 翻译", "Bing", Color(0xFF0F6CBD),
            "需要 Azure 翻译订阅密钥",
        )
        else -> AiProviderInfo(
            "有道翻译", "道", Color(0xFFE01F22),
            "公共端点，无需密钥；适合快速验证",
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.sel)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(info.color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                info.badge,
                style = TvosType.value.copy(fontSize = 30.sp),
                color = Color.White,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(info.name, style = TvosType.value.copy(fontSize = 30.sp), color = p.label)
            Text(info.note, style = TvosType.hint.copy(fontSize = 25.sp), color = p.label2)
        }
        Text(
            "当前",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label2,
            modifier = Modifier
                .border(1.dp, p.label3, RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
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
            style = TvosType.hint.copy(fontSize = 25.sp),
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
                style = TvosType.hint.copy(fontSize = 25.sp),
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
