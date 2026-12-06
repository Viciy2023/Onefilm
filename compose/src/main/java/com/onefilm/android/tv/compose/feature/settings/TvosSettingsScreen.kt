package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFocusStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.bridge.AiSubtitleStyle
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.design.tvos.TvosInfoCard
import com.onefilm.android.tv.compose.design.tvos.TvosLanguageSample
import com.onefilm.android.tv.compose.design.tvos.TvosOptionGrid
import com.onefilm.android.tv.compose.design.tvos.TvosPanel
import com.onefilm.android.tv.compose.design.tvos.TvosPosterPreview
import com.onefilm.android.tv.compose.design.tvos.TvosPreviewHint
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedControl
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedWrap
import com.onefilm.android.tv.compose.design.tvos.TvosSplashPreview
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosThemePreview
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.tvosText
import com.onefilm.android.tv.compose.design.tvos.TvosWallpaperCards
import kotlinx.coroutines.delay

/**
 * S4.0：设置面板三栏骨架。
 *
 * 左：11 分类；中：当前分类全部设置项；右：当前项设置区。
 * 本阶段开关/选择为本地状态，地址/动作/信息/模型/网盘在 S4.x 接线到 SettingsDataSource。
 */
private enum class TvosSettingType { Switch, Choice, Url, Action, Info, Model, Space }private data class TvosSettingItem(
    val label: String,
    val type: TvosSettingType,
    val value: String = "",
    val options: List<String> = emptyList(),
    val on: Boolean = false,
)

private data class TvosSettingCategory(
    val title: String,
    val icon: ImageVector,
    val items: List<TvosSettingItem>,
)

