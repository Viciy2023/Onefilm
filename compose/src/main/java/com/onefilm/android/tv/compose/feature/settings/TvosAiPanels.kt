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
    queuedCodes: List<String> = emptyList(),
    onCancelQueue: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val currentLabel = options.firstOrNull { it.code == currentCode }?.label ?: currentCode
    val installedCount = options.count { it.code in installedCodes }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 顶部状态卡（对齐确认预览）：当前使用语种 + 已安装数量，黑白灰浅底细边
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.icoBg)
                .border(1.dp, p.ring, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("当前：$currentLabel", style = TvosType.value.copy(fontSize = 22.sp), color = p.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("已安装 $installedCount / ${options.size}", style = TvosType.hint.copy(fontSize = 17.sp), color = p.label2)
            }
            Text("模型库", style = TvosType.hint.copy(fontSize = 17.sp), color = p.label2)
        }
        // 模型列表独立白框（weight(1f) 只在框内滚动，不挤占底部说明）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(p.card)
                .border(1.dp, p.ring, RoundedCornerShape(12.dp)),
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
                    val isQueued = !isDownloading && model.code in queuedCodes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = model.label,
                            style = TvosType.value.copy(fontSize = 22.sp),
                            color = p.label,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = model.sizeLabel.ifBlank { "—" },
                            style = TvosType.hint.copy(fontSize = 19.sp),
                            color = p.label2,
                        )
                        if (isCurrent) {
                            Text(
                                text = "当前",
                                style = TvosType.hint.copy(fontSize = 16.sp),
                                color = p.label,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(p.icoBg)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = when {
                                isDownloading -> "$progressPct%"
                                isQueued -> "排队中"
                                installed -> "已安装"
                                else -> "未安装"
                            },
                            style = TvosType.hint.copy(fontSize = 19.sp),
                            color = when {
                                isDownloading -> p.label
                                installed -> p.label2
                                else -> p.label3
                            },
                            modifier = Modifier.widthIn(min = 48.dp),
                        )
                        TvosFocusable(
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(8.dp),
                            baseColor = if (installed) p.card else p.icoBg,
                            focusBackground = p.focus,
                            focusForeground = p.focusFg,
                            onClick = {
                                if (isDownloading) return@TvosFocusable
                                if (isQueued) {
                                    // 已排队行再次点击取消排队：通过 onDownload 透传空或取消由调用方处理 -> 这里调用 onCancelQueue
                                    onCancelQueue(model.code)
                                    return@TvosFocusable
                                }
                                if (installed) onDelete(model.code) else onDownload(model.code)
                            },
                            modifier = if (index == 0) actionModifier else Modifier,
                        ) { focused ->
                            Text(
                                text = when {
                                    isDownloading -> "$progressPct%"
                                    isQueued -> "取消排队"
                                    installed -> "删除"
                                    else -> "下载"
                                },
                                style = TvosType.hint.copy(fontSize = 19.sp),
                                color = when {
                                    focused -> p.focusFg
                                    isDownloading -> p.label2
                                    installed -> Color(0xFFD70015)
                                    else -> p.label
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (isDownloading) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.track),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((progressPct.coerceIn(0, 100) / 100f))
                                    .fillMaxHeight()
                                    .background(p.label),
                            )
                        }
                    }
                    if (index != options.lastIndex) {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(p.sep),
                        )
                    }
                }
            }
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = TvosType.hint.copy(fontSize = 18.sp), color = Color(0xFFD70015))
        }
        Text(
            text = "每行独立下载/删除；「当前」是正在使用的识别语言模型。",
            style = TvosType.hint.copy(fontSize = 17.sp, lineHeight = 22.sp),
            color = p.label3,
        )
        Text(
            text = "各翻译服务支持的语种不同，具体支持列表请查看「翻译服务」设置项。",
            style = TvosType.hint.copy(fontSize = 17.sp, lineHeight = 22.sp),
            color = p.label3,
        )
    }
}