private val CATALOG: List<TvosSettingCategory> = listOf(
    TvosSettingCategory("网络接口", Icons.Outlined.Public, listOf(
        TvosSettingItem("点播接口", TvosSettingType.Url),
        TvosSettingItem("直播接口", TvosSettingType.Url),
        TvosSettingItem("EPG 接口", TvosSettingType.Url),
        TvosSettingItem("壁纸接口", TvosSettingType.Url),
        TvosSettingItem("弹幕 API", TvosSettingType.Url),
        TvosSettingItem("MTranServer字幕接口", TvosSettingType.Url),
        TvosSettingItem("AI字幕模型接口", TvosSettingType.Url),
    )),
    TvosSettingCategory("系统与外观", Icons.Outlined.Palette, listOf(
        TvosSettingItem("启动页", TvosSettingType.Choice, "点播界面", listOf("点播界面", "直播")),
        TvosSettingItem("界面语言", TvosSettingType.Choice, "简体中文", listOf("跟随系统", "简体中文", "繁體中文", "English", "Tiếng Việt", "ไทย")),
        TvosSettingItem("外观主题", TvosSettingType.Choice, "跟随系统", listOf("简约", "暗黑", "跟随系统")),
        TvosSettingItem("海报样式", TvosSettingType.Choice, "竖版（2:3）", listOf("竖版（2:3）", "横版（16:9）")),
        TvosSettingItem("壁纸切换", TvosSettingType.Choice, "纯色 1", emptyList()),
        TvosSettingItem("DoH", TvosSettingType.Choice, "跟随配置", emptyList()),
        TvosSettingItem("隐身模式", TvosSettingType.Switch, "不写入历史与缓存", on = false),
    )),
    TvosSettingCategory("AI字幕", Icons.Outlined.AutoAwesome, listOf(
        TvosSettingItem("实时识别", TvosSettingType.Switch, "识别播放中的语音并显示为字幕", on = true),
        TvosSettingItem("识别语言", TvosSettingType.Choice, "普通话", listOf("普通话", "英语", "德语", "法语", "西班牙语", "韩语", "俄语", "粤语", "日语")),
        TvosSettingItem("识别模型", TvosSettingType.Model, "已装 2 / 11"),
        TvosSettingItem("字幕翻译", TvosSettingType.Switch, "把外语识别结果翻译成简体中文", on = true),
        TvosSettingItem("翻译服务", TvosSettingType.Choice, "MTranServer", listOf("有道翻译", "MTranServer", "大模型", "腾讯翻译", "Bing翻译")),
        TvosSettingItem("字幕样式", TvosSettingType.Choice, "双语", listOf("双语", "仅译文")),
        TvosSettingItem("思考模式", TvosSettingType.Switch, "仅 DeepSeek 系模型生效", on = false),
        TvosSettingItem("上下文", TvosSettingType.Switch, "把前两句识别结果一起送给模型作参考", on = false),
        TvosSettingItem("测试翻译", TvosSettingType.Action, "测试连接与返回"),
        TvosSettingItem("字幕位置", TvosSettingType.Choice, "0 dp", listOf("-40", "-20", "0", "+20", "+40", "+60")),
        TvosSettingItem("字幕颜色", TvosSettingType.Choice, "白", listOf("白", "红", "绿", "黄", "随机")),
        TvosSettingItem("字幕大小", TvosSettingType.Choice, "1.0x", listOf("0.8x", "1.0x", "1.2x", "1.4x", "1.6x")),
        TvosSettingItem("描边样式", TvosSettingType.Choice, "阴影", listOf("阴影", "描边", "无")),
        TvosSettingItem("字幕加粗", TvosSettingType.Choice, "关闭", listOf("关闭", "开启")),
        TvosSettingItem("字幕字体", TvosSettingType.Choice, "默认", listOf("默认", "圆体", "衬线")),
    )),
    TvosSettingCategory("网盘", Icons.Outlined.Cloud, listOf(
        TvosSettingItem("家庭 NAS", TvosSettingType.Space, "WebDAV · https://nas.local:5006/"),
        TvosSettingItem("Alist 媒体库", TvosSettingType.Space, "Alist 网页 · https://alist.local/"),
        TvosSettingItem("移动硬盘", TvosSettingType.Space, "本地文件夹 · /storage/emulated/0/Movies"),
        TvosSettingItem("添加网盘", TvosSettingType.Space, "本地文件夹 / WebDAV / Alist 网页"),
    )),
    TvosSettingCategory("字幕", Icons.Outlined.Subtitles, listOf(
        TvosSettingItem("字幕位置", TvosSettingType.Choice, "0", listOf("-5", "0", "5", "10", "20")),
        TvosSettingItem("字幕颜色", TvosSettingType.Action, "白色"),
        TvosSettingItem("字幕描边", TvosSettingType.Choice, "1", listOf("0", "1", "2", "4")),
        TvosSettingItem("字幕大小", TvosSettingType.Choice, "1.0x", listOf("0.8x", "1.0x", "1.2x", "1.5x")),
        TvosSettingItem("字幕样式", TvosSettingType.Choice, "自定义", listOf("原始", "系统", "自定义")),
    )),
    TvosSettingCategory("弹幕", Icons.Outlined.ChatBubbleOutline, listOf(
        TvosSettingItem("显示弹幕", TvosSettingType.Switch, on = true),
        TvosSettingItem("弹幕加载", TvosSettingType.Switch, "从弹幕服务器加载弹幕", on = true),
        TvosSettingItem("自动搜索", TvosSettingType.Switch, "播放时按片名和集数自动匹配", on = true),
        TvosSettingItem("弹幕字号", TvosSettingType.Choice, "1.0x", listOf("0.8x", "1.0x", "1.2x", "1.5x")),
        TvosSettingItem("弹幕透明度", TvosSettingType.Choice, "25%", listOf("0%", "25%", "50%", "70%")),
        TvosSettingItem("弹幕速度", TvosSettingType.Choice, "8s", listOf("6s", "8s", "10s")),
        TvosSettingItem("滚动行数", TvosSettingType.Choice, "自动", listOf("自动", "4 行", "8 行", "12 行")),
        TvosSettingItem("弹幕样式", TvosSettingType.Choice, "描边", listOf("描边", "阴影", "投影", "无")),
        TvosSettingItem("弹幕颜色", TvosSettingType.Choice, "随机", listOf("默认", "白色", "随机", "彩色", "渐变")),
        TvosSettingItem("加粗", TvosSettingType.Switch, on = false),
        TvosSettingItem("顶部行数", TvosSettingType.Choice, "自动", listOf("自动", "1 行", "2 行", "3 行", "5 行")),
        TvosSettingItem("底部行数", TvosSettingType.Choice, "自动", listOf("自动", "1 行", "2 行", "3 行", "5 行")),
        TvosSettingItem("时间偏移", TvosSettingType.Choice, "0s", listOf("-2s", "-1s", "0s", "+1s", "+2s")),
        TvosSettingItem("同屏上限", TvosSettingType.Choice, "100", listOf("50", "100", "150", "200", "300")),
        TvosSettingItem("弹幕屏蔽词", TvosSettingType.Action, "未设置"),
    )),
    TvosSettingCategory("播放", Icons.Outlined.PlayCircleOutline, listOf(
        TvosSettingItem("广告过滤", TvosSettingType.Switch, "播放时自动跳过 m3u8 贴片广告", on = true),
        TvosSettingItem("播放引擎", TvosSettingType.Choice, "Exo", listOf("Exo", "MPV")),
        TvosSettingItem("后台播放", TvosSettingType.Choice, "后台", listOf("关闭", "后台", "PiP")),
        TvosSettingItem("缓冲区", TvosSettingType.Choice, "5 秒", listOf("1 秒", "2 秒", "5 秒", "10 秒")),
        TvosSettingItem("渲染方式", TvosSettingType.Choice, "Surface", listOf("Surface", "Texture")),
        TvosSettingItem("隧道解码", TvosSettingType.Switch, "由硬件隧道直接解码，需要 Surface 渲染", on = false),
        TvosSettingItem("Dolby Vision 输出", TvosSettingType.Action, "自动"),
        TvosSettingItem("播放超时", TvosSettingType.Action, "15 秒"),
    )),
    TvosSettingCategory("音频", Icons.Outlined.VolumeUp, listOf(
        TvosSettingItem("音频直通", TvosSettingType.Switch, "HDMI / 功放透传，仅 MPV 引擎生效", on = false),
        TvosSettingItem("音频偏软解", TvosSettingType.Switch, "软解优先使用 Audio 解码器", on = false),
        TvosSettingItem("视频偏软解", TvosSettingType.Switch, "软解优先使用 Video 解码器", on = false),
    )),
    TvosSettingCategory("搜索与预加载", Icons.Outlined.Search, listOf(
        TvosSettingItem("搜索线程", TvosSettingType.Choice, "24", listOf("12", "16", "24", "36", "48")),
        TvosSettingItem("参与搜索的站点", TvosSettingType.Action, "全部 31 个"),
        TvosSettingItem("开启预加载", TvosSettingType.Switch, "预加载总开关；关闭后不再提前加载下一集", on = true),
        TvosSettingItem("预加载下一集", TvosSettingType.Switch, "仅在 Exo 引擎下生效", on = true),
        TvosSettingItem("预加载线程", TvosSettingType.Choice, "2", listOf("1", "2", "3", "4")),
    )),
    TvosSettingCategory("存储与维护", Icons.Outlined.Storage, listOf(
        TvosSettingItem("缓存大小", TvosSettingType.Choice, "512 MB", listOf("128 MB", "256 MB", "512 MB", "1024 MB")),
        TvosSettingItem("历史保留天数", TvosSettingType.Choice, "30 天", listOf("7 天", "30 天", "60 天", "90 天")),
        TvosSettingItem("清除缓存", TvosSettingType.Action, "128.4 MB"),
        TvosSettingItem("导出诊断", TvosSettingType.Action, "写入 Download"),
        TvosSettingItem("自定义 UA", TvosSettingType.Action, "默认"),
        TvosSettingItem("重置 UA", TvosSettingType.Action, "清空自定义"),
        TvosSettingItem("检查更新", TvosSettingType.Switch, "关闭后将完全不再检查新版本", on = true),
        TvosSettingItem("强制升级", TvosSettingType.Switch, "检测到新版本后自动下载并强制更新", on = false),
    )),
    TvosSettingCategory("关于", Icons.Outlined.Info, listOf(
        TvosSettingItem("版本", TvosSettingType.Info, "0.1.57 (58)"),
        TvosSettingItem("最新版本", TvosSettingType.Info, "0.1.57"),
        TvosSettingItem("官方网址", TvosSettingType.Info, "https://film.onetv.de5.net/"),
        TvosSettingItem("联系我们", TvosSettingType.Action, "加入 Telegram 交流群"),
    )),
)

/** 地址项 → SettingsDataSource 的接口类型（-1 = EPG 专用接口）。 */
private fun addressTypeOf(label: String): Int = when (label) {
    "点播接口" -> 0
    "直播接口" -> 1
    "EPG 接口" -> -1
    "壁纸接口" -> 2
    "弹幕 API" -> 3
    "MTranServer字幕接口" -> 4
    "AI字幕模型接口" -> 5
    else -> Int.MIN_VALUE
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TvosSettingsScreen(initialCategory: Int = 0) {
    var themeMode by remember { androidx.compose.runtime.mutableIntStateOf(com.onefilm.android.tv.compose.design.ThemeController.mode) }
    val effectiveDark = when (themeMode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = effectiveDark) {
        val p = LocalTvosPalette.current
        val hostContext = androidx.compose.ui.platform.LocalContext.current
        // 语言切换会 recreate：用 rememberSaveable 保留当前分类/条目与区域，重建后回到原位置。
        var categoryIndex by androidx.compose.runtime.saveable.rememberSaveable {
            mutableIntStateOf(initialCategory.coerceIn(0, CATALOG.lastIndex))
        }
        var itemIndex by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
        val values = remember { mutableStateMapOf<String, String>() }
        val toggles = remember { mutableStateMapOf<String, Boolean>() }
        // 中栏值即时同步：设计 §3 要求「选项/开关 OK 后状态同步到中栏的值」，不等重启重读快照。
        val rowOverrides = remember { mutableStateMapOf<Int, String>() }
        var zone by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf("cats")
        }
        // 焦点真正进入右栏后才禁用左/中栏：禁用时若焦点还在列表行，会被导航列抢回（网盘分支复现）。
        val navFocus = remember { List(CATALOG.size) { FocusRequester() } }
        val itemFocus = remember { List(20) { FocusRequester() } }
        val detailFocus = remember { FocusRequester() }

        val category = CATALOG[categoryIndex]
        var snapshot by remember {
            androidx.compose.runtime.mutableStateOf(
                runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull(),
            )
        }
        val languageTags = remember { com.onefilm.android.tv.compose.bridge.LanguageBridge.tags() }
        val languageLabels = remember(languageTags) {
            languageTags.map { com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(it) }
        }
        val languageCurrentLabel = remember {
            com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(
                com.onefilm.android.tv.compose.bridge.LanguageBridge.current(),
            )
        }
        val dohOptions = remember { ComposeDependencies.tvosCatalog?.dohOptions().orEmpty() }
        val wallpaperOptions = remember { ComposeDependencies.tvosCatalog?.wallpaperOptions().orEmpty() }

        // ---- S4.3 AI 字幕状态 ----
        val aiBridge = ComposeDependencies.aiSubtitle
        val aiModelBridge = ComposeDependencies.aiModel
        val aiModelOptions = remember { ComposeDependencies.tvosCatalog?.aiModelOptions().orEmpty() }
        var aiEnabled by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.isEnabled() ?: false) }
        var aiLanguage by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.languageCode().orEmpty()) }
        // 设计只列 9 种语言（5+4），「精简」是独立小模型变体，不作为语言项展示。
        val aiLanguages = remember {
            aiBridge?.languageOptions().orEmpty().filterNot { it.label.contains("精简") }
        }
        var aiConfig by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.translationConfig()) }
        var aiStyle by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.subtitleStyle() ?: AiSubtitleStyle()) }
        var aiInstalled by remember { androidx.compose.runtime.mutableStateOf(aiModelBridge?.isInstalled() ?: false) }
        var aiTesting by remember { androidx.compose.runtime.mutableStateOf(false) }
        var aiTestResult by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var aiDownloadError by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var aiModelsRevision by remember { androidx.compose.runtime.mutableStateOf(0) }
        // ---- S4.4 网盘 ----
        var netdiskDrives by remember {
            androidx.compose.runtime.mutableStateOf<List<NetdiskDrive>>(emptyList())
        }
        var netdiskRevision by remember { androidx.compose.runtime.mutableStateOf(0) }
        var netdiskEditing by remember { androidx.compose.runtime.mutableStateOf<NetdiskDrive?>(null) }
        var pendingNetdiskDelete by remember { androidx.compose.runtime.mutableStateOf<NetdiskDrive?>(null) }
        var pendingModelDelete by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        val aiInstalledCodes = remember(aiModelsRevision, aiLanguage) {
            aiModelOptions.filter { option ->
                runCatching { aiModelBridge?.isInstalled(option.code) == true }.getOrDefault(false)
            }.map { it.code }.toSet()
        }

        val catalogItems = remember(
            categoryIndex, snapshot, languageLabels, dohOptions, wallpaperOptions,
            aiEnabled, aiLanguage, aiLanguages, aiConfig, aiStyle, aiInstalled, aiTesting,
        ) {
            category.items.map { item ->
                when {
                    categoryIndex == 2 -> when (item.label) {
                        "实时识别" -> item.copy(on = aiEnabled)
                        "识别语言" -> item.copy(
                            value = aiLanguages.firstOrNull { it.code == aiLanguage }?.label ?: "普通话",
                            options = aiLanguages.map { it.label },
                        )
                        "识别模型" -> item.copy(value = if (aiInstalled) "已安装" else "未安装")
                        "字幕翻译" -> item.copy(on = aiConfig?.enabled == true)
                        "翻译服务" -> item.copy(value = tvosAiProviderLabel(aiConfig?.provider ?: 0), options = TvosAiProviders)
                        "字幕样式" -> item.copy(
                            value = if ((aiConfig?.mode ?: 0) == 1) "仅译文" else "双语",
                            options = listOf("双语", "仅译文"),
                        )
                        "思考模式" -> item.copy(on = aiConfig?.thinking == true)
                        "上下文" -> item.copy(on = aiConfig?.context == true)
                        "字幕位置" -> item.copy(
                            value = tvosAiPositionLabel(aiStyle.offsetDp) + " dp",
                            options = TvosAiPositions.map { tvosAiPositionLabel(it) },
                        )
                        "字幕颜色" -> item.copy(
                            value = TvosAiColors.getOrElse(aiStyle.color) { "白" },
                            options = TvosAiColors,
                        )
                        "字幕大小" -> item.copy(
                            value = "%.1fx".format(aiStyle.sizeScale),
                            options = TvosAiSizes.map { "%.1fx".format(it) },
                        )
                        "描边样式" -> item.copy(
                            value = TvosAiStrokes.getOrElse(aiStyle.stroke) { "阴影" },
                            options = TvosAiStrokes,
                        )
                        "字幕加粗" -> item.copy(value = if (aiStyle.bold) "开启" else "关闭", options = listOf("关闭", "开启"))
                        "字幕字体" -> item.copy(
                            value = TvosAiFonts.getOrElse(aiStyle.font) { "默认" },
                            options = TvosAiFonts,
                        )
                        "测试翻译" -> item.copy(value = if (aiTesting) "测试中…" else "开始测试")
                        else -> item
                    }
                    categoryIndex == 1 -> when (item.label) {
                        "启动页" -> item.copy(value = if ((snapshot?.startupTarget ?: 0) == 1) "直播" else "点播界面")
                        "界面语言" -> item.copy(value = languageCurrentLabel, options = languageLabels)
                        "外观主题" -> item.copy(
                            value = listOf("简约", "暗黑", "跟随系统")[
                                (snapshot?.themeMode ?: 0).coerceIn(0, 2),
                            ],
                        )
                        "海报样式" -> item.copy(
                            value = if ((snapshot?.posterStyle ?: 0) == 1) "横版（16:9）" else "竖版（2:3）",
                        )
                        "壁纸切换" -> item.copy(
                            value = snapshot?.wallpaperLabel?.takeIf { it.isNotBlank() } ?: "纯色 1",
                            options = wallpaperOptions.map { it.label }.ifEmpty {
                                listOf("无壁纸", "纯色 1", "纯色 2", "纯色 3", "纯色 4", "网络壁纸")
                            },
                        )
                        "DoH" -> item.copy(
                            value = snapshot?.dohLabel?.takeIf { it.isNotBlank() } ?: "跟随配置",
                            options = listOf("跟随配置") + dohOptions.map { it.label },
                        )
                        "隐身模式" -> item.copy(on = snapshot?.incognito ?: false)
                        else -> item
                    }
                    else -> item
                }
            }
        }
        val netdiskItems = remember(netdiskDrives) {
            netdiskDrives.map { drive ->
                TvosSettingItem(
                    label = drive.name.ifBlank { netdiskTypeLabel(drive.type) },
                    type = TvosSettingType.Space,
                    value = netdiskAddressOf(drive),
                )
            } + TvosSettingItem(
                label = "添加网盘",
                type = TvosSettingType.Space,
                value = "本地文件夹 / WebDAV / Alist 网页",
            )
        }
        val items = if (categoryIndex == 3) netdiskItems else catalogItems
        val current = items[itemIndex.coerceIn(0, items.lastIndex)]
        val key = "$categoryIndex/$itemIndex"

        fun applyChoice(label: String, optionIndex: Int, option: String) {
            values[key] = option
            rowOverrides[categoryIndex * 100 + itemIndex] = option
            if (categoryIndex == 2) {
                val bridge = ComposeDependencies.aiSubtitle
                when (label) {
                    "识别语言" -> aiLanguages.getOrNull(optionIndex)?.let { language ->
                        runCatching { bridge?.setLanguage(language.code) }
                        aiLanguage = language.code
                        aiInstalled = runCatching { ComposeDependencies.aiModel?.isInstalled() == true }
                            .getOrDefault(false)
                        aiDownloadError = null
                    }
                    "翻译服务" -> {
                        runCatching { bridge?.setTranslationProvider(optionIndex) }
                        aiConfig = bridge?.translationConfig()
                        aiTestResult = null
                    }
                    "字幕样式" -> {
                        runCatching { bridge?.setSubtitleMode(optionIndex) }
                        aiConfig = bridge?.translationConfig()
                    }
                    "字幕位置" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle)
                            .copy(offsetDp = TvosAiPositions.getOrElse(optionIndex) { 0 })
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                    "字幕颜色" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle).copy(color = optionIndex)
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                    "字幕大小" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle)
                            .copy(sizeScale = TvosAiSizes.getOrElse(optionIndex) { 1f })
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                    "描边样式" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle).copy(stroke = optionIndex)
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                    "字幕加粗" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle).copy(bold = optionIndex == 1)
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                    "字幕字体" -> {
                        aiStyle = (bridge?.subtitleStyle() ?: aiStyle).copy(font = optionIndex)
                        runCatching { bridge?.setSubtitleStyle(aiStyle) }
                    }
                }
                return
            }
            if (categoryIndex != 1) return
            val ds = ComposeDependencies.settingsDataSource
            runCatching {
                when (label) {
                    "启动页" -> ds.setStartupTarget(optionIndex)
                    "界面语言" -> languageTags.getOrNull(optionIndex)?.let {
                        // 重建前把区域设为中栏，重建后焦点回到「界面语言」这一行。
                        zone = "items"
                        com.onefilm.android.tv.compose.bridge.LanguageBridge.apply(it)
                    }
                    "外观主题" -> {
                        ds.setThemeMode(optionIndex)
                        com.onefilm.android.tv.compose.design.ThemeController.apply(optionIndex)
                        themeMode = optionIndex
                    }
                    "海报样式" -> ds.setPosterStyle(optionIndex)
                    "壁纸切换" -> ds.setWallpaper(
                        wallpaperOptions.getOrNull(optionIndex)?.value ?: (optionIndex + 1),
                    )
                    "DoH" -> ds.setDoh(
                        if (optionIndex == 0) "" else dohOptions.getOrNull(optionIndex - 1)?.value.orEmpty(),
                    )
                }
            }
        }

        // ---- S4.2b 地址二屏状态 ----
        var addressLines by remember {
            androidx.compose.runtime.mutableStateOf<List<com.onefilm.android.tv.compose.bridge.ConfigLine>>(emptyList())
        }
        var depotLines by remember {
            androidx.compose.runtime.mutableStateOf<List<com.onefilm.android.tv.compose.bridge.ConfigLine>>(emptyList())
        }
        var depotTitle by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressName by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressUrl by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressKey by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressModel by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressLoading by remember { androidx.compose.runtime.mutableStateOf(false) }
        var addressMessage by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var addressMessageError by remember { androidx.compose.runtime.mutableStateOf(false) }
        var pendingDelete by remember {
            androidx.compose.runtime.mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigLine?>(null)
        }
        var pendingClearKey by remember { androidx.compose.runtime.mutableStateOf(false) }
        val dummyFocus = remember { FocusRequester() }
        var pushQr by remember {
            androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null)
        }

        fun reloadSnapshot() {
            snapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
        }

        /** 读当前项的真实线路与草稿；type = -1 表示 EPG。 */
        fun refreshAddress(type: Int) {
            val ds = ComposeDependencies.settingsDataSource
            addressMessage = null
            addressMessageError = false
            addressKey = ""
            fun syncRowValue() {
                val shown = when {
                    type == -1 && addressUrl.isBlank() -> "跟随直播接口"
                    addressUrl.isBlank() -> "未配置"
                    else -> addressUrl
                }
                rowOverrides[categoryIndex * 100 + itemIndex] = shown
            }
            if (type == -1) {
                val s = snapshot
                addressLines = s?.epgSaved.orEmpty().map { e ->
                    com.onefilm.android.tv.compose.bridge.ConfigLine(
                        name = e.name,
                        url = e.url,
                        current = e.current,
                        type = -1,
                    )
                }
                depotLines = emptyList()
                depotTitle = ""
                addressName = s?.epgName.orEmpty()
                addressUrl = s?.epgUrl.orEmpty()
                addressModel = ""
                syncRowValue()
            } else {
                addressLines = runCatching { ds.configLines(type) }.getOrDefault(emptyList())
                depotLines = if (type == 0) {
                    runCatching { ds.depotLines() }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                depotTitle = if (type == 0) runCatching { ds.depotName() }.getOrDefault("") else ""
                val current = addressLines.firstOrNull { it.current }
                addressName = current?.name.orEmpty()
                addressUrl = current?.url.orEmpty()
                addressModel = current?.model.orEmpty()
                syncRowValue()
            }
        }

        fun loadAddressLine(line: com.onefilm.android.tv.compose.bridge.ConfigLine) {
            val ds = ComposeDependencies.settingsDataSource
            if (line.type == -1) {
                ds.selectEpg(line.url)
                reloadSnapshot()
                refreshAddress(-1)
                addressMessage = "已切换到该 EPG 接口"
            } else if (line.type in 3..5) {
                ds.applyEndpointLine(line.type, line.url)
                reloadSnapshot()
                refreshAddress(line.type)
                addressMessage = "已切换到该接口"
            } else {
                addressLoading = true
                ds.loadConfig(line.type, line.url, line.name) { ok, msg ->
                    addressLoading = false
                    if (ok) {
                        reloadSnapshot()
                        refreshAddress(line.type)
                        addressMessage = msg.ifBlank { "已保存并加载" }
                    } else {
                        addressMessage = msg.ifBlank { "加载失败" }
                        addressMessageError = true
                    }
                }
            }
        }

        fun saveAddress(type: Int) {
            val ds = ComposeDependencies.settingsDataSource
            val name = addressName.trim()
            val url = addressUrl.trim()
            if (url.isEmpty()) {
                addressMessage = "地址不能为空"
                addressMessageError = true
                return
            }
            when (type) {
                -1 -> {
                    ds.saveEpg(name, url)
                    reloadSnapshot()
                    refreshAddress(-1)
                    addressMessage = "已保存"
                }
                3 -> {
                    ds.saveEndpointLine(3, name, url, "", "")
                    runCatching { com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate() }
                    reloadSnapshot()
                    refreshAddress(3)
                    addressMessage = "已保存"
                }
                4, 5 -> {
                    ds.saveEndpointLine(type, name, url, addressKey, if (type == 5) addressModel else "")
                    reloadSnapshot()
                    refreshAddress(type)
                    addressMessage = "已保存"
                }
                else -> {
                    addressLoading = true
                    ds.loadConfig(type, url, name) { ok, msg ->
                        addressLoading = false
                        if (ok) {
                            reloadSnapshot()
                            refreshAddress(type)
                            addressMessage = msg.ifBlank { "已保存并加载" }
                        } else {
                            addressMessage = msg.ifBlank { "保存失败" }
                            addressMessageError = true
                        }
                    }
                }
            }
        }

        fun deleteAddressLine(line: com.onefilm.android.tv.compose.bridge.ConfigLine) {
            val ds = ComposeDependencies.settingsDataSource
            if (line.type == -1) {
                ds.deleteEpg(line.url)
                reloadSnapshot()
                refreshAddress(-1)
                return
            }
            ds.deleteConfigLine(line.type, line.url)
            val wasCurrent = line.current
            reloadSnapshot()
            refreshAddress(line.type)
            // 删掉的是当前接口：切到剩余列表的第一条，避免直接变成「无接口」（与旧设置页一致）。
            if (wasCurrent && line.type in 0..2) {
                val next = runCatching { ds.configLines(line.type) }.getOrDefault(emptyList()).firstOrNull()
                if (next != null) loadAddressLine(next)
            }
        }

        val currentLabel = items[itemIndex.coerceIn(0, items.lastIndex)].label
        val currentAddressType = addressTypeOf(currentLabel)

        // 只在启动和增删后刷新；随分类切换刷新会让右栏重组、进入焦点丢一次。
        LaunchedEffect(netdiskRevision) {
            netdiskDrives = runCatching {
                ComposeDependencies.netdiskDataSource.listDrives()
            }.getOrDefault(emptyList())
        }

        LaunchedEffect(categoryIndex, itemIndex) {
            if (categoryIndex == 3) netdiskEditing = null
            if (addressTypeOf(currentLabel) != Int.MIN_VALUE) {
                refreshAddress(addressTypeOf(currentLabel))
                if (pushQr == null) {
                    pushQr = runCatching {
                        val ds = ComposeDependencies.settingsDataSource
                        ds.qrBitmap(ds.configPushUrl(), 640)
                    }.getOrNull()
                }
            }
        }

        // 网页端推送：地址/名称直接填进当前二屏草稿（与旧 ConfigScreen 行为一致）。
        LaunchedEffect(Unit) {
            com.onefilm.android.tv.compose.bridge.ServerEventBridge.settings.collect { pushed ->
                when (pushed.name) {
                    // 推送约定：#key / #model 写进密钥 / 模型字段（网页端一次只能推一对）。
                    "#key" -> if (pushed.text.isNotBlank()) addressKey = pushed.text
                    "#model" -> if (pushed.text.isNotBlank()) addressModel = pushed.text
                    else -> {
                        if (pushed.text.isNotBlank()) addressUrl = pushed.text
                        if (pushed.name.isNotBlank()) addressName = pushed.name
                    }
                }
            }
        }

        // 返回键必须一直拦截：输入法可见时先收键盘；否则再回退层级。
        // 交给 Activity 处理会直接退出 App（输入法不一定消费 Back）。
        val imeVisible = WindowInsets.isImeVisible
        val keyboardCtl = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        androidx.activity.compose.BackHandler(enabled = zone != "cats") {
            if (imeVisible) {
                runCatching { keyboardCtl?.hide() }
            } else if (zone == "detail") {
                zone = "items"
            } else {
                zone = "cats"
            }
        }

        LaunchedEffect(zone, categoryIndex, itemIndex) {
            android.util.Log.d("TvosFocus", "effect start zone=$zone")
            delay(30)
            runCatching {
                when (zone) {
                    "cats" -> navFocus[categoryIndex].requestFocus()
                    "items" -> itemFocus[itemIndex.coerceIn(0, itemFocus.lastIndex)].requestFocus()
                    "detail" -> detailFocus.requestFocus()
                }
            }
            // 右栏可能因为禁用左/中栏而重组一次，首次请求会丢；补一次重试。
            if (zone == "detail") {
                android.util.Log.d("TvosFocus", "effect requested, zone=$zone")
                delay(120)
                android.util.Log.d("TvosFocus", "effect retry, zone=$zone")
                runCatching { detailFocus.requestFocus() }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.canvas)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val key = event.key
                    when (zone) {
                        "cats" -> when (key) {
                            Key.DirectionUp -> {
                                categoryIndex = (categoryIndex - 1 + CATALOG.size) % CATALOG.size
                                itemIndex = 0
                                true
                            }
                            Key.DirectionDown -> {
                                categoryIndex = (categoryIndex + 1) % CATALOG.size
                                itemIndex = 0
                                true
                            }
                            Key.DirectionRight, Key.Enter, Key.DirectionCenter -> {
                                zone = "items"
                                itemIndex = 0
                                true
                            }
                            else -> false
                        }
                        "items" -> when (key) {
                            Key.DirectionUp -> {
                                itemIndex = (itemIndex - 1 + items.size) % items.size
                                true
                            }
                            Key.DirectionDown -> {
                                itemIndex = (itemIndex + 1) % items.size
                                true
                            }
                            Key.DirectionLeft -> {
                                zone = "cats"
                                true
                            }
                            Key.DirectionRight -> {
                                android.util.Log.d(
                                    "TvosFocus",
                                    "right zone=$zone label=${current.label} type=${current.type}",
                                )
                                // 显式把焦点交给右栏第一个控件：默认焦点搜索在分段控件上找不到目标。
                                if (
                                    current.type == TvosSettingType.Switch ||
                                    current.type == TvosSettingType.Choice ||
                                    current.type == TvosSettingType.Url ||
                                    current.type == TvosSettingType.Model ||
                                    current.type == TvosSettingType.Space ||
                                    (current.type == TvosSettingType.Action && current.label == "测试翻译")
                                ) {
                                    // 先把焦点交给右栏，再切换 zone：先禁用左/中栏会让当前焦点节点失效，
                                    // 焦点会回落到左栏，导致右键看起来没生效。
                                    runCatching { detailFocus.requestFocus() }
                                    android.util.Log.d("TvosFocus", "detail requested for ${current.label}")
                                    zone = "detail"
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                        // 右栏不拦截方向键：←→ 留给分段/网格内部移动；退出右栏用返回键。
                        "detail" -> false
                        else -> false
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 80.dp, vertical = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 左：分类
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    CATALOG.forEachIndexed { index, cat ->
                        val selected = index == categoryIndex
                        TvosFocusable(
                            modifier = Modifier.focusRequester(navFocus[index]),
                            selected = selected,
                            shape = RoundedCornerShape(13.dp),
                            selectedColor = p.sel,
                            onClick = { categoryIndex = index; itemIndex = 0; zone = "items" },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) p.label.copy(alpha = 0.16f) else p.icoBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(cat.icon, null, tint = p.icoFg, modifier = Modifier.size(19.dp))
                                }
                                Text(tvosText(cat.title), style = TvosType.value.copy(fontSize = 24.sp), color = Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // 中 + 右：一整块面板
                TvosPanel(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(Modifier.fillMaxSize()) {
                        // 中：设置项
                        Column(
                            modifier = Modifier
                                .width(560.dp)
                                .fillMaxHeight()
                                .background(p.sidebar)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                        ) {
                            items.forEachIndexed { index, item ->
                                val selected = index == itemIndex
                                TvosFocusable(
                                    modifier = Modifier.focusRequester(itemFocus[index]),
                                    selected = selected,
                                    shape = RoundedCornerShape(12.dp),
                                    selectedColor = p.sel,
                                    focusScale = 1.015f,
                                    onClick = { itemIndex = index; zone = "detail" },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(tvosText(item.label), style = TvosType.row, color = Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = tvosText(
                                                when (item.type) {
                                                    TvosSettingType.Switch ->
                                                        if (toggles["$categoryIndex/$index"] ?: item.on) "开启" else "关闭"
                                                    else -> rowOverrides[categoryIndex * 100 + index] ?: item.value
                                                },
                                            ),
                                            modifier = Modifier.widthIn(max = 240.dp),
                                            style = TvosType.value,
                                            color = p.label2,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.type == TvosSettingType.Choice || item.type == TvosSettingType.Url || item.type == TvosSettingType.Action) {
                                            Text("›", style = TvosType.value, color = p.label3)
                                        }
                                    }
                                }
                            }
                        }

                        // 右：设置区
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 36.dp, vertical = 30.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(
                                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(p.sel),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(category.icon, null, tint = p.icoFg, modifier = Modifier.size(28.dp))
                                }
                                Text(tvosText(current.label), style = TvosType.page, color = p.label)
                            }
                            Spacer(Modifier.height(10.dp))

                            when (current.type) {
                                TvosSettingType.Switch -> {
                                    if (current.value.isNotBlank()) {
                                        Text(current.value, style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(22.dp))
                                    }
                                    val on = toggles[key] ?: current.on
                                    TvosFocusable(
                                        modifier = Modifier.focusRequester(detailFocus),
                                        selected = false,
                                        shape = RoundedCornerShape(12.dp),
                                        baseColor = p.sel,
                                        onClick = {
                                            val next = !on
                                            toggles[key] = next
                                            rowOverrides[categoryIndex * 100 + itemIndex] = if (next) "开启" else "关闭"
                                            if (categoryIndex == 1 && current.label == "隐身模式") {
                                                runCatching { ComposeDependencies.settingsDataSource.setIncognito(next) }
                                            }
                                            if (categoryIndex == 2) {
                                                val bridge = ComposeDependencies.aiSubtitle
                                                when (current.label) {
                                                    "实时识别" -> {
                                                        runCatching {
                                                            ComposeDependencies.settingsDataSource.setAiSubtitleEnabled(next)
                                                        }
                                                        runCatching { bridge?.setEnabled(next) }
                                                        aiEnabled = next
                                                    }
                                                    "字幕翻译" -> {
                                                        runCatching { bridge?.setTranslationEnabled(next) }
                                                        aiConfig = bridge?.translationConfig()
                                                    }
                                                    "思考模式" -> {
                                                        runCatching { bridge?.setThinkingEnabled(next) }
                                                        aiConfig = bridge?.translationConfig()
                                                    }
                                                    "上下文" -> {
                                                        runCatching { bridge?.setContextEnabled(next) }
                                                        aiConfig = bridge?.translationConfig()
                                                    }
                                                }
                                            }
                                        },
                                    ) { focused ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 22.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(if (on) "已开启" else "已关闭", style = TvosType.value.copy(fontSize = 28.sp), modifier = Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .width(84.dp)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(24.dp))
                                                    // 关闭态不能直接用 p.track（12% 白）：焦点卡是白底，轨道会消失。
                                                    .background(if (on) p.green else Color(0xFF8E8E93).copy(alpha = if (focused) 0.55f else 0.4f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(3.dp)
                                                        .offset(x = if (on) 36.dp else 0.dp)
                                                        .size(42.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White),
                                                )
                                            }
                                        }
                                    }
                                    if (current.label == "隐身模式") {
                                        Spacer(Modifier.height(24.dp))
                                        TvosInfoCard(
                                            title = "隐身模式的影响",
                                            lines = listOf(
                                                "不写入播放历史、续播进度和浏览记录",
                                                "播放某条内容时会删除它的已有历史记录",
                                                "关闭后恢复正常记录",
                                            ),
                                        )
                                    }
                                    if (categoryIndex == 2) {
                                        val lines = when (current.label) {
                                            "实时识别" -> listOf(
                                                "播放时实时识别语音并叠加字幕",
                                                "关闭后立即停止识别，不再占用 CPU / 内存",
                                            )
                                            "字幕翻译" -> listOf(
                                                "识别结果会发送给所选翻译服务",
                                                "关闭后只显示原文，不发起任何翻译请求",
                                            )
                                            "思考模式" -> listOf(
                                                "仅对「大模型」翻译服务生效",
                                                "开启后返回更慢，但译文更稳定",
                                            )
                                            "上下文" -> listOf(
                                                "把前两句识别结果一起送给模型作参考",
                                                "适合长句和跨句语境",
                                            )
                                            else -> emptyList()
                                        }
                                        if (lines.isNotEmpty()) {
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(title = current.label + "说明", lines = lines)
                                        }
                                    }
                                }

                                TvosSettingType.Choice -> {
                                    val selectedValue = rowOverrides[categoryIndex * 100 + itemIndex]
                                        ?: values[key]
                                        ?: current.value
                                    if (current.label == "壁纸切换" && wallpaperOptions.isNotEmpty()) {
                                        TvosWallpaperCards(
                                            options = wallpaperOptions,
                                            selectedValue = wallpaperOptions.firstOrNull { it.label == selectedValue }?.value ?: -1,
                                            onSelect = { index ->
                                                wallpaperOptions.getOrNull(index)?.let { option ->
                                                    applyChoice(current.label, index, option.label)
                                                }
                                            },
                                            firstFocus = detailFocus,
                                        )
                                    } else if (current.label == "识别语言" && current.options.isNotEmpty()) {
                                        // 用户 2026-12-05 指定：9 种语言按分段样式排 5 + 4。
                                        TvosSegmentedWrap(
                                            options = current.options,
                                            selectedIndex = current.options.indexOf(selectedValue).coerceAtLeast(0),
                                            onSelect = { applyChoice(current.label, it, current.options[it]) },
                                            columns = 5,
                                            firstFocus = detailFocus,
                                        )
                                    } else if (current.options.isEmpty()) {
                                        Text(current.value, style = TvosType.value, color = p.label2)
                                    } else if (current.options.size <= 6) {
                                        TvosSegmentedControl(
                                            options = current.options,
                                            selectedIndex = current.options.indexOf(selectedValue).coerceAtLeast(0),
                                            onSelect = { applyChoice(current.label, it, current.options[it]) },
                                            firstFocus = detailFocus,
                                        )
                                    } else {
                                        TvosOptionGrid(
                                            options = current.options,
                                            selectedIndex = current.options.indexOf(selectedValue).coerceAtLeast(0),
                                            onSelect = { applyChoice(current.label, it, current.options[it]) },
                                            columns = if (current.options.size >= 8) 3 else 2,
                                            firstFocus = detailFocus,
                                        )
                                    }
                                    // 预览：接完一项立即补第三栏画面（教程 §8.6 / settings-tvos.md §15）。
                                    when (current.label) {
                                        "启动页" -> {
                                            Spacer(Modifier.height(24.dp))
                                            TvosSplashPreview(live = selectedValue == "直播")
                                        }
                                        "界面语言" -> {
                                            Spacer(Modifier.height(24.dp))
                                            val tag = languageTags.getOrNull(languageLabels.indexOf(selectedValue)).orEmpty()
                                            TvosLanguageSample(tag = tag)
                                        }
                                        "外观主题" -> {
                                            Spacer(Modifier.height(24.dp))
                                            TvosThemePreview(mode = current.options.indexOf(selectedValue).coerceAtLeast(0))
                                        }
                                        "海报样式" -> {
                                            Spacer(Modifier.height(24.dp))
                                            TvosPosterPreview(wide = selectedValue.startsWith("横"))
                                        }
                                        "DoH" -> {
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(
                                                title = "当前 DoH",
                                                lines = listOf(
                                                    "生效值：$selectedValue",
                                                    "写入后立即刷新 DNS，无需重启",
                                                    "列表来自接口配置（${dohOptions.size} 项），换接口会变",
                                                ),
                                            )
                                        }
                                        "翻译服务" -> {
                                            Spacer(Modifier.height(20.dp))
                                            TvosAiProviderPreview(
                                                provider = current.options.indexOf(selectedValue).coerceAtLeast(0),
                                            )
                                        }
                                        "字幕样式", "字幕位置", "字幕颜色", "字幕大小",
                                        "描边样式", "字幕加粗", "字幕字体" -> {
                                            // 样式类共用一个实时预览：改哪一项都能立刻看到字幕变化。
                                            Spacer(Modifier.height(20.dp))
                                            TvosAiStylePreview(style = aiStyle, mode = aiConfig?.mode ?: 0)
                                        }
                                    }
                                }

                                TvosSettingType.Model -> {
                                    TvosAiModelLibrary(
                                        options = aiModelOptions,
                                        currentCode = aiLanguage,
                                        installedCodes = aiInstalledCodes,
                                        downloadingCode = aiModelBridge?.downloadingCode?.value,
                                        progressPct = aiModelBridge?.progressPct?.value ?: 0,
                                        error = aiDownloadError,
                                        onDownload = { code ->
                                            aiDownloadError = null
                                            aiModelBridge?.download(
                                                code,
                                                onProgress = { _, _ -> },
                                                onDone = { ok, message ->
                                                    aiModelsRevision++
                                                    aiInstalled = aiModelBridge?.isInstalled(aiLanguage) == true
                                                    aiDownloadError = message
                                                    if (!ok && message == null) aiDownloadError = "下载失败"
                                                },
                                            )
                                        },
                                        onDelete = { code ->
                                            // 删当前语种模型会让 AI 字幕立即不可用，先弹确认；其它模型直接删。
                                            if (code == aiLanguage) {
                                                pendingModelDelete = code
                                            } else {
                                                runCatching { aiModelBridge?.delete(code) }
                                                aiModelsRevision++
                                            }
                                        },
                                        actionModifier = Modifier.focusRequester(detailFocus),
                                    )
                                }

                                TvosSettingType.Space -> {
                                    if (categoryIndex == 3) {
                                        val drive = netdiskDrives.getOrNull(itemIndex)
                                        val saveEdited: (NetdiskDrive) -> Unit = { edited ->
                                            runCatching {
                                                ComposeDependencies.netdiskDataSource.saveDrive(edited)
                                            }
                                            netdiskEditing = null
                                            netdiskRevision++
                                        }
                                        when {
                                            netdiskEditing != null || drive == null -> TvosNetdiskEditor(
                                                initial = netdiskEditing,
                                                onSave = saveEdited,
                                                onCancel = { netdiskEditing = null },
                                                firstFocus = detailFocus,
                                            )
                                            else -> TvosNetdiskDetail(
                                                drive = drive,
                                                address = netdiskAddressOf(drive),
                                                onOpen = {
                                                    android.util.Log.d(
                                                        "TvosFocus",
                                                        "open click id=${drive.id} hook=${ComposeDependencies.openNetdisk != null}",
                                                    )
                                                    runCatching {
                                                        val hook = ComposeDependencies.openNetdisk
                                                        if (hook != null) {
                                                            hook(drive.id)
                                                        } else {
                                                            // 调试设置页没有挂宿主导航时，自己带参数启动网盘页。
                                                            hostContext.startActivity(
                                                                android.content.Intent(
                                                                    hostContext,
                                                                    com.onefilm.android.tv.compose.host.ComposeMainActivity::class.java,
                                                                )
                                                                    .putExtra("netdiskDrive", drive.id)
                                                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                                            )
                                                        }
                                                    }
                                                },
                                                onEdit = { netdiskEditing = drive },
                                                onDelete = { pendingNetdiskDelete = drive },
                                                firstFocus = detailFocus,
                                            )
                                        }
                                    } else {
                                        Text(current.value, style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            "S4.x 接线：动作 / 信息 / 模型 / 网盘空间",
                                            style = TvosType.hint,
                                            color = p.label3,
                                        )
                                    }
                                }

                                TvosSettingType.Action -> {
                                    if (current.label == "测试翻译") {
                                        TvosAiTestSection(
                                            buttonModifier = Modifier.focusRequester(detailFocus),
                                            testing = aiTesting,
                                            result = aiTestResult,
                                            onTest = {
                                                val bridge = ComposeDependencies.aiSubtitle
                                                if (bridge == null) {
                                                    aiTestResult = "✗ 当前设备未启用 AI 字幕"
                                                } else {
                                                    aiTesting = true
                                                    aiTestResult = null
                                                    bridge.testTranslation { ok, detail ->
                                                        aiTesting = false
                                                        aiTestResult = (if (ok) "✓ " else "✗ ") + detail
                                                    }
                                                }
                                            },
                                        )
                                    } else {
                                        Text(current.value, style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            "S4.x 接线：动作 / 信息 / 模型 / 网盘空间",
                                            style = TvosType.hint,
                                            color = p.label3,
                                        )
                                    }
                                }

                                else -> {
                                    val addressType = addressTypeOf(current.label)
                                    if (addressType != Int.MIN_VALUE) {
                                        TvosAddressEditor(
                                            showKey = addressType == 4 || addressType == 5,
                                            showModel = addressType == 5,
                                            name = addressName,
                                            onNameChange = { addressName = it },
                                            url = addressUrl,
                                            onUrlChange = { addressUrl = it },
                                            key = addressKey,
                                            onKeyChange = { addressKey = it },
                                            model = addressModel,
                                            onModelChange = { addressModel = it },
                                            depotTitle = depotTitle,
                                            depotLines = depotLines,
                                            savedLines = addressLines,
                                            qrBitmap = pushQr,
                                            qrHint = "手机扫码打开配置页，可推送接口地址",
                                            loading = addressLoading,
                                            message = addressMessage,
                                            messageIsError = addressMessageError,
                                            saving = addressLoading,
                                            onLoadDepot = { line -> loadAddressLine(line) },
                                            onLoadSaved = { line -> loadAddressLine(line) },
                                            onDeleteSaved = { line -> pendingDelete = line },
                                            onSave = { saveAddress(addressType) },
                                            onCancel = {
                                                refreshAddress(addressType)
                                                zone = "items"
                                            },
                                            onBack = { zone = "items" },
                                            onClearKey = { pendingClearKey = true },
                                            firstFieldFocus = if (addressLines.isEmpty() && depotLines.isEmpty()) {
                                                detailFocus
                                            } else {
                                                dummyFocus
                                            },
                                            firstSavedFocus = if (addressLines.isNotEmpty()) detailFocus else dummyFocus,
                                            firstDepotFocus = if (addressLines.isEmpty() && depotLines.isNotEmpty()) {
                                                detailFocus
                                            } else {
                                                dummyFocus
                                            },
                                            readOnlyFields = ComposeDependencies.tvosAddressReadOnly,
                                        )
                                    } else {
                                        Text(current.value, style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            "S4.x 接线：动作 / 信息 / 模型 / 网盘空间",
                                            style = TvosType.hint,
                                            color = p.label3,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        pendingDelete?.let { line ->
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除线路",
                message = "删除「${line.name.ifBlank { line.url }}」？删除后不可恢复。",
                confirmLabel = "删除",
                onConfirm = {
                    pendingDelete = null
                    deleteAddressLine(line)
                },
                onDismiss = { pendingDelete = null },
            )
        }
        pendingNetdiskDelete?.let { drive ->
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除空间",
                message = "删除「${drive.name.ifBlank { netdiskTypeLabel(drive.type) }}」？只移除这个空间，不会删除网盘里的文件。",
                confirmLabel = "删除",
                onConfirm = {
                    pendingNetdiskDelete = null
                    runCatching { ComposeDependencies.netdiskDataSource.deleteDrive(drive.id) }
                    netdiskEditing = null
                    netdiskRevision++
                },
                onDismiss = { pendingNetdiskDelete = null },
            )
        }
        pendingModelDelete?.let { code ->
            val label = aiModelOptions.firstOrNull { it.code == code }?.label ?: code
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除当前模型",
                message = "删除「$label」后 AI 字幕将不可用，直到重新下载。确定删除？",
                confirmLabel = "删除",
                onConfirm = {
                    pendingModelDelete = null
                    runCatching { aiModelBridge?.delete(code) }
                    aiModelsRevision++
                    aiInstalled = aiModelBridge?.isInstalled(aiLanguage) == true
                },
                onDismiss = { pendingModelDelete = null },
            )
        }
        if (pendingClearKey) {
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "清除密钥",
                message = "清除这条线路已保存的密钥？",
                confirmLabel = "清除",
                onConfirm = {
                    pendingClearKey = false
                    val type = currentAddressType
                    if (type == 4 || type == 5) {
                        runCatching {
                            ComposeDependencies.settingsDataSource.clearEndpointKey(type, addressUrl.trim())
                        }
                    }
                    addressKey = ""
                    addressMessage = "密钥已清除"
                },
                onDismiss = { pendingClearKey = false },
            )
        }
    }
}