private data class AiProviderInfo(
    val name: String,
    val badge: String,
    val color: Color,
    val note: String,
    val languages: String,
)

/** 当前 App 支持翻译的 52 个语种（不含精简档；随语种目录同步维护）。 */
private val AiTranslationAllLanguages = listOf(
    "普通话", "粤语", "英语", "德语", "法语", "西班牙语", "葡萄牙语", "意大利语", "俄语", "韩语", "日语", "泰语", "越南语",
    "阿拉伯语", "印地语", "希伯来语", "土耳其语", "荷兰语", "瑞典语",
    "印尼语", "马来语", "菲律宾语", "乌尔都语", "孟加拉语", "波斯语", "缅甸语", "高棉语", "老挝语",
    "泰米尔语", "泰卢固语", "古吉拉特语", "马拉地语", "旁遮普语", "尼泊尔语", "僧伽罗语", "奥里亚语", "克什米尔语",
    "爪哇语", "巽他语", "普什图语", "维吾尔语", "哈萨克语", "乌兹别克语", "吉尔吉斯语", "蒙古语", "塔吉克语",
    "阿塞拜疆语", "巴什基尔语", "乌克兰语", "波兰语", "白俄罗斯语", "克罗地亚语",
)

private fun aiLanguageNames(excluded: Set<String> = emptySet()): String =
    AiTranslationAllLanguages.filterNot { it in excluded }.joinToString("、")

/**
 * 翻译服务供应商预览：品牌色卡 + 名称 + 端点说明 + 当前语种支持列表。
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
            "支持：" + aiLanguageNames(setOf("克什米尔语")) +
                "（Hy-MT3 大模型档共支持 102 种语言，当前除克什米尔语外均支持；Firefox 机器翻译档取决于服务端已下载的语言方向）",
        )
        2 -> AiProviderInfo(
            "大模型", "AI", Color(0xFF6B4DFF),
            "OpenAI 兼容接口，需要地址、密钥与模型名",
            "支持：无固定语种限制，取决于所配置的大模型；主流模型通常支持普通话、粤语、英语、德语、法语、西班牙语、葡萄牙语、意大利语、俄语、韩语、日语、泰语、越南语、阿拉伯语、印地语等常见语种，小语种效果以实际模型为准",
        )
        3 -> AiProviderInfo(
            "腾讯翻译", "腾", Color(0xFF0052D9),
            "公共端点，无需密钥",
            "支持：" + aiLanguageNames(
                setOf(
                    "瑞典语", "白俄罗斯语", "克罗地亚语", "尼泊尔语", "僧伽罗语", "旁遮普语", "奥里亚语",
                    "克什米尔语", "老挝语", "爪哇语", "巽他语", "普什图语", "乌兹别克语", "吉尔吉斯语",
                    "塔吉克语", "阿塞拜疆语", "巴什基尔语",
                ),
            ) + "（暂不支持上述其余语种）",
        )
        4 -> AiProviderInfo(
            "Bing 翻译", "Bing", Color(0xFF0F6CBD),
            "公共端点，无需密钥",
            "支持当前全部语种：" + aiLanguageNames(),
        )
        else -> AiProviderInfo(
            "有道翻译", "道", Color(0xFFE01F22),
            "公共端点，无需密钥；适合快速验证",
            "支持：" + aiLanguageNames(setOf("奥里亚语", "维吾尔语", "克什米尔语", "巴什基尔语")) +
                "（奥里亚语、维吾尔语、克什米尔语、巴什基尔语暂不支持）",
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.sel)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.Top,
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
            Text(
                text = "支持翻译语言",
                style = TvosType.hint.copy(fontSize = 21.sp, lineHeight = 26.sp),
                color = p.label3,
            )
            Text(
                text = info.languages,
                style = TvosType.hint.copy(fontSize = 21.sp, lineHeight = 27.sp),
                color = p.label2,
            )
        }
        Text(
            "当前",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label2,
            modifier = Modifier
                .padding(top = 4.dp)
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
