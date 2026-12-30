package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosTextEditDialog
import com.onefilm.android.tv.compose.design.tvos.TvosSearchSitesInline
import com.onefilm.android.tv.compose.design.tvos.TvosFocusStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.bridge.AiLanguageGroups
import com.onefilm.android.tv.compose.bridge.AiSubtitleStyle
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.design.tvos.TvosAboutPreview
import com.onefilm.android.tv.compose.design.tvos.TvosChannelPreview
import com.onefilm.android.tv.compose.design.tvos.TvosUpdateNotesCard
import com.onefilm.android.tv.compose.bridge.releaseVersionNewer
import com.onefilm.android.tv.compose.design.component.PanTextField
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosDanmakuPreview
import com.onefilm.android.tv.compose.design.tvos.TvosInfoCard
import com.onefilm.android.tv.compose.design.tvos.TvosLanguageSample
import com.onefilm.android.tv.compose.design.tvos.TvosOptionGrid
import com.onefilm.android.tv.compose.design.tvos.TvosPanel
import com.onefilm.android.tv.compose.design.tvos.TvosPosterPreview
import com.onefilm.android.tv.compose.design.tvos.TvosPreviewHint
import com.onefilm.android.tv.compose.design.tvos.TvosQrPreview
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedControl
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedWrap
import com.onefilm.android.tv.compose.design.tvos.TvosSplashPreview
import com.onefilm.android.tv.compose.design.tvos.TvosStoragePreview
import com.onefilm.android.tv.compose.design.tvos.TvosSubtitlePreview
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosThemePreview
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.tvosText
import com.onefilm.android.tv.compose.design.tvos.TvosWallpaperCards
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap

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
        TvosSettingItem("主题透明度", TvosSettingType.Choice, "92%", emptyList()),
        TvosSettingItem("壁纸切换", TvosSettingType.Choice, "纯色 1", emptyList()),
        TvosSettingItem("DoH", TvosSettingType.Choice, "跟随配置", emptyList()),
        TvosSettingItem("隐身模式", TvosSettingType.Switch, "不写入历史与缓存", on = false),
        TvosSettingItem("流畅模式", TvosSettingType.Switch, "降低阴影与缩放开销", on = true),
        TvosSettingItem("DLNA 投屏接收", TvosSettingType.Switch, "允许手机向本机投屏", on = false),
        TvosSettingItem("跨端配置迁移", TvosSettingType.Action, "导入/导出非敏感配置包"),
        TvosSettingItem("跨端数据同步", TvosSettingType.Action, "同步进度与收藏"),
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
        TvosSettingItem("字幕位置", TvosSettingType.Choice, "0 dp", listOf("-40", "-20", "0", "+20", "+40", "+60", "+80", "居中")),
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
        TvosSettingItem("字幕颜色", TvosSettingType.Choice, "白", listOf("白", "黄", "青", "绿", "橙")),
        TvosSettingItem("字幕搜索 Token", TvosSettingType.Action, "未设置"),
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
        TvosSettingItem("直播频道收藏", TvosSettingType.Switch, "关闭后直播底栏不显示收藏、频道列表不显示收藏组", on = true),
        TvosSettingItem("播放引擎", TvosSettingType.Choice, "Exo", listOf("Exo", "MPV")),
        TvosSettingItem("MPV gpu-next", TvosSettingType.Switch, "启用 MPV gpu-next 渲染器（需 MPV 引擎）", on = false),
        TvosSettingItem("Vulkan 渲染", TvosSettingType.Switch, "MPV 优先使用 Vulkan（需设备支持 Vulkan 1.2）", on = false),
        TvosSettingItem("后台播放", TvosSettingType.Choice, "后台", listOf("关闭", "后台", "PiP")),
        TvosSettingItem("缓冲区", TvosSettingType.Choice, "5 秒", listOf("1 秒", "2 秒", "5 秒", "10 秒")),
        TvosSettingItem("渲染方式", TvosSettingType.Choice, "Surface", listOf("Surface", "Texture")),
        TvosSettingItem("隧道解码", TvosSettingType.Switch, "由硬件隧道直接解码，需要 Surface 渲染", on = false),
        TvosSettingItem("Dolby Vision 输出", TvosSettingType.Choice, "自动", listOf("自动", "强制支持", "强制不支持")),
        TvosSettingItem("播放超时", TvosSettingType.Choice, "15 秒", listOf("5 秒", "10 秒", "15 秒", "30 秒", "60 秒")),
    )),
    TvosSettingCategory("音频", Icons.Outlined.VolumeUp, listOf(
        TvosSettingItem("音频直通", TvosSettingType.Switch, "HDMI / 功放透传 AC3/EAC3/DTS，开启后音效不可用", on = false),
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
        TvosSettingItem("渠道", TvosSettingType.Info, "—"),
        TvosSettingItem("官方网址", TvosSettingType.Info, "https://film.onetv.de5.net/"),
        TvosSettingItem("GitHub 项目", TvosSettingType.Info, "https://github.com/Viciy2023/Onefilm"),
        TvosSettingItem("联系我们", TvosSettingType.Info, "加入 Telegram 交流群"),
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
fun TvosSettingsScreen(initialCategory: Int = 0, onConfigChanged: () -> Unit = {}) {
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
        val pendingSettingsCat = com.onefilm.android.tv.compose.bridge.ComposeDependencies.pendingSettingsCategory.value
        androidx.compose.runtime.LaunchedEffect(pendingSettingsCat) {
            if (pendingSettingsCat != null) {
                categoryIndex = pendingSettingsCat.coerceIn(0, CATALOG.lastIndex)
                itemIndex = 0
                zone = "items"
                com.onefilm.android.tv.compose.bridge.ComposeDependencies.pendingSettingsCategory.value = null
            }
        }
        // 焦点真正进入右栏后才禁用左/中栏：禁用时若焦点还在列表行，会被导航列抢回（网盘分支复现）。
        val navFocus = remember { List(CATALOG.size) { FocusRequester() } }
        val itemFocus = remember { List(20) { FocusRequester() } }
        val detailFocus = remember { FocusRequester() }
        val updateCheckFocus = remember { FocusRequester() }

        // 「网盘」设置项已从设置面板移除（索引 3 跳过）；AI字幕（索引 2）仅在注入 aiSubtitle bridge 时显示（LITE 不显示）。
        val aiFeatureAvailable = ComposeDependencies.aiSubtitle != null
        val mpvFeatureAvailable = remember {
            runCatching { ComposeDependencies.settingsDataSource.isMpvAvailable() }.getOrDefault(true)
        }
        val navCategories = remember(aiFeatureAvailable) {
            CATALOG.withIndex().filter { it.index != 3 && (it.index != 2 || aiFeatureAvailable) }
        }
        LaunchedEffect(categoryIndex) {
            if (categoryIndex == 3 || (categoryIndex == 2 && !aiFeatureAvailable)) categoryIndex = 0
        }
        val category = CATALOG[categoryIndex]
        var snapshot by remember {
            androidx.compose.runtime.mutableStateOf(
                // 进程内缓存优先：进入设置不应该每次都重新读盘（真机实测约 2s）。
                TvosSettingsCache.snapshot
                    ?: runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull(),
            )
        }
        LaunchedEffect(snapshot) { if (snapshot != null) TvosSettingsCache.snapshot = snapshot }
        val languageTags = remember { com.onefilm.android.tv.compose.bridge.LanguageBridge.tags() }
        val languageLabels = remember(languageTags) {
            languageTags.map { com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(it) }
        }
        val languageCurrentLabel = remember {
            com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(
                com.onefilm.android.tv.compose.bridge.LanguageBridge.current(),
            )
        }
        val dohOptions = remember(snapshot?.configUrl) { ComposeDependencies.tvosCatalog?.dohOptions().orEmpty() }
        val wallpaperOptions = remember { ComposeDependencies.tvosCatalog?.wallpaperOptions().orEmpty() }
        // ---- S4.3 AI 字幕状态 ----
        val aiBridge = ComposeDependencies.aiSubtitle
        val aiModelBridge = ComposeDependencies.aiModel
        val aiModelOptions = remember { ComposeDependencies.tvosCatalog?.aiModelOptions().orEmpty() }
        var aiEnabled by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.isEnabled() ?: false) }
        var aiLanguage by remember { androidx.compose.runtime.mutableStateOf(aiBridge?.languageCode().orEmpty()) }
        // 精简模型是独立小模型变体（label 本地化后不再含“精简”字样），按 code 的后缀过滤；
        // 再按大洲分组与人工顺序排列，空洲不显示。
        val aiAllLanguages = aiBridge?.languageOptions().orEmpty()
        val aiLanguageDisplayGroups = AiLanguageGroups.groupedForSettings(aiAllLanguages)
        val aiLanguages = aiLanguageDisplayGroups.flatMap { it.options }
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
        // ---- S4.5 其余分类（字幕 / 弹幕 / 播放 / 音频 / 搜索 / 存储 / 关于）----
        var latestVersion by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var latestVersionNotes by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var pendingCacheClear by remember { androidx.compose.runtime.mutableStateOf(false) }
        var pendingResetUa by remember { androidx.compose.runtime.mutableStateOf(false) }
        var textEditLabel by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var lanInputTarget by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var pendingBundleImport by remember { androidx.compose.runtime.mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigBundleV1?>(null) }
        val lanScope = androidx.compose.runtime.rememberCoroutineScope()
        // 自定义 UA 改为右栏内嵌编辑（用户 2026-12-07），不再弹文本编辑窗。
        var uaDraft by remember { androidx.compose.runtime.mutableStateOf("") }
        var sitesLoading by remember { androidx.compose.runtime.mutableStateOf(false) }
        var tipMessage by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        // 自定义壁纸（value=6）：缩略图预览 + 系统选图器（GetContent，minSdk 21 兼容）
        val ds = ComposeDependencies.settingsDataSource
        var customWallpaperThumb by remember {
            androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            customWallpaperThumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ds.loadCustomWallpaperPreview(480)?.asImageBitmap() }.getOrNull()
            }
        }
        val wpPickerScope = androidx.compose.runtime.rememberCoroutineScope()
        val customWallpaperPicker = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.GetContent(),
        ) { pickedUri ->
            if (pickedUri != null) {
                wpPickerScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val (ok, err) = runCatching { ds.saveCustomWallpaperFromUri(pickedUri) }
                        .getOrElse { false to (it.message ?: "保存图片失败") }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        if (ok) {
                            customWallpaperThumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching { ds.loadCustomWallpaperPreview(480)?.asImageBitmap() }.getOrNull()
                            }
                            runCatching { ds.setWallpaper(6) }
                            snapshot = runCatching { ds.load() }.getOrNull()
                            tipMessage = "自定义壁纸已设置"
                        } else {
                            tipMessage = err ?: "设置自定义壁纸失败"
                        }
                    }
                }
            }
        }

        var siteListRevision by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var cacheRevision by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var searchSitesNow by remember {
            mutableStateOf(
                if (TvosSettingsCache.sites != null && TvosSettingsCache.sitesConfigUrl != null) {
                    TvosSettingsCache.sites.orEmpty()
                } else {
                    emptyList()
                },
            )
        }
        // 后台异步拉取当前接口最新站点列表并校验 configUrl 缓存归属，防止换接口后勾旧接口源 key；
        // 同时避免在主线程同步解析站点列表卡 UI。
        LaunchedEffect(snapshot?.configUrl, siteListRevision) {
            val cached = TvosSettingsCache.sites
            val cacheMatches = TvosSettingsCache.sitesConfigUrl != null &&
                TvosSettingsCache.sitesConfigUrl == snapshot?.configUrl
            if (cacheMatches && cached != null && siteListRevision == 0) searchSitesNow = cached
            val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ComposeDependencies.settingsDataSource.searchSites() }.getOrDefault(emptyList())
            }
            searchSitesNow = loaded
            if (loaded.isNotEmpty()) {
                TvosSettingsCache.sites = loaded
                TvosSettingsCache.sitesConfigUrl = snapshot?.configUrl
            } else {
                TvosSettingsCache.sites = null
                TvosSettingsCache.sitesConfigUrl = null
            }
        }
        // 进入设置页后台刷新一次真实快照，避免全局旧缓存显示已切换前的旧接口状态
        LaunchedEffect(Unit) {
            val fresh = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
            }
            if (fresh != null) snapshot = fresh
        }
        val officialUrl = "https://film.onetv.de5.net/"
        val githubUrl = "https://github.com/Viciy2023/Onefilm"
        // 按需异步生成官网/GitHub 二维码，不在启动或进设置时主线程同步画两张 1024px 常驻 8MB
        val officialQr by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, officialUrl) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { ComposeDependencies.settingsDataSource.qrBitmap(officialUrl, 512) }.getOrNull()
            }
        }
        val githubQr by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, githubUrl) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching { ComposeDependencies.settingsDataSource.qrBitmap(githubUrl, 512) }.getOrNull()
            }
        }
        val aiInstalledCodes = remember(aiModelsRevision, aiLanguage) {
            aiModelOptions.filter { option ->
                runCatching { aiModelBridge?.isInstalled(option.code) == true }.getOrDefault(false)
            }.map { it.code }.toSet()
        }

        // 这里要拼「5 秒」「30 天」等模板文案，需要 stringResource，
        // 所以用 inline 的 run 而不是 remember（列表很小，重算成本可忽略）。
        val softDecodeAvailable = runCatching { ComposeDependencies.settingsDataSource.isSoftDecodeAvailable() }.getOrDefault(true)
        val dlnaReceiverClassAvailable = runCatching {
            Class.forName("com.onefilm.android.tv.service.DLNARendererService")
            !hostContext.packageName.endsWith(".lite")
        }.getOrDefault(false)
        var dlnaReceiverOn by remember { androidx.compose.runtime.mutableStateOf(false) }
        val catalogItems = run {
            category.items
                .filterNot { !aiFeatureAvailable && (it.label == "AI字幕模型接口" || it.label == "MTranServer字幕接口") }
                .filterNot { !softDecodeAvailable && (it.label == "音频偏软解" || it.label == "视频偏软解") }
                .filterNot { it.label == "流畅模式" && !hostContext.packageName.endsWith(".lite") }
                .filterNot { it.label == "DLNA 投屏接收" && !dlnaReceiverClassAvailable }
                .map { item ->
                when {
                    categoryIndex == 2 -> when (item.label) {
                        "实时识别" -> item.copy(on = aiEnabled)
                        "识别语言" -> item.copy(
                            value = aiLanguages.firstOrNull { it.code == aiLanguage }?.label ?: stringResource(R.string.ai_lang_zh),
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
                            value = tvosAiPositionValue(aiStyle.offsetDp),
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
                        "主题透明度" -> item.copy(
                            value = "${(com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha * 100f).toInt()}%",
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
                        "流畅模式" -> item.copy(on = com.onefilm.android.tv.compose.design.component.SmoothModeState.enabledState.value)
                        "DLNA 投屏接收" -> item.copy(on = dlnaReceiverOn)
                        else -> item
                    }
                    categoryIndex == 4 -> when (item.label) {
                        "字幕位置" -> item.copy(value = (snapshot?.subtitlePosition ?: 0f).toInt().toString())
                        "字幕搜索 Token" -> item.copy(
                            value = if (runCatching { ComposeDependencies.settingsDataSource.getSubtitleSearchToken() }.getOrNull().isNullOrBlank()) "未设置" else "已设置",
                        )
                        "字幕颜色" -> item.copy(
                            value = snapshot?.subtitleColorLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.player_color_white),
                            // 与 AppSettingsDataSource.subtitleColors 标签完全一致，杜绝「白色」≠「白」导致 indexOf 错位
                            options = listOf(
                                stringResource(R.string.player_color_white),
                                stringResource(R.string.player_color_yellow),
                                stringResource(R.string.player_color_cyan),
                                stringResource(R.string.player_color_green),
                                stringResource(R.string.player_color_orange),
                            ),
                        )
                        "字幕描边" -> item.copy(value = "%.0f".format(snapshot?.subtitleEdgeWidth ?: 1f))
                        "字幕大小" -> item.copy(value = "%.1fx".format(snapshot?.subtitleScale ?: 1f))
                        "字幕样式" -> item.copy(
                            value = listOf("原始", "系统", "自定义")[
                                (snapshot?.subtitleStyle ?: 0).coerceIn(0, 2),
                            ],
                        )
                        else -> item
                    }
                    categoryIndex == 5 -> when (item.label) {
                        "显示弹幕" -> item.copy(on = snapshot?.danmakuShow ?: true)
                        "弹幕加载" -> item.copy(on = snapshot?.danmakuLoad ?: true)
                        "自动搜索" -> item.copy(on = snapshot?.danmakuAuto ?: true)
                        "弹幕字号" -> item.copy(value = "%.1fx".format(snapshot?.danmakuScale ?: 1f))
                        "弹幕透明度" -> item.copy(
                            value = "${((snapshot?.danmakuTransparency ?: 0.25f) * 100).toInt()}%",
                        )
                        "弹幕速度" -> item.copy(value = "${(snapshot?.danmakuDurationMs ?: 8000L) / 1000}s")
                        "滚动行数" -> item.copy(value = tvosRowsLabel(snapshot?.danmakuLines ?: 0))
                        "弹幕样式" -> item.copy(
                            value = listOf("无", "描边", "阴影", "投影")[
                                (snapshot?.danmakuStyle ?: 1).coerceIn(0, 3),
                            ],
                        )
                        "弹幕颜色" -> item.copy(
                            value = listOf("默认", "白色", "随机", "彩色", "渐变")[
                                (snapshot?.danmakuColorMode ?: 0).coerceIn(0, 4),
                            ],
                        )
                        "加粗" -> item.copy(on = snapshot?.danmakuBold ?: false)
                        "顶部行数" -> item.copy(value = tvosRowsLabel(snapshot?.danmakuTopLines ?: 0))
                        "底部行数" -> item.copy(value = tvosRowsLabel(snapshot?.danmakuBottomLines ?: 0))
                        "时间偏移" -> item.copy(
                            value = tvosOffsetLabel(snapshot?.danmakuTimeOffsetMs ?: 0L),
                        )
                        "同屏上限" -> item.copy(value = "${snapshot?.danmakuMaxOnScreen ?: 100}")
                        "弹幕屏蔽词" -> item.copy(
                            value = snapshot?.danmakuBlockWords?.takeIf { it.isNotBlank() } ?: "未设置",
                        )
                        else -> item
                    }
                    categoryIndex == 6 -> when (item.label) {
                        "MPV gpu-next" -> item.copy(on = com.github.catvod.utils.Prefers.getBoolean("mpv_gpu_next", false))
                        "Vulkan 渲染" -> item.copy(on = com.github.catvod.utils.Prefers.getBoolean("mpv_vulkan", false))
                        "广告过滤" -> item.copy(on = snapshot?.adblock ?: true)
                        "直播频道收藏" -> item.copy(on = snapshot?.liveFavoriteEnabled ?: true)
                        "播放引擎" -> item.copy(
                            value = if (snapshot?.engineMpv == true && mpvFeatureAvailable) "MPV" else "Exo",
                            options = if (mpvFeatureAvailable) listOf("Exo", "MPV") else listOf("Exo"),
                        )
                        "后台播放" -> {
                            val rawBg = (snapshot?.background ?: 2).coerceIn(0, 2)
                            val bg = if (android.os.Build.VERSION.SDK_INT < 26 && rawBg == 2) 1 else rawBg
                            val opts = if (android.os.Build.VERSION.SDK_INT < 26) listOf("关闭", "后台") else listOf("关闭", "后台", "PiP")
                            item.copy(value = opts[bg], options = opts)
                        }
                        "缓冲区" -> item.copy(value = stringResource(R.string.tvos_s002, snapshot?.bufferSeconds ?: 5))
                        "渲染方式" -> item.copy(
                            value = if (snapshot?.renderTexture == true) "Texture" else "Surface",
                        )
                        "隧道解码" -> item.copy(on = snapshot?.tunnel ?: false)
                        "Dolby Vision 输出" -> item.copy(
                            value = snapshot?.dvPolicyLabel?.takeIf { it.isNotBlank() } ?: "自动",
                        )
                        "播放超时" -> {
                            val seconds = snapshot?.playTimeoutSeconds ?: 15
                            // 历史值可能是 20/45 秒；不在固定 5 档时补进选项，避免「值 20 秒、选中 5 秒」。
                            val base = listOf(5, 10, 15, 30, 60)
                            val options = (if (seconds in base) base else (base + seconds).sorted())
                                .map { stringResource(R.string.tvos_s004, it) }
                            item.copy(value = stringResource(R.string.tvos_s006, seconds), options = options)
                        }
                        else -> item
                    }
                    categoryIndex == 7 -> when (item.label) {
                        "音频直通" -> item.copy(on = snapshot?.audioPassThrough ?: false)
                        "音频偏软解" -> item.copy(on = snapshot?.audioPrefer ?: false)
                        "视频偏软解" -> item.copy(on = snapshot?.videoPrefer ?: false)
                        else -> item
                    }
                    categoryIndex == 8 -> when (item.label) {
                        "搜索线程" -> item.copy(
                            value = "${snapshot?.searchThreads ?: 16}",
                            options = ComposeDependencies.settingsDataSource.searchThreadOptions().map { "$it" },
                        )
                        "参与搜索的站点" -> item.copy(
                            value = when {
                                searchSitesNow.isEmpty() -> "未加载"
                                searchSitesNow.all { it.enabled } -> stringResource(R.string.tvos_s116, searchSitesNow.size)
                                else -> "${searchSitesNow.count { it.enabled }} / ${searchSitesNow.size}"
                            },
                        )
                        "开启预加载" -> item.copy(on = snapshot?.preloadEnabled ?: true)
                        "预加载下一集" -> item.copy(on = snapshot?.preloadNext ?: true)
                        "预加载线程" -> item.copy(value = "${snapshot?.preloadThreads ?: 2}")
                        else -> item
                    }
                    categoryIndex == 9 -> when (item.label) {
                        "缓存大小" -> item.copy(value = "${snapshot?.preloadSizeMb ?: 512} MB")
                        "历史保留天数" -> item.copy(value = stringResource(R.string.tvos_s003, snapshot?.cacheDays ?: 30))
                        "清除缓存" -> item.copy(value = snapshot?.cacheSizeLabel?.takeIf { it.isNotBlank() } ?: "—")
                        "自定义 UA" -> item.copy(value = snapshot?.ua?.takeIf { it.isNotBlank() } ?: "默认")
                        "检查更新" -> item.copy(on = snapshot?.updateCheck ?: true)
                        "强制升级" -> item.copy(on = snapshot?.forceUpdate ?: false)
                        else -> item
                    }
                    categoryIndex == 10 -> when (item.label) {
                        "版本" -> item.copy(value = snapshot?.version?.takeIf { it.isNotBlank() } ?: "—")
                        "最新版本" -> item.copy(
                            value = latestVersion?.takeIf { it.isNotBlank() } ?: "获取中…",
                        )
                        "官方网址" -> item.copy(value = officialUrl)
                        "GitHub 项目" -> item.copy(value = githubUrl)
                        "渠道" -> item.copy(value = snapshot?.channel?.takeIf { it.isNotBlank() } ?: "—")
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
        // 关于-最新版本：检测到新版本且清单带说明时，右栏展示可上下滚动的更新说明。
        val aboutLatestHasUpdate = categoryIndex == 10 && current.label == "最新版本" &&
            releaseVersionNewer(latestVersion.orEmpty(), snapshot?.version.orEmpty())
        // 「参与搜索的站点」直接在右栏内嵌站点列表，不再弹窗。
        val inlineSearchSites = current.label == "参与搜索的站点"
        // 「识别模型」右栏选择框占满一屏高度（标题与下方说明行之间），列表在框内滚动。
        val inlineModelBox = categoryIndex == 2 && current.type == TvosSettingType.Model
        // 「识别语言」同样用占满一屏的选择框（亚洲/欧洲/其他都在框内滚动）。
        val inlineLanguageBox = categoryIndex == 2 && current.label == "识别语言"

        fun applyChoice(label: String, optionIndex: Int, option: String) {
            if (snapshot?.engineMpv == true) {
                when (label) {
                    "缓冲区" -> {
                        tipMessage = "「缓冲区」设置仅对 Exo 引擎生效，MPV 使用内部流缓存"
                        return
                    }
                    "渲染方式" -> {
                        tipMessage = "MPV 引擎固定使用 Surface 输出，Texture 选项仅对 Exo 生效"
                        return
                    }
                }
            }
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
                        // 选项下标不等于 provider 值（腾讯已下架，Bing 仍是 4）。
                        runCatching { bridge?.setTranslationProvider(TvosAiProviderValues.getOrElse(optionIndex) { 0 }) }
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
            if (categoryIndex in 4..10) {
                val ds = ComposeDependencies.settingsDataSource
                runCatching {
                    when (categoryIndex) {
                        4 -> when (label) {
                            "字幕位置" -> ds.setSubtitlePosition(listOf(-5f, 0f, 5f, 10f, 20f)[optionIndex])
                            "字幕颜色" -> {
                                ds.setSubtitleColor(optionIndex)
                                // 颜色只在自定义样式下覆盖片源内嵌样式：选颜色自动切到自定义（常量 2）并刷新快照
                                val currentStyle = runCatching { ds.load().subtitleStyle }.getOrDefault(2)
                                val targetStyle = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.subtitleStyleAfterColorPick(currentStyle)
                                if (currentStyle != targetStyle) ds.setSubtitleStyle(targetStyle)
                            }
                            "字幕描边" -> ds.setSubtitleEdgeWidth(listOf(0f, 1f, 2f, 4f)[optionIndex])
                            "字幕大小" -> ds.setSubtitleScale(listOf(0.8f, 1.0f, 1.2f, 1.5f)[optionIndex])
                            "字幕样式" -> ds.setSubtitleStyle(optionIndex)
                        }
                        5 -> when (label) {
                            "弹幕字号" -> ds.setDanmakuScale(listOf(0.8f, 1.0f, 1.2f, 1.5f)[optionIndex])
                            "弹幕透明度" -> ds.setDanmakuTransparency(listOf(0f, 0.25f, 0.5f, 0.7f)[optionIndex])
                            "弹幕速度" -> ds.setDanmakuDuration(listOf(6000L, 8000L, 10000L)[optionIndex])
                            "滚动行数" -> ds.setDanmakuLines(listOf(0, 4, 8, 12)[optionIndex])
                            "弹幕样式" -> ds.setDanmakuStyle(listOf(1, 2, 3, 0)[optionIndex])
                            "弹幕颜色" -> ds.setDanmakuColorMode(optionIndex)
                            "顶部行数" -> ds.setDanmakuTopLines(listOf(0, 1, 2, 3, 5)[optionIndex])
                            "底部行数" -> ds.setDanmakuBottomLines(listOf(0, 1, 2, 3, 5)[optionIndex])
                            "时间偏移" -> ds.setDanmakuTimeOffsetMs(
                                listOf(-2000L, -1000L, 0L, 1000L, 2000L)[optionIndex],
                            )
                            "同屏上限" -> ds.setDanmakuMaxOnScreen(
                                listOf(50, 100, 150, 200, 300)[optionIndex],
                            )
                        }
                        6 -> when (label) {
                            "播放引擎" -> ds.setEngine(optionIndex == 1)
                            "后台播放" -> ds.setBackground(optionIndex)
                            "缓冲区" -> ds.setBufferSeconds(listOf(1, 2, 5, 10)[optionIndex])
                            "渲染方式" -> {
                                val targetTexture = optionIndex == 1
                                ds.setRenderTexture(targetTexture)
                                com.onefilm.android.tv.compose.feature.player.PlaybackSession.applyRenderMode(targetTexture, persist = false)
                            }
                            "Dolby Vision 输出" -> ds.setDolbyVisionPolicy(optionIndex)
                            "播放超时" -> ds.setPlayTimeout(
                                SettingValueRules.playTimeoutAtIndex(optionIndex, snapshot?.playTimeoutSeconds ?: 15),
                            )
                        }
                        8 -> when (label) {
                            "搜索线程" -> ds.setSearchThreads(
                                ds.searchThreadOptions().getOrElse(optionIndex) { 16 },
                            )
                            "预加载线程" -> ds.setPreloadThreads(optionIndex + 1)
                        }
                        9 -> when (label) {
                            "缓存大小" -> ds.setPreloadSizeMb(listOf(128, 256, 512, 1024)[optionIndex])
                            "历史保留天数" -> ds.setCacheDays(listOf(7, 30, 60, 90)[optionIndex])
                        }
                    }
                }
                // 选项值以真实存储为准，避免显示值与落盘值不一致。
                snapshot = runCatching { ds.load() }.getOrNull()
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
                    "海报样式" -> {
                        ds.setPosterStyle(optionIndex)
                        com.onefilm.android.tv.compose.design.PosterStyleController.apply(optionIndex)
                    }
                    "壁纸切换" -> ds.setWallpaper(
                        wallpaperOptions.getOrNull(optionIndex)?.value ?: (optionIndex + 1),
                    )
                    "DoH" -> ds.setDoh(
                        if (optionIndex == 0) "" else dohOptions.getOrNull(optionIndex - 1)?.value.orEmpty(),
                    )
                }
            }
            // 选项值以真实存储为准；同时让依赖 snapshot 的预览/置灰判断立刻刷新。
            snapshot = runCatching { ds.load() }.getOrNull()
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
        var addressRequestId by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var addressActiveType by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        var addressActiveUrl by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressActiveName by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressActiveLine by remember { androidx.compose.runtime.mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigLine?>(null) }
        var addressErrorDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
        var addressErrorTimedOut by remember { androidx.compose.runtime.mutableStateOf(false) }
        var addressErrorDetail by remember { androidx.compose.runtime.mutableStateOf("") }
        var addressErrorLabel by remember { androidx.compose.runtime.mutableStateOf("") }
        var pendingDelete by remember {
            androidx.compose.runtime.mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigLine?>(null)
        }
        var pendingClearKey by remember { androidx.compose.runtime.mutableStateOf(false) }
        val dummyFocus = remember { FocusRequester() }
        val addressUrlFocus = remember { FocusRequester() }
        var pushQr by remember {
            androidx.compose.runtime.mutableStateOf<android.graphics.Bitmap?>(null)
        }

        fun reloadSnapshot() {
            snapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
            // 接口/配置变更后作废旧站点缓存并触发站点列表重载，防止新接口下勾旧源 key
            TvosSettingsCache.sites = null
            TvosSettingsCache.sitesConfigUrl = null
            siteListRevision++
            // 接口/线路发生变化时通知首页刷新，避免关闭设置后首页仍是旧接口内容。
            onConfigChanged()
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

        /** 进入「网络接口」或保存/删除后，把 7 个地址行都填上当前线路，避免只有点过的行才有值。 */
        fun refreshAddressRowValues() {
            val ds = ComposeDependencies.settingsDataSource
            listOf(
                -1 to "EPG 接口",
                0 to "点播接口",
                1 to "直播接口",
                2 to "壁纸接口",
                3 to "弹幕 API",
                4 to "MTranServer字幕接口",
                5 to "AI字幕模型接口",
            ).forEach { (type, label) ->
                val index = CATALOG[0].items.indexOfFirst { it.label == label }
                if (index < 0) return@forEach
                val shown = when (type) {
                    -1 -> snapshot?.epgUrl?.takeIf { it.isNotBlank() } ?: "跟随直播接口"
                    else -> runCatching { ds.configLines(type).firstOrNull { it.current }?.url }
                        .getOrNull()?.takeIf { it.isNotBlank() } ?: "未配置"
                }
                rowOverrides[index] = shown
            }
        }

        fun cancelAddressLoad() {
            if (!addressLoading) return
            addressRequestId++
            ComposeDependencies.settingsDataSource.cancelConfigLoad(addressActiveType)
            addressLoading = false
        }

        fun startAddressLoad(
            type: Int,
            url: String,
            name: String,
            line: com.onefilm.android.tv.compose.bridge.ConfigLine?,
        ) {
            if (addressLoading) return
            val ds = ComposeDependencies.settingsDataSource
            val id = ++addressRequestId
            addressActiveType = type
            addressActiveUrl = url
            addressActiveName = name
            addressActiveLine = line
            addressLoading = true
            addressMessage = null
            addressMessageError = false
            addressErrorDialog = false
            ds.loadConfig(type, url, name) { ok, msg ->
                if (id != addressRequestId) return@loadConfig
                addressLoading = false
                if (ok) {
                    reloadSnapshot()
                    refreshAddress(type)
                    addressMessage = msg.ifBlank { "已保存并加载" }
                } else {
                    addressMessage = msg.ifBlank { "加载失败" }
                    addressMessageError = true
                    addressErrorLabel = name.ifBlank { url }
                    addressErrorTimedOut = com.onefilm.android.tv.compose.bridge.ConfigLoadMessages.isTimeout(msg)
                    addressErrorDetail = com.onefilm.android.tv.compose.bridge.ConfigLoadMessages.shortError(msg)
                    addressErrorDialog = true
                }
            }
        }

        LaunchedEffect(addressRequestId, addressLoading) {
            if (!addressLoading) return@LaunchedEffect
            val id = addressRequestId
            delay(com.onefilm.android.tv.compose.bridge.ConfigLoadMessages.TIMEOUT_MS)
            if (id != addressRequestId || !addressLoading) return@LaunchedEffect
            addressRequestId++
            ComposeDependencies.settingsDataSource.cancelConfigLoad(addressActiveType)
            addressLoading = false
            addressMessage = "加载超时"
            addressMessageError = true
            addressErrorLabel = addressActiveName.ifBlank { addressActiveUrl }
            addressErrorTimedOut = true
            addressErrorDetail = ""
            addressErrorDialog = true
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
                if (line.type == 3) {
                    runCatching { com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate() }
                }
                reloadSnapshot()
                refreshAddress(line.type)
                addressMessage = "已切换到该接口"
            } else {
                startAddressLoad(line.type, line.url, line.name, line)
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
                    startAddressLoad(type, url, name, null)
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

        // 「关于 → 最新版本」异步读取更新清单，不阻塞面板打开。
        LaunchedEffect(Unit) {
            latestVersion = runCatching {
                ComposeDependencies.settingsDataSource.latestVersion()
            }.getOrNull()?.takeIf { it.isNotBlank() }
            latestVersionNotes = runCatching {
                ComposeDependencies.settingsDataSource.latestVersionNotes()
            }.getOrNull()
        }

        // 清除缓存后重新统计目录大小，再刷新快照，避免中栏继续显示清除前的体积。
        LaunchedEffect(cacheRevision) {
            if (cacheRevision > 0) {
                runCatching { ComposeDependencies.settingsDataSource.refreshCacheSize() }
                snapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
            }
        }

        LaunchedEffect(categoryIndex, itemIndex) {
            if (categoryIndex == 3) netdiskEditing = null
            pushQr = null
            if (addressTypeOf(currentLabel) != Int.MIN_VALUE) {
                refreshAddress(addressTypeOf(currentLabel))
                pushQr = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    runCatching {
                        val ds = ComposeDependencies.settingsDataSource
                        val url = when (currentLabel) {
                            "直播接口" -> ds.liveConfigPushUrl()
                            "弹幕 API" -> ds.configPushUrl().replace("target=vod", "target=danmaku")
                            "EPG 接口" -> ds.configPushUrl().replace("target=vod", "target=epg")
                            "壁纸接口" -> ds.configPushUrl().replace("target=vod", "target=wall")
                            "MTranServer字幕接口" -> ds.configPushUrl().replace("target=vod", "target=mtran")
                            "AI字幕模型接口" -> ds.configPushUrl().replace("target=vod", "target=llm")
                            else -> ds.configPushUrl()
                        }
                        ds.qrBitmap(url, 640)
                    }.getOrNull()
                }
            }
        }

        // 网络接口分类：7 个地址行一次性显示当前已加载的线路，不等用户逐行点击。
        LaunchedEffect(categoryIndex, snapshot) {
            if (categoryIndex == 0) refreshAddressRowValues()
        }

        // 网页端推送（恢复审计前正确行为）：当前停在哪个接口编辑页，普通地址就填入当前页草稿，绝不跳页、绝不丢弃；
        // 专用 name（#key/#model/danmaku/epg/mtran_url/llm_url 等）按网页约定分发到对应字段。
        LaunchedEffect(Unit) {
            com.onefilm.android.tv.compose.bridge.ServerEventBridge.settings.collect { pushed ->
                val text = pushed.text.trim()
                if (text.isBlank()) return@collect
                when (pushed.name) {
                    "#key" -> addressKey = text
                    "#model" -> addressModel = text
                    "danmaku", "弹幕" -> {
                        runCatching {
                            ComposeDependencies.settingsDataSource.setDanmakuApi(text)
                            com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate()
                            reloadSnapshot()
                            if (currentLabel == "弹幕 API") {
                                addressUrl = text
                                refreshAddress(3)
                            }
                            tipMessage = "已接收并保存弹幕接口"
                        }
                    }
                    "epg", "epg_url" -> {
                        // 当前就在 EPG 页且推送来源为 EPG（二维码 target=epg 或 name=epg）：原地填入草稿，不跳页
                        if (currentLabel == "EPG 接口" && (pushed.target == "epg" || pushed.name.isNotBlank())) {
                            addressUrl = text
                            if (pushed.name.isNotBlank()) addressName = pushed.name
                            tipMessage = "已填入「EPG 接口」地址草稿，确认后点保存"
                        } else {
                            runCatching {
                                ComposeDependencies.settingsDataSource.saveEpg("", text)
                                reloadSnapshot()
                                if (currentLabel == "EPG 接口") addressUrl = text
                                tipMessage = "已接收并保存 EPG 地址"
                            }
                        }
                    }
                    "mtran_url", "llm_url", "mtran_key", "llm_key", "llm_model" -> {
                        val bridge = ComposeDependencies.aiSubtitle
                        if (bridge != null) {
                            runCatching {
                                when (pushed.name) {
                                    "mtran_url" -> bridge.setMTranUrl(text)
                                    "mtran_key" -> bridge.setMTranToken(text)
                                    "llm_url" -> bridge.setApiBaseUrl(text)
                                    "llm_key" -> bridge.setApiKey(text)
                                    "llm_model" -> bridge.setApiModel(text)
                                }
                                aiConfig = bridge.translationConfig()
                                tipMessage = "已接收并保存 AI 翻译配置"
                            }
                        }
                    }
                    else -> {
                        // 普通地址/名称推送（包含二维码 target 的所有接口扫码）：原地填入当前打开页草稿，永不跳页！
                        addressUrl = text
                        if (pushed.name.isNotBlank()) addressName = pushed.name
                        tipMessage = "已填入当前页「$currentLabel」地址草稿，确认后点保存"
                    }
                }
            }
        }

        // 「参与搜索的站点」内嵌列表：选中这一项后直接把焦点交给第三栏的网格，
        // 上下键即可浏览全部站点，不要求用户先按右键。
        var inlineSitesDone by remember { androidx.compose.runtime.mutableStateOf(false) }
        LaunchedEffect(categoryIndex, itemIndex) { inlineSitesDone = false }
        LaunchedEffect(categoryIndex, itemIndex) {
            if (current.label == "自定义 UA") uaDraft = snapshot?.ua.orEmpty()
        }
        LaunchedEffect(zone, categoryIndex, itemIndex) {
            if (zone == "items" && current.label == "参与搜索的站点" && !inlineSitesDone) {
                delay(50)
                runCatching { detailFocus.requestFocus() }
                zone = "detail"
            }
        }

        // 返回键必须一直拦截：输入法可见时先收键盘；否则再回退层级。
        // 交给 Activity 处理会直接退出 App（输入法不一定消费 Back）。
        val imeVisible = WindowInsets.isImeVisible
        val keyboardCtl = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        com.onefilm.android.tv.compose.host.RegisterBackIntercept(enabled = zone != "cats") {
            if (addressErrorDialog) {
                addressErrorDialog = false
            } else if (addressLoading) {
                cancelAddressLoad()
                zone = "items"
            } else if (imeVisible) {
                runCatching { keyboardCtl?.hide() }
            } else if (zone == "detail") {
                if (addressTypeOf(current.label) != Int.MIN_VALUE) refreshAddress(addressTypeOf(current.label))
                zone = "items"
            } else {
                zone = "cats"
            }
            true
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
                .background(Color.Transparent)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val key = event.key
                    when (zone) {
                        "cats" -> when (key) {
                            Key.DirectionUp -> {
                                val pos = navCategories.indexOfFirst { it.index == categoryIndex }.coerceAtLeast(0)
                                if (pos == 0) {
                                    // 第一项再往上：不拦截，交给焦点系统跳到顶栏（首页/直播/搜索）。
                                    false
                                } else {
                                    categoryIndex = navCategories[pos - 1].index
                                    itemIndex = 0
                                    true
                                }
                            }
                            Key.DirectionDown -> {
                                val pos = navCategories.indexOfFirst { it.index == categoryIndex }.coerceAtLeast(0)
                                categoryIndex = navCategories[(pos + 1) % navCategories.size].index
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
                                    current.type == TvosSettingType.Action ||
                                    aboutLatestHasUpdate ||
                                    current.label == "最新版本"
                                ) {
                                    // 先把焦点交给右栏，再切换 zone：先禁用左/中栏会让当前焦点节点失效，
                                    // 焦点会回落到左栏，导致右键看起来没生效。
                                    if (current.label == "最新版本" && !aboutLatestHasUpdate) {
                                        runCatching { updateCheckFocus.requestFocus() }
                                    } else {
                                        runCatching { detailFocus.requestFocus() }
                                    }
                                    zone = "detail"
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.Enter, Key.DirectionCenter -> {
                                if (aboutLatestHasUpdate || current.label == "最新版本") {
                                    if (current.label == "最新版本" && !aboutLatestHasUpdate) {
                                        runCatching { updateCheckFocus.requestFocus() }
                                    } else {
                                        runCatching { detailFocus.requestFocus() }
                                    }
                                    zone = "detail"
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                        // 右栏不拦截方向键：←→ 留给分段/网格内部移动；退出右栏用返回键。
                        // 站点内嵌网格例外：← 直接回中栏列表。
                        "detail" -> when {
                            inlineSearchSites && key == Key.DirectionLeft -> {
                                inlineSitesDone = true
                                zone = "items"
                                true
                            }
                            else -> false
                        }
                        else -> false
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 80.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // 左：分类（独立白卡）
                Column(
                    modifier = Modifier
                        .width(292.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha.coerceIn(0.72f, 1f)))
                        .border(1.dp, p.ring, RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "设置分类",
                        style = TvosType.hint.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        color = p.label2,
                        modifier = Modifier.padding(start = 10.dp, bottom = 6.dp),
                    )
                    navCategories.forEach { (index, cat) ->
                        val selected = index == categoryIndex
                        TvosFocusable(
                            modifier = Modifier.focusRequester(navFocus[index]),
                            selected = selected,
                            shape = RoundedCornerShape(10.dp),
                            baseColor = if (selected) p.icoBg else Color.Transparent,
                            selectedColor = p.icoBg,
                            baseForeground = p.label,
                            focusBackground = p.focus,
                            focusForeground = p.focusFg,
                            focusScale = 1.0f,
                            onClick = { categoryIndex = index; itemIndex = 0; zone = "items" },
                        ) { focused ->
                            Row(
                                modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (focused) p.focusFg.copy(alpha = 0.15f) else p.icoBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(cat.icon, null, tint = if (focused) p.focusFg else p.icoFg, modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    tvosText(cat.title),
                                    style = TvosType.value.copy(fontSize = 22.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                    color = if (focused) p.focusFg else p.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // 中：设置项（独立白卡 + 顶部面板头 + 行间分隔线）
                Column(
                    modifier = Modifier
                        .width(500.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha.coerceIn(0.72f, 1f)))
                        .border(1.dp, p.ring, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tvosText(category.title),
                            style = TvosType.value.copy(fontSize = 23.sp, fontWeight = FontWeight.Bold),
                            color = p.label,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "共 ${items.size} 项",
                            style = TvosType.hint.copy(fontSize = 16.sp),
                            color = p.label2,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(p.sep))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                    ) {
                        items.forEachIndexed { index, item ->
                            val selected = index == itemIndex
                            if (index > 0) {
                                Box(Modifier.padding(start = 20.dp).fillMaxWidth().height(1.dp).background(p.sep.copy(alpha = 0.6f)))
                            }
                            TvosFocusable(
                                modifier = Modifier.focusRequester(itemFocus[index]),
                                selected = selected,
                                shape = RoundedCornerShape(0.dp),
                                baseColor = if (selected) p.icoBg else Color.Transparent,
                                selectedColor = p.icoBg,
                                baseForeground = p.label,
                                focusBackground = p.focus,
                                focusForeground = p.focusFg,
                                focusScale = 1.0f,
                                onClick = {
                                    itemIndex = index
                                    if (
                                        item.type != TvosSettingType.Info ||
                                        (categoryIndex == 10 && item.label == "最新版本" && aboutLatestHasUpdate)
                                    ) {
                                        zone = "detail"
                                    }
                                },
                            ) { focused ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Text(
                                        tvosText(item.label),
                                        style = TvosType.value.copy(fontSize = 22.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                        color = if (focused) p.focusFg else p.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = tvosText(
                                            when (item.type) {
                                                TvosSettingType.Switch ->
                                                    if (toggles["$categoryIndex/$index"] ?: item.on) "开启" else "关闭"
                                                else -> rowOverrides[categoryIndex * 100 + index] ?: item.value
                                            },
                                        ),
                                        modifier = Modifier.widthIn(max = 200.dp),
                                        style = TvosType.hint.copy(fontSize = 18.sp),
                                        color = if (focused) p.focusFg.copy(alpha = 0.8f) else p.label2,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (
                                        item.type == TvosSettingType.Choice ||
                                        item.type == TvosSettingType.Url ||
                                        item.type == TvosSettingType.Action ||
                                        (categoryIndex == 10 && item.label == "最新版本" && aboutLatestHasUpdate)
                                    ) {
                                        Text("›", style = TvosType.value.copy(fontSize = 20.sp), color = if (focused) p.focusFg else p.label3)
                                    }
                                }
                            }
                        }
                    }
                }

                // 右：详情白卡（ColumnScope 保留给 weight(1f) 子面板）
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.card.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha.coerceIn(0.72f, 1f)))
                        .border(1.dp, p.ring, RoundedCornerShape(16.dp))
                        .then(
                            if (inlineSearchSites || categoryIndex == 0 || inlineModelBox || inlineLanguageBox) {
                                Modifier
                            } else {
                                Modifier.verticalScroll(rememberScrollState())
                            },
                        )
                        .padding(horizontal = 26.dp, vertical = 20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(p.icoBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(category.icon, null, tint = p.icoFg, modifier = Modifier.size(20.dp))
                        }
                        Text(tvosText(current.label), style = TvosType.value.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold), color = p.label)
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(p.icoBg).padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = when (current.type) {
                                    TvosSettingType.Switch -> "开关"
                                    TvosSettingType.Choice -> "选项选择"
                                    TvosSettingType.Url -> "线路地址配置"
                                    TvosSettingType.Model -> "模型库"
                                    TvosSettingType.Action -> "操作面板"
                                    else -> "信息展示"
                                },
                                style = TvosType.hint.copy(fontSize = 14.sp),
                                color = p.label2,
                            )
                        }
                        if (categoryIndex == 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "已保存的线路",
                                style = TvosType.hint.copy(fontSize = 18.sp),
                                color = p.label2,
                                maxLines = 1,
                            )
                        }
                        if (inlineSearchSites) {
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (searchSitesNow.isEmpty()) {
                                    if (sitesLoading) "加载中…" else "未加载"
                                } else {
                                    "全部 ${searchSitesNow.size} 个"
                                },
                                style = TvosType.hint.copy(fontSize = 18.sp),
                                color = p.label2,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                            when (current.type) {
                                TvosSettingType.Switch -> {
                                    // 弹幕开关项把描述放到预览下方（一行），给 720 宽预览留出高度。
                                    if (current.value.isNotBlank() && categoryIndex != 5) {
                                        Text(tvosText(current.value), style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(22.dp))
                                    }
                                    val on = toggles[key] ?: current.on
                                    // 设计 §12.1：依赖不满足的开关置灰并说明原因，焦点跳过。
                                    val unavailableReason = when {
                                        categoryIndex == 6 && current.label == "隧道解码" &&
                                            snapshot?.engineMpv == true ->
                                            "隧道解码仅 Exo 播放引擎生效；当前是 MPV。"
                                        categoryIndex == 6 && current.label == "隧道解码" &&
                                            snapshot?.renderTexture == true ->
                                            "需要「渲染方式」为 Surface；当前是 Texture。"
                                        categoryIndex == 6 && current.label == "广告过滤" &&
                                            snapshot?.engineMpv == true ->
                                            "广告过滤基于 Exo HLS 链实现，MPV 引擎下不生效。"
                                        categoryIndex == 7 && current.label == "音频偏软解" &&
                                            snapshot?.engineMpv == true ->
                                            "软解偏好仅 Exo 生效；MPV 请用播放菜单里的软硬解切换。"
                                        categoryIndex == 7 && current.label == "视频偏软解" &&
                                            snapshot?.engineMpv == true ->
                                            "软解偏好仅 Exo 生效；MPV 请用播放菜单里的软硬解切换。"
                                        categoryIndex == 8 && current.label == "预加载下一集" &&
                                            snapshot?.engineMpv == true ->
                                            "仅 Exo 播放引擎生效；当前是 MPV。"
                                        categoryIndex == 9 && current.label == "强制升级" &&
                                            snapshot?.updateCheck == false ->
                                            "需要先开启「检查更新」。"
                                        else -> null
                                    }
                                    TvosFocusable(
                                        modifier = Modifier.focusRequester(detailFocus),
                                        selected = false,
                                        shape = RoundedCornerShape(12.dp),
                                        baseColor = p.sel,
                                        onClick = {
                                            // 显示「当前不生效」的开关不写偏好也不改本地显示状态，避免假开关写入
                                            if (unavailableReason != null) {
                                                tipMessage = unavailableReason
                                                return@TvosFocusable
                                            }
                                            val next = !on
                                            toggles[key] = next
                                            rowOverrides[categoryIndex * 100 + itemIndex] = if (next) "开启" else "关闭"
                                            if (categoryIndex == 1 && current.label == "隐身模式") {
                                                runCatching { ComposeDependencies.settingsDataSource.setIncognito(next) }
                                            }
                                            if (categoryIndex == 1 && current.label == "DLNA 投屏接收") {
                                                dlnaReceiverOn = next
                                                runCatching {
                                                    val svc = Class.forName("com.onefilm.android.tv.service.DLNARendererService")
                                                    if (next) {
                                                        val m = svc.getMethod("start", android.content.Context::class.java)
                                                        m.invoke(null, hostContext)
                                                    } else {
                                                        val m = svc.getMethod("stop", android.content.Context::class.java)
                                                        m.invoke(null, hostContext)
                                                    }
                                                    tipMessage = if (next) "DLNA 投屏接收已开启，手机可在同一局域网搜索本机投屏" else "DLNA 投屏接收已关闭"
                                                }.onFailure {
                                                    dlnaReceiverOn = false
                                                    tipMessage = "启动投屏接收服务失败"
                                                }
                                            }
                                            if (categoryIndex == 1 && current.label == "流畅模式") {
                                                com.onefilm.android.tv.compose.design.component.SmoothModeState.enabledState.value = next
                                                runCatching {
                                                    hostContext.getSharedPreferences("onefilm_smooth_mode", android.content.Context.MODE_PRIVATE)
                                                        .edit().putString("enabled", next.toString()).apply()
                                                }
                                            }
                                            if (categoryIndex == 2) {
                                                val bridge = ComposeDependencies.aiSubtitle
                                                when (current.label) {
                                                    "实时识别" -> {
                                                        val ready = runCatching { bridge?.available == true }.getOrDefault(false)
                                                        if (next && !ready) {
                                                            aiEnabled = false
                                                            toggles.remove(key)
                                                            snapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
                                                            tipMessage = "请先下载当前语种的识别模型后再开启实时识别"
                                                        } else {
                                                            runCatching { bridge?.setEnabled(next) }
                                                            runCatching { ComposeDependencies.settingsDataSource.setAiSubtitleEnabled(next) }
                                                            aiEnabled = bridge?.isEnabled() == true
                                                        }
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
                                            if (categoryIndex in 5..9) {
                                                val ds = ComposeDependencies.settingsDataSource
                                                runCatching {
                                                    when (categoryIndex) {
                                                        5 -> when (current.label) {
                                                            "显示弹幕" -> ds.setDanmakuShow(next)
                                                            "弹幕加载" -> ds.setDanmakuLoad(next)
                                                            "自动搜索" -> ds.setDanmakuAuto(next)
                                                            "加粗" -> ds.setDanmakuBold(next)
                                                        }
                                                        6 -> when (current.label) {
                                                            "广告过滤" -> ds.setAdblock(next)
                                                            "直播频道收藏" -> ds.setLiveFavorite(next)
                                                            "隧道解码" -> ds.setTunnel(next)
                                                            "MPV gpu-next" -> {
                                                                com.github.catvod.utils.Prefers.put("mpv_gpu_next", next)
                                                                androidx.media3.mpvplayer.MpvCore.applyRendererPreferences(
                                                                    com.github.catvod.utils.Prefers.getBoolean("mpv_gpu_next", false),
                                                                    com.github.catvod.utils.Prefers.getBoolean("mpv_vulkan", false),
                                                                )
                                                            }
                                                            "Vulkan 渲染" -> {
                                                                val hasVk = !next || runCatching {
                                                                    hostContext.packageManager.hasSystemFeature("android.hardware.vulkan.version")
                                                                }.getOrDefault(false)
                                                                if (!hasVk) {
                                                                    tipMessage = "当前设备不支持 Vulkan 硬件特性，未开启"
                                                                    com.github.catvod.utils.Prefers.put("mpv_vulkan", false)
                                                                } else {
                                                                    com.github.catvod.utils.Prefers.put("mpv_vulkan", next)
                                                                }
                                                                androidx.media3.mpvplayer.MpvCore.applyRendererPreferences(
                                                                    com.github.catvod.utils.Prefers.getBoolean("mpv_gpu_next", false),
                                                                    com.github.catvod.utils.Prefers.getBoolean("mpv_vulkan", false),
                                                                )
                                                            }
                                                        }
                                                        7 -> when (current.label) {
                                                            "音频直通" -> ds.setAudioPassThrough(next)
                                                            "音频偏软解" -> ds.setAudioPrefer(next)
                                                            "视频偏软解" -> ds.setVideoPrefer(next)
                                                        }
                                                        8 -> when (current.label) {
                                                            "开启预加载" -> ds.setPreloadEnabled(next)
                                                            "预加载下一集" -> ds.setPreloadNext(next)
                                                        }
                                                        9 -> when (current.label) {
                                                            "检查更新" -> ds.setUpdateCheck(next)
                                                            "强制升级" -> ds.setForceUpdate(next)
                                                        }
                                                    }
                                                }
                                                snapshot = runCatching { ds.load() }.getOrNull()
                                                // 持久化并重新读取真实快照后移除本地乐观覆盖值，不再让 toggles 永久压过真实状态
                                                toggles.remove(key)
                                            }
                                            if (categoryIndex == 1 && current.label == "隐身模式") {
                                                snapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
                                                toggles.remove(key)
                                            }
                                        },
                                    ) { focused ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(96.dp).padding(horizontal = 22.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(if (on) "已开启" else "已关闭", style = TvosType.value.copy(fontSize = 26.sp), modifier = Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .width(84.dp)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(24.dp))
                                                    // 关闭态不能直接用 p.track（12% 白）：焦点卡是白底，轨道会消失。
                                                    .background(if (on) p.label else Color(0xFF8E8E93).copy(alpha = if (focused) 0.55f else 0.35f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(3.dp)
                                                        .offset(x = if (on) 36.dp else 0.dp)
                                                        .size(42.dp)
                                                        .clip(CircleShape)
                                                        .background(if (on) p.focusFg else p.card),
                                                )
                                            }
                                        }
                                    }
                                    if (unavailableReason != null) {
                                        Spacer(Modifier.height(20.dp))
                                        TvosInfoCard(
                                            title = "当前不生效",
                                            lines = listOf(unavailableReason),
                                        )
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
                                    if (categoryIndex == 5) {
                                        // 弹幕开关直接反映在预览上：关闭时画面立即显示「弹幕已关闭」。
                                        // 统一 720dp 预览；开关项不再显示上方的描述行，改用预览下的一条功能说明。
                                        Spacer(Modifier.height(12.dp))
                                        TvosDanmakuPreview(
                                            show = snapshot?.danmakuShow ?: true,
                                            scale = snapshot?.danmakuScale ?: 1f,
                                            transparency = snapshot?.danmakuTransparency ?: 0.25f,
                                            styleMode = snapshot?.danmakuStyle ?: 1,
                                            colorMode = snapshot?.danmakuColorMode ?: 0,
                                            bold = snapshot?.danmakuBold ?: false,
                                            lines = snapshot?.danmakuLines ?: 0,
                                            topLines = snapshot?.danmakuTopLines ?: 0,
                                            bottomLines = snapshot?.danmakuBottomLines ?: 0,
                                            speedSeconds = (snapshot?.danmakuDurationMs ?: 8000L) / 1000,
                                            maxOnScreen = snapshot?.danmakuMaxOnScreen ?: 100,
                                            offsetSeconds = (snapshot?.danmakuTimeOffsetMs ?: 0L) / 1000,
                                            showHint = false,
                                        )
                                        TvosPreviewHint(
                                            when (current.label) {
                                                "显示弹幕" -> "开启时同步打开弹幕加载与自动搜索；关闭时三者一起关。冷启动 App 后默认关闭"
                                                "弹幕加载" -> "开启后允许下载弹幕；单独关闭本项则不再下载弹幕"
                                                "自动搜索" -> "开启后按片名和集数自动匹配弹幕源；关闭后不自动搜源，可在播放器弹幕面板手动选源"
                                                "加粗" -> "弹幕文字使用粗体，远距离更易读"
                                                else -> ""
                                            },
                                        )
                                    }
                                    if (categoryIndex >= 6 && current.label != "隧道解码" && unavailableReason == null) {
                                        val lines = when (current.label) {
                                            "广告过滤" -> listOf(
                                                "播放时识别并跳过 m3u8 贴片广告",
                                                "关闭后按原始分片顺序播放",
                                            )
                                            "音频直通" -> listOf(
                                                "HDMI / 功放原样透传 AC3/EAC3/DTS 音轨",
                                                "Exo 与内置 MPV 均支持；直通时音效均衡不可用",
                                            )
                                            "MPV gpu-next" -> listOf(
                                                "使用新一代 libplacebo 渲染器，支持 HDR 色调映射优化",
                                                "仅 MPV 引擎生效，切换后下次起播完全生效",
                                            )
                                            "Vulkan 渲染" -> listOf(
                                                "开启后 MPV 优先用 Vulkan 替代 OpenGL ES",
                                                "需要设备支持 Vulkan，仅 MPV 引擎生效",
                                            )
                                            "音频偏软解" -> listOf(
                                                "软解优先使用 Audio 解码器",
                                                "少数音轨无法硬解时更稳",
                                            )
                                            "视频偏软解" -> listOf(
                                                "软解优先使用 Video 解码器",
                                                "兼容部分异常编码的片源",
                                            )
                                            "开启预加载" -> listOf(
                                                "提前加载下一集，缩短起播等待",
                                                "关闭后不再提前占用带宽",
                                            )
                                            "预加载下一集" -> listOf(
                                                "仅 Exo 引擎生效",
                                                "需要同时开启「开启预加载」总开关",
                                            )
                                            "检查更新" -> listOf("关闭后完全不再检查新版本")
                                            "强制升级" -> listOf("检测到新版本后自动下载并强制更新")
                                            else -> emptyList()
                                        }
                                        if (lines.isNotEmpty()) {
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(title = current.label, lines = lines)
                                        }
                                    }
                                }

                                TvosSettingType.Choice -> {
                                    val selectedValue = rowOverrides[categoryIndex * 100 + itemIndex]
                                        ?: values[key]
                                        ?: current.value
                                    if (current.label == "主题透明度") {
                                        TvosAlphaSlider(
                                            value = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha,
                                            onChange = {
                                                com.onefilm.android.tv.compose.design.tvos.TvosOpacity.set(it)
                                            },
                                            firstFocus = detailFocus,
                                        )
                                        Spacer(Modifier.height(24.dp))
                                        TvosInfoCard(
                                            title = "主题透明度",
                                            lines = listOf(
                                                "统一控制设置面板、历史/收藏、网盘、配置、线路、首页与各分类页、详情页的底板透明度",
                                                "左右键每次 2%，也可拖动；范围 0%–100%，默认 92%",
                                            ),
                                        )
                                    } else if (current.label == "壁纸切换" && wallpaperOptions.isNotEmpty()) {
                                        TvosWallpaperCards(
                                            options = wallpaperOptions,
                                            selectedValue = wallpaperOptions.firstOrNull { it.label == selectedValue }?.value ?: -1,
                                            onSelect = { index ->
                                                val option = wallpaperOptions.getOrNull(index)
                                                if (option == null) return@TvosWallpaperCards
                                                if (option.value == 6) {
                                                    val hasImg = runCatching { ds.hasCustomWallpaper() }.getOrDefault(false)
                                                    val isSelected = selectedValue == option.label
                                                    if (!hasImg || isSelected) {
                                                        runCatching { customWallpaperPicker.launch("image/*") }
                                                            .onFailure { tipMessage = "无法打开系统选图器：${it.message}" }
                                                    } else {
                                                        applyChoice(current.label, index, option.label)
                                                    }
                                                } else {
                                                    applyChoice(current.label, index, option.label)
                                                }
                                            },
                                            firstFocus = detailFocus,
                                            customWallpaperThumb = customWallpaperThumb,
                                        )
                                    } else if (current.label == "识别语言" && current.options.isNotEmpty()) {
                                        // 一个选择框占满一屏：亚洲/欧洲/其他都在框内，遥控器上下移动滚动带入；
                                        // 亚洲/欧洲 5 列，其他（精简档）4 列，长标签不再截断。
                                        val pSeg = com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette.current
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(pSeg.card)
                                                .border(1.dp, pSeg.ring, RoundedCornerShape(12.dp)),
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                aiLanguageDisplayGroups.forEach { group ->
                                                    val groupOptions = group.options
                                                    Text(
                                                        text = group.title,
                                                        style = TvosType.value.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                                                        color = pSeg.label2,
                                                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                                                    )
                                                    groupOptions.chunked(group.columns).forEach { rowItems ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        ) {
                                                            rowItems.forEach { option ->
                                                                val globalIndex = aiLanguages.indexOfFirst { it.code == option.code }
                                                                val selected = option.label == selectedValue
                                                                TvosFocusable(
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .then(
                                                                            if (selected) Modifier.focusRequester(detailFocus) else Modifier,
                                                                        ),
                                                                    selected = selected,
                                                                    shape = RoundedCornerShape(8.dp),
                                                                    focusScale = 1f,
                                                                    selectedColor = pSeg.segOn,
                                                                    contentDescription = option.label,
                                                                    onClick = {
                                                                        if (globalIndex >= 0) {
                                                                            applyChoice(current.label, globalIndex, option.label)
                                                                        }
                                                                    },
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier.fillMaxWidth().height(44.dp),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) {
                                                                        Text(
                                                                            text = option.label,
                                                                            style = TvosType.body.copy(fontSize = 22.sp),
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                            color = LocalContentColor.current,
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            repeat(group.columns - rowItems.size) {
                                                                Spacer(Modifier.weight(1f))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else if (current.options.isEmpty()) {
                                        Text(tvosText(current.value), style = TvosType.value, color = p.label2)
                                    } else if (current.options.size <= 5) {
                                        TvosSegmentedControl(
                                            options = current.options,
                                            selectedIndex = SettingValueRules.resolveOptionIndex(selectedValue, current.options),
                                            onSelect = { applyChoice(current.label, it, current.options[it]) },
                                            firstFocus = detailFocus,
                                        )
                                    } else {
                                        TvosOptionGrid(
                                            options = current.options,
                                            selectedIndex = SettingValueRules.resolveOptionIndex(selectedValue, current.options),
                                            onSelect = { applyChoice(current.label, it, current.options[it]) },
                                            columns = if (current.options.size >= 8) 3 else 2,
                                            firstFocus = detailFocus,
                                        )
                                    }
                                    // 预览：接完一项立即补第三栏画面（教程 §8.6 / settings-tvos.md §15）。
                                    when {
                                        categoryIndex == 1 -> when (current.label) {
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
                                                        stringResource(R.string.tvos_s127, selectedValue),
                                                        "写入后立即刷新 DNS，无需重启",
                                                        stringResource(R.string.tvos_s101, dohOptions.size),
                                                    ),
                                                )
                                            }
                                        }
                                        categoryIndex == 2 -> when (current.label) {
                                            "翻译服务" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosAiProviderPreview(
                                                    provider = current.options.indexOf(selectedValue).coerceAtLeast(0),
                                                )
                                                // 测试翻译并入翻译服务：选完服务即可直接测试当前通道，结果留在同一屏（参考 PC 版）。
                                                Spacer(Modifier.height(16.dp))
                                                TvosAiTestSection(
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
                                            }
                                            "字幕样式", "字幕位置", "字幕颜色", "字幕大小",
                                            "描边样式", "字幕加粗", "字幕字体" -> {
                                                // 样式类共用一个实时预览：改哪一项都能立刻看到字幕变化。
                                                Spacer(Modifier.height(20.dp))
                                                TvosAiStylePreview(style = aiStyle, mode = aiConfig?.mode ?: 0)
                                            }
                                        }
                                        categoryIndex == 4 -> {
                                            // 播放器字幕：位置/大小/颜色/描边/样式共用一张实时预览。
                                            Spacer(Modifier.height(20.dp))
                                            TvosSubtitlePreview(
                                                position = snapshot?.subtitlePosition ?: 0f,
                                                scale = snapshot?.subtitleScale ?: 1f,
                                                colorLabel = snapshot?.subtitleColorLabel ?: "白",
                                                edgeWidth = snapshot?.subtitleEdgeWidth ?: 1f,
                                                styleMode = snapshot?.subtitleStyle ?: 0,
                                            )
                                        }
                                        categoryIndex == 5 -> {
                                            // 弹幕：字号/透明度/样式/颜色/加粗/行数共用一张实时预览。
                                            Spacer(Modifier.height(20.dp))
                                            TvosDanmakuPreview(
                                                show = snapshot?.danmakuShow ?: true,
                                                scale = snapshot?.danmakuScale ?: 1f,
                                                transparency = snapshot?.danmakuTransparency ?: 0.25f,
                                                styleMode = snapshot?.danmakuStyle ?: 1,
                                                colorMode = snapshot?.danmakuColorMode ?: 0,
                                                bold = snapshot?.danmakuBold ?: false,
                                                lines = snapshot?.danmakuLines ?: 0,
                                                topLines = snapshot?.danmakuTopLines ?: 0,
                                                bottomLines = snapshot?.danmakuBottomLines ?: 0,
                                                speedSeconds = (snapshot?.danmakuDurationMs ?: 8000L) / 1000,
                                                maxOnScreen = snapshot?.danmakuMaxOnScreen ?: 100,
                                                offsetSeconds = (snapshot?.danmakuTimeOffsetMs ?: 0L) / 1000,
                                            )
                                        }
                                        categoryIndex == 6 -> when (current.label) {
                                            "播放引擎" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "播放引擎",
                                                    lines = listOf(
                                                        "Exo：系统解码器，功耗低、兼容性好",
                                                        "MPV：自建解码链，支持更多封装与音轨",
                                                        "切换后下次播放生效",
                                                    ),
                                                )
                                            }
                                            "后台播放" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "后台播放",
                                                    lines = listOf(
                                                        "关闭：回到桌面立即停止播放",
                                                        "后台：在通知栏与后台继续播放",
                                                        "PiP：缩成画中画小窗继续播放",
                                                    ),
                                                )
                                            }
                                            "缓冲区" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "缓冲区",
                                                    lines = if (snapshot?.engineMpv == true) listOf(
                                                        "当前为 MPV 引擎：此项仅对 Exo 引擎生效",
                                                        "MPV 缓冲由内置 demuxer 缓存参数控制",
                                                    ) else listOf(
                                                        "起播前预读的秒数",
                                                        "数值越大越稳，但起播更慢、占用更多内存",
                                                    ),
                                                )
                                            }
                                            "渲染方式" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "渲染方式",
                                                    lines = if (snapshot?.engineMpv == true) listOf(
                                                        "当前为 MPV 引擎：固定使用 Surface 输出",
                                                        "Texture 选项仅在 Exo 引擎下生效",
                                                    ) else listOf(
                                                        "Surface：默认，支持隧道解码与 HDR",
                                                        "Texture：兼容部分 Surface 花屏的设备，不支持隧道解码",
                                                    ),
                                                )
                                            }
                                            "Dolby Vision 输出" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "Dolby Vision 输出",
                                                    lines = listOf(
                                                        "自动：按电视上报的能力协商",
                                                        "强制支持：始终按 Dolby Vision 输出",
                                                        "强制不支持：退回 HDR10 兼容输出",
                                                    ),
                                                )
                                            }
                                            "播放超时" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "播放超时",
                                                    lines = listOf(
                                                        "解析地址在超时内没有起播就自动换源",
                                                        "网速慢可调到 30 / 60 秒，快速切源可调到 5 / 10 秒",
                                                    ),
                                                )
                                            }
                                        }
                                        categoryIndex == 8 -> when (current.label) {
                                            "搜索线程" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "搜索线程",
                                                    lines = listOf(
                                                        "同时并发查询的站点数量",
                                                        "过低会变慢，过高可能触发站点限流",
                                                    ),
                                                )
                                            }
                                            "预加载线程" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosInfoCard(
                                                    title = "预加载线程",
                                                    lines = listOf(
                                                        "提前下载下一集的分片数量",
                                                        "仅 Exo 引擎生效，线程越多占用带宽越高",
                                                    ),
                                                )
                                            }
                                        }
                                        categoryIndex == 9 -> when (current.label) {
                                            "缓存大小" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosStoragePreview(
                                                    usedLabel = snapshot?.cacheSizeLabel ?: "—",
                                                    limitMb = snapshot?.preloadSizeMb ?: 512,
                                                    days = snapshot?.cacheDays ?: 30,
                                                )
                                                Spacer(Modifier.height(10.dp))
                                                Text(
                                                    text = stringResource(R.string.tvos_preload_size_hint),
                                                    style = TvosType.hint,
                                                    color = p.label3,
                                                )
                                            }
                                            "历史保留天数" -> {
                                                Spacer(Modifier.height(20.dp))
                                                TvosStoragePreview(
                                                    usedLabel = snapshot?.cacheSizeLabel ?: "—",
                                                    limitMb = snapshot?.preloadSizeMb ?: 512,
                                                    days = snapshot?.cacheDays ?: 30,
                                                )
                                            }
                                        }
                                    }
                                }

                                TvosSettingType.Model -> {
                                    TvosAiModelLibrary(
                                        options = aiModelOptions,
                                        currentCode = aiLanguage,
                                        installedCodes = aiInstalledCodes,
                                        downloadingCode = aiModelBridge?.downloadingCode?.value,
                                        queuedCodes = aiModelBridge?.queuedCodes?.value ?: emptyList(),
                                        onCancelQueue = { code -> aiModelBridge?.cancelQueued(code) },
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
                                        modifier = Modifier.weight(1f),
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
                                        Text(tvosText(current.value), style = TvosType.value, color = p.label2)
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            "S4.x 接线：动作 / 信息 / 模型 / 网盘空间",
                                            style = TvosType.hint,
                                            color = p.label3,
                                        )
                                    }
                                }

                                TvosSettingType.Action -> {
                                    val ds = ComposeDependencies.settingsDataSource
                                    fun reload() {
                                        snapshot = runCatching { ds.load() }.getOrNull()
                                    }
                                    when (current.label) {
                                        "跨端配置迁移" -> {
                                            Text(
                                                "在另一台设备输入本机地址即可拉取配置迁移包（不含 Cookie 与密钥）。也可直接拉取对方配置包，确认后批量导入。",
                                                style = TvosType.hint,
                                                color = p.label3,
                                            )
                                            Spacer(Modifier.height(16.dp))
                                            Text(
                                                "本机导出地址：" + runCatching { ds.configPushUrl().substringBefore("?").trimEnd('/') + "/config-bundle.json" }.getOrDefault("本机局域网IP:9978/config-bundle.json"),
                                                style = TvosType.hint,
                                                color = p.label2,
                                            )
                                            Spacer(Modifier.height(20.dp))
                                            TvosActionButton(
                                                text = "从对端地址拉取配置…",
                                                onClick = { lanInputTarget = "bundle" },
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                        }

                                        "跨端数据同步" -> {
                                            Text(
                                                "与局域网内另一台 OneFilm（TV/手机/PC）双向合并观看进度、收藏与历史。首次连接自动配对 Token，重复同步以最新修改时间合并。",
                                                style = TvosType.hint,
                                                color = p.label3,
                                            )
                                            Spacer(Modifier.height(20.dp))
                                            TvosActionButton(
                                                text = "输入对端地址同步…",
                                                onClick = { lanInputTarget = "sync" },
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                        }

                                        "字幕搜索 Token" -> {
                                            Text(
                                                text = "用于在线字幕搜索（Assrt），留空则跟随接口默认 Token",
                                                style = TvosType.hint,
                                                color = p.label3,
                                            )
                                            Spacer(Modifier.height(20.dp))
                                            TvosActionButton(
                                                text = "设置字幕 Token",
                                                onClick = { textEditLabel = "字幕搜索 Token" },
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                            val hasToken = !runCatching { ds.getSubtitleSearchToken() }.getOrNull().isNullOrBlank()
                                            if (hasToken) {
                                                Spacer(Modifier.height(14.dp))
                                                TvosActionButton(
                                                    text = "清空恢复接口默认",
                                                    onClick = {
                                                        runCatching { ds.setSubtitleSearchToken("") }
                                                        reload()
                                                        tipMessage = "已恢复使用接口默认 Token"
                                                    },
                                                )
                                            }
                                        }

                                        "清除缓存" -> {
                                            Text(
                                                text = stringResource(R.string.tvos_s060, current.value),
                                                style = TvosType.value,
                                                color = p.label2,
                                            )
                                            Spacer(Modifier.height(20.dp))
                                            TvosActionButton(
                                                text = "清除缓存",
                                                onClick = { pendingCacheClear = true },
                                                style = TvosButtonStyle.Danger,
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                            Spacer(Modifier.height(24.dp))
                                            TvosStoragePreview(
                                                usedLabel = current.value,
                                                limitMb = snapshot?.preloadSizeMb ?: 512,
                                                days = snapshot?.cacheDays ?: 30,
                                            )
                                        }

                                        "导出诊断" -> {
                                            val exportScope = androidx.compose.runtime.rememberCoroutineScope()
                                            TvosActionButton(
                                                text = stringResource(R.string.tvos_s061),
                                                onClick = {
                                                    exportScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                                        val path = runCatching { ds.exportDiagnostics() }
                                                            .getOrDefault("")
                                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                                            tipMessage = if (path.isBlank()) {
                                                                "导出失败，请检查存储权限"
                                                            } else {
                                                                hostContext.getString(R.string.tvos_s161, path)
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(
                                                title = "导出内容",
                                                lines = listOf(
                                                    "设备信息、应用版本、当前接口",
                                                    "最近一次崩溃日志（如有）",
                                                    "写入系统 Download 目录，可直接用文件管理器拷出",
                                                ),
                                            )
                                        }

                                        "自定义 UA" -> {
                                            // 内嵌编辑（用户 2026-12-07）：默认就是输入框 + 保存/取消，不再弹窗、不再有「编辑 UA」按钮。
                                            PanTextField(
                                                value = uaDraft,
                                                onValueChange = { uaDraft = it },
                                                placeholder = "留空使用默认 UA",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 64.dp),
                                                singleLine = true,
                                            )
                                            Spacer(Modifier.height(12.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                TvosActionButton(
                                                    text = "保存",
                                                    onClick = {
                                                        runCatching {
                                                            ComposeDependencies.settingsDataSource.setUa(uaDraft)
                                                        }
                                                        snapshot = runCatching {
                                                            ComposeDependencies.settingsDataSource.load()
                                                        }.getOrNull()
                                                        tipMessage = "已保存"
                                                    },
                                                    style = TvosButtonStyle.Primary,
                                                    modifier = Modifier.focusRequester(detailFocus),
                                                )
                                                TvosActionButton(
                                                    text = "取消",
                                                    onClick = { uaDraft = snapshot?.ua.orEmpty() },
                                                )
                                            }
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(
                                                title = "自定义 UA",
                                                lines = listOf(
                                                    "部分站点按 UA 返回不同清晰度",
                                                    "留空即恢复默认 UA",
                                                ),
                                            )
                                        }

                                        "重置 UA" -> {
                                            TvosActionButton(
                                                text = "重置为默认",
                                                onClick = { pendingResetUa = true },
                                                style = TvosButtonStyle.Danger,
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(
                                                title = "重置 UA",
                                                lines = listOf("清空自定义 UA，恢复应用内置 UA"),
                                            )
                                        }

                                        "弹幕屏蔽词" -> {
                                            Text(
                                                text = stringResource(R.string.tvos_s058, current.value),
                                                style = TvosType.value,
                                                color = p.label2,
                                            )
                                            Spacer(Modifier.height(20.dp))
                                            TvosActionButton(
                                                text = "编辑屏蔽词",
                                                onClick = { textEditLabel = "弹幕屏蔽词" },
                                                modifier = Modifier.focusRequester(detailFocus),
                                            )
                                            Spacer(Modifier.height(24.dp))
                                            TvosInfoCard(
                                                title = "屏蔽规则",
                                                lines = listOf(
                                                    "命中的弹幕不再显示",
                                                    "多个词用空格、逗号或换行分隔",
                                                ),
                                            )
                                        }

                                        "参与搜索的站点" -> {
                                            // 用户 2026-12-07：第三栏直接显示站点，不再弹「选择站点」面板。
                                            // 设置页直接启动时点播接口可能尚未载入，进到这一项就先拉一次配置。
                                            LaunchedEffect(categoryIndex, itemIndex) {
                                                val url = snapshot?.configUrl.orEmpty()
                                                if (searchSitesNow.isEmpty() && url.isNotBlank()) {
                                                    sitesLoading = true
                                                    val ds = ComposeDependencies.settingsDataSource
                                                    val timeoutJob = launch {
                                                        delay(com.onefilm.android.tv.compose.bridge.ConfigLoadMessages.TIMEOUT_MS)
                                                        ds.cancelConfigLoad(0)
                                                        sitesLoading = false
                                                    }
                                                    runCatching {
                                                        ds.loadConfig(0, url, "") { ok, _ ->
                                                            timeoutJob.cancel()
                                                            sitesLoading = false
                                                            if (ok) siteListRevision++
                                                        }
                                                    }
                                                } else {
                                                    sitesLoading = false
                                                }
                                            }
                                            TvosSearchSitesInline(
                                                sites = searchSitesNow,
                                                loading = sitesLoading,
                                                onToggle = { siteKey, enabled ->
                                                    runCatching {
                                                        ComposeDependencies.settingsDataSource
                                                            .setSearchSiteEnabled(siteKey, enabled)
                                                    }
                                                    siteListRevision++
                                                },
                                                onAll = { enabled ->
                                                    runCatching {
                                                        ComposeDependencies.settingsDataSource.setAllSearchSites(enabled)
                                                    }
                                                    siteListRevision++
                                                },
                                                onDone = { inlineSitesDone = true; zone = "items" },
                                                firstFocus = detailFocus,
                                                modifier = Modifier.fillMaxWidth().weight(1f),
                                            )
                                        }

                                        else -> {
                                            Text(tvosText(current.value), style = TvosType.value, color = p.label2)
                                            Spacer(Modifier.height(18.dp))
                                            Text(
                                                "S4.x 接线：动作 / 信息 / 模型 / 网盘空间",
                                                style = TvosType.hint,
                                                color = p.label3,
                                            )
                                        }
                                    }
                                    tipMessage?.let { msg ->
                                        Spacer(Modifier.height(18.dp))
                                        com.onefilm.android.tv.compose.design.tvos.TvosTip(
                                            text = msg,
                                            withPrefix = false,
                                        )
                                    }
                                }

                                TvosSettingType.Info -> {
                                    when (current.label) {
                                        "版本" -> {
                                            TvosAboutPreview(
                                                version = snapshot?.version ?: "—",
                                                latest = latestVersion.orEmpty(),
                                            )
                                        }
                                        "最新版本" -> {
                                            TvosAboutPreview(
                                                version = snapshot?.version ?: "—",
                                                latest = latestVersion.orEmpty(),
                                            )
                                            if (aboutLatestHasUpdate) {
                                                Spacer(Modifier.height(18.dp))
                                                TvosUpdateNotesCard(
                                                    version = latestVersion.orEmpty(),
                                                    notes = latestVersionNotes.orEmpty(),
                                                    focusRequester = detailFocus,
                                                    onExit = { zone = "items" },
                                                    onFocusMoveDown = {
                                                        runCatching { updateCheckFocus.requestFocus() }.isSuccess
                                                    },
                                                )
                                            } else {
                                                Spacer(Modifier.height(18.dp))
                                                TvosInfoCard(
                                                    title = "检查更新",
                                                    lines = listOf(
                                                        "最新版本来自更新清单，启动时自动读取",
                                                        "手动检查不受「忽略版本」影响；可在「存储与维护 → 检查更新」彻底关闭自动检查",
                                                    ),
                                                )
                                            }
                                            // 按钮放在 if/else 外：用户曾「忽略」当前最新版本时同样需要手动检查入口，不能被藏掉
                                            var manualChecking by remember(current.label) { mutableStateOf(false) }
                                            Spacer(Modifier.height(12.dp))
                                            TvosActionButton(
                                                text = if (manualChecking) "正在检查..." else "立即检查更新",
                                                onClick = {
                                                    if (!manualChecking) {
                                                        manualChecking = true
                                                        runCatching {
                                                            com.onefilm.android.tv.compose.bridge.ComposeDependencies.updateDataSource.checkManual { info ->
                                                                manualChecking = false
                                                                val handler = com.onefilm.android.tv.compose.bridge.ComposeDependencies.manualUpdateResultHandler
                                                                if (handler != null) {
                                                                    handler(info)
                                                                }
                                                            }
                                                        }.onFailure { manualChecking = false }
                                                    }
                                                },
                                                enabled = !manualChecking,
                                                modifier = Modifier.fillMaxWidth().focusRequester(updateCheckFocus),
                                            )
                                        }
                                        "官方网址" -> {
                                            // 直接显示二维码，2 倍尺寸并水平居中；不再叠一层按钮或说明。
                                            TvosQrPreview(
                                                bitmap = officialQr,
                                                label = "",
                                                modifier = Modifier.fillMaxWidth(),
                                                size = 426,
                                            )
                                        }
                                        "GitHub 项目" -> {
                                            TvosQrPreview(
                                                bitmap = githubQr,
                                                label = githubUrl,
                                                modifier = Modifier.fillMaxWidth(),
                                                size = 426,
                                            )
                                        }
                                        "渠道" -> {
                                            TvosChannelPreview(
                                                channel = snapshot?.channel.orEmpty(),
                                                version = snapshot?.version ?: "—",
                                                latest = latestVersion.orEmpty(),
                                            )
                                            Spacer(Modifier.height(18.dp))
                                            TvosInfoCard(
                                                title = "当前渠道",
                                                lines = listOf("渠道信息用于问题反馈与版本排查，不参与更新版本比较。"),
                                            )
                                        }
                                        "联系我们" -> {
                                            Box(
                                                modifier = Modifier.fillMaxWidth(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                androidx.compose.foundation.Image(
                                                    painter = androidx.compose.ui.res.painterResource(
                                                        com.onefilm.android.tv.compose.R.drawable.telegram_qr,
                                                    ),
                                                    contentDescription = "Telegram 交流群二维码",
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                    modifier = Modifier.size(426.dp),
                                                )
                                            }
                                        }
                                        else -> Text(tvosText(current.value), style = TvosType.value, color = p.label2)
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
                                            onBack = {
                                                refreshAddress(addressType)
                                                zone = "items"
                                            },
                                            hasStoredKey = addressLines.any { it.current && it.hasKey } || addressLines.any { it.hasKey && it.url == addressUrl },
                                            urlFieldFocus = addressUrlFocus,
                                            onClearKey = { pendingClearKey = true },
                                            onExitRightToItems = {
                                                zone = "items"
                                            },
                                            entryFocus = detailFocus,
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
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        Text(tvosText(current.value), style = TvosType.value, color = p.label2)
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

        if (addressErrorDialog) {
            com.onefilm.android.tv.compose.design.tvos.TvosLineLoadErrorDialog(
                title = stringResource(
                    if (addressErrorTimedOut) R.string.config_line_load_timeout_title
                    else R.string.config_line_load_failed_title,
                ),
                message = if (addressErrorTimedOut) {
                    stringResource(R.string.config_line_load_timeout_message, addressErrorLabel)
                } else {
                    stringResource(R.string.config_line_load_failed_message, addressErrorLabel, addressErrorDetail)
                },
                onRetry = {
                    addressErrorDialog = false
                    startAddressLoad(addressActiveType, addressActiveUrl, addressActiveName, addressActiveLine)
                },
                onChangeLine = { addressErrorDialog = false },
                onOpenConfig = {
                    addressErrorDialog = false
                    addressMessage = "请检查并修改地址后点击保存"
                    addressMessageError = true
                    runCatching { zone = "detail" }
                    runCatching { addressUrlFocus.requestFocus() }
                    runCatching { keyboardCtl?.show() }
                },
            )
        }
        pendingDelete?.let { line ->
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除线路",
                message = stringResource(R.string.tvos_s120, line.name.ifBlank { line.url }),
                confirmLabel = "删除",
                onConfirm = {
                    pendingDelete = null
                    deleteAddressLine(line)
                },
                onDismiss = { pendingDelete = null },
                    settingsStyle = true,
                )
        }
        pendingNetdiskDelete?.let { drive ->
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除空间",
                message = stringResource(R.string.tvos_s119, drive.name.ifBlank { netdiskTypeLabel(drive.type) }),
                confirmLabel = "删除",
                onConfirm = {
                    pendingNetdiskDelete = null
                    runCatching { ComposeDependencies.netdiskDataSource.deleteDrive(drive.id) }
                    netdiskEditing = null
                    netdiskRevision++
                },
                onDismiss = { pendingNetdiskDelete = null },
                    settingsStyle = true,
                )
        }
        pendingModelDelete?.let { code ->
            val label = aiModelOptions.firstOrNull { it.code == code }?.label ?: code
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "删除当前模型",
                message = stringResource(R.string.tvos_s121, label),
                confirmLabel = "删除",
                onConfirm = {
                    pendingModelDelete = null
                    runCatching { aiModelBridge?.delete(code) }
                    aiModelsRevision++
                    aiInstalled = aiModelBridge?.isInstalled(aiLanguage) == true
                },
                onDismiss = { pendingModelDelete = null },
                    settingsStyle = true,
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
                    var clearedOk = false
                    if (type == 4 || type == 5) {
                        val savedTargetUrl = addressLines.firstOrNull { it.hasKey && it.current }?.url
                            ?: addressLines.firstOrNull { it.hasKey }?.url
                            ?: addressUrl.trim()
                        runCatching {
                            ComposeDependencies.settingsDataSource.clearEndpointKey(type, savedTargetUrl)
                            clearedOk = true
                        }
                    }
                    addressKey = ""
                    reloadSnapshot()
                    refreshAddress(type)
                    addressMessage = if (clearedOk) "密钥已清除" else "清除失败，请重试"
                    addressMessageError = !clearedOk
                },
                onDismiss = { pendingClearKey = false },
                    settingsStyle = true,
                )
        }
        if (pendingCacheClear) {
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "清除缓存",
                message = "清除后首页与详情的临时数据、图片缓存都会重新加载。确定清除？",
                confirmLabel = "清除",
                confirmStyle = TvosButtonStyle.Danger,
                onConfirm = {
                    pendingCacheClear = false
                    val ds = ComposeDependencies.settingsDataSource
                    runCatching { ds.clearCache() }
                    cacheRevision++
                    tipMessage = "缓存已清除"
                },
                onDismiss = { pendingCacheClear = false },
                    settingsStyle = true,
                )
        }
        if (pendingResetUa) {
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = "重置 UA",
                message = "清空自定义 UA，恢复应用内置 UA？",
                confirmLabel = "重置",
                confirmStyle = TvosButtonStyle.Danger,
                onConfirm = {
                    pendingResetUa = false
                    val ds = ComposeDependencies.settingsDataSource
                    runCatching { ds.resetUa() }
                    snapshot = runCatching { ds.load() }.getOrNull()
                    tipMessage = "已恢复默认 UA"
                },
                onDismiss = { pendingResetUa = false },
                    settingsStyle = true,
                )
        }
        textEditLabel?.let { label ->
            val isUa = label == "自定义 UA"
            val isToken = label == "字幕搜索 Token"
            val ds = ComposeDependencies.settingsDataSource
            TvosTextEditDialog(
                title = label,
                hint = when {
                    isUa -> "部分站点按 UA 返回不同清晰度；留空即恢复默认 UA。"
                    isToken -> "填写在线字幕搜索（Assrt）Token；留空保存即恢复接口默认配置。"
                    else -> "多个词用空格、逗号或换行分隔，命中的弹幕不再显示。"
                },
                initial = when {
                    isUa -> snapshot?.ua.orEmpty()
                    isToken -> runCatching { ds.getSubtitleSearchToken() }.getOrNull().orEmpty()
                    else -> snapshot?.danmakuBlockWords.orEmpty()
                },
                placeholder = when {
                    isUa -> "留空使用默认 UA"
                    isToken -> "粘贴字幕 Token，留空跟随接口默认"
                    else -> "输入要屏蔽的词"
                },
                onConfirm = { value ->
                    when {
                        isUa -> runCatching { ds.setUa(value) }
                        isToken -> runCatching { ds.setSubtitleSearchToken(value.trim()) }
                        else -> runCatching { ds.setDanmakuBlockWords(value) }
                    }
                    textEditLabel = null
                    snapshot = runCatching { ds.load() }.getOrNull()
                    tipMessage = if (isToken) "字幕 Token 已保存" else "已保存"
                },
                onDismiss = { textEditLabel = null },
                    settingsStyle = true,
                )
        }

        // 跨端配置迁移 / 数据同步地址输入弹窗（TV D-pad）
        var lanSyncTokenDraft by remember { androidx.compose.runtime.mutableStateOf("") }
        lanInputTarget?.let { target ->
            if (target == "sync") {
                // 数据同步使用双输入面板：地址 + 可选对端 Token，并提供本机 Token 展示与重置配对按钮
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { lanInputTarget = null; lanSyncTokenDraft = "" },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    var addrState by remember { androidx.compose.runtime.mutableStateOf("") }
                    var tokenState by remember { androidx.compose.runtime.mutableStateOf(lanSyncTokenDraft) }
                    var localToken by remember { androidx.compose.runtime.mutableStateOf(com.onefilm.android.tv.compose.bridge.LanSyncClient.localPairToken()) }
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.width(780.dp).clip(shape).background(p.card).border(1.dp, p.ring, shape).padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("局域网数据同步", style = TvosType.heading.copy(fontSize = 28.sp), color = p.label)
                        Text("输入对方地址（如 192.168.1.10:9978）。若曾各自配对过不同 Token，填入对方 Token 即可连接。", style = TvosType.hint.copy(fontSize = 20.sp), color = p.label2)
                        com.onefilm.android.tv.compose.design.tvos.TvosField(label = "对方地址", value = addrState, onValueChange = { addrState = it }, placeholder = "192.168.1.10:9978")
                        com.onefilm.android.tv.compose.design.tvos.TvosField(label = "对方 Token（选填）", value = tokenState, onValueChange = { tokenState = it; lanSyncTokenDraft = it }, placeholder = "留空使用本机已保存 Token")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("本机 Token：${localToken.take(8)}…", style = TvosType.hint.copy(fontSize = 18.sp), color = p.label2, modifier = Modifier.weight(1f))
                            TvosActionButton(
                                text = "重置本机 Token",
                                onClick = {
                                    localToken = com.onefilm.android.tv.compose.bridge.LanSyncClient.resetPairToken()
                                    tipMessage = "已重置本机配对 Token"
                                },
                                style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Secondary,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvosActionButton(
                                text = "取消",
                                onClick = { lanInputTarget = null; lanSyncTokenDraft = "" },
                                style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Secondary,
                                modifier = Modifier.weight(1f),
                            )
                            TvosActionButton(
                                text = "开始同步",
                                onClick = {
                                    val addr = addrState.trim()
                                    if (addr.isEmpty()) {
                                        tipMessage = "地址不能为空"
                                    } else {
                                        lanSyncTokenDraft = ""
                                        lanInputTarget = null
                                        tipMessage = "正在同步…"
                                        lanScope.launch {
                                            val (ok, msg) = com.onefilm.android.tv.compose.bridge.LanSyncClient.syncWithPeer(addr, tokenState)
                                            if (ok) reloadSnapshot()
                                            tipMessage = msg
                                        }
                                    }
                                },
                                style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Primary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                TvosTextEditDialog(
                    title = "从对端导入配置",
                    hint = "输入对方局域网地址（如 192.168.1.10:9978），对方需与本机处于同一局域网。",
                    initial = "",
                    placeholder = "192.168.1.10:9978",
                    onConfirm = { value ->
                        lanInputTarget = null
                        val addr = value.trim()
                        if (addr.isEmpty()) {
                            tipMessage = "地址不能为空"
                        } else {
                            tipMessage = "正在拉取配置…"
                            lanScope.launch {
                                val (bundle, err) = com.onefilm.android.tv.compose.bridge.LanSyncClient.fetchConfigBundle(addr)
                                if (bundle != null) {
                                    pendingBundleImport = bundle
                                    tipMessage = null
                                } else {
                                    tipMessage = err
                                }
                            }
                        }
                    },
                    onDismiss = { lanInputTarget = null },
                    settingsStyle = true,
                )
            }
        }

        // 导入前原生确认弹窗：列出将导入的线路名称与域名，确认后才批量导入（R2D-111）
        pendingBundleImport?.let { bundle ->
            val linesSummary = remember(bundle) { com.onefilm.android.tv.compose.bridge.ConfigBundleRules.summaryLineDomains(bundle) }
            com.onefilm.android.tv.compose.design.component.AppDialog(
                title = "确认导入配置包？",
                subtitle = "将导入/更新 ${bundle.vodLines.size} 条点播线路、${bundle.liveLines.size} 条直播线路（不含密钥）",
                onDismiss = { pendingBundleImport = null },
                actions = {
                    TvosActionButton(
                        text = "确认导入",
                        style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Primary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            pendingBundleImport = null
                            tipMessage = "正在导入配置…"
                            lanScope.launch {
                                val msg = com.onefilm.android.tv.compose.bridge.LanSyncClient.applyConfigBundle(
                                    ComposeDependencies.settingsDataSource, bundle,
                                )
                                reloadSnapshot()
                                tipMessage = msg
                            }
                        },
                    )
                    TvosActionButton(
                        text = "取消",
                        style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { pendingBundleImport = null },
                    )
                },
            ) {
                if (linesSummary.isEmpty()) {
                    Text("配置包内没有可导入的线路或接口", style = TvosType.hint, color = p.label2)
                } else {
                    linesSummary.take(12).forEach { line ->
                        Text("• $line", style = TvosType.hint, color = p.label)
                    }
                    if (linesSummary.size > 12) {
                        Text("…共 ${linesSummary.size} 项", style = TvosType.hint, color = p.label2)
                    }
                }
            }
        }
    }
}


/** 弹幕行数标签：0 = 自动。 */
@androidx.compose.runtime.Composable
private fun tvosRowsLabel(lines: Int): String = if (lines <= 0) "自动" else androidx.compose.ui.res.stringResource(R.string.tvos_s005, lines)

/** 弹幕时间偏移标签：+1s / -2s / 0s。 */
private fun tvosOffsetLabel(ms: Long): String {
    val seconds = ms / 1000
    return when {
        seconds > 0 -> "+${seconds}s"
        seconds < 0 -> "${seconds}s"
        else -> "0s"
    }
}

/**
 * 设置页进程内缓存。
 *
 * 进入设置一次性读盘 + 生成 1024px 二维码约 2s；缓存后再次进入直接复用。
 * 设置保存后页面会重新 load，并通过 LaunchedEffect(snapshot) 写回这里。
 */
internal object TvosSettingsCache {
    var snapshot: com.onefilm.android.tv.compose.bridge.SettingsSnapshot? = null
    var sites: List<com.onefilm.android.tv.compose.bridge.SearchSiteItem>? = null
    var sitesConfigUrl: String? = null
    var officialQr: android.graphics.Bitmap? = null
    var githubQr: android.graphics.Bitmap? = null

    private const val OFFICIAL_URL = "https://film.onetv.de5.net/"
    private const val GITHUB_URL = "https://github.com/Viciy2023/Onefilm"

    @Volatile
    private var warming = false

    /**
     * 后台预热：App 启动后不久在 IO 线程读盘、解析站点、生成二维码。
     * 打开设置时直接命中缓存，不再现场加载。
     */
    fun warmUp(scope: kotlinx.coroutines.CoroutineScope) {
        // 仅预热设置快照与搜索源列表，不预画两张 1024px 二维码（避免常驻 8MB 位图）
        if (warming || snapshot != null) return
        warming = true
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { ComposeDependencies.settingsDataSource.load() }
                .getOrNull()
                ?.let { snapshot = it }
            runCatching { ComposeDependencies.settingsDataSource.searchSites() }
                .getOrDefault(emptyList())
                .takeIf { it.isNotEmpty() }
                ?.let { sites = it }
            warming = false
        }
    }
}

/**
 * 主题透明度滑杆：可聚焦，左右键每次 2% 调节；也支持拖动。
 */
@Composable
private fun TvosAlphaSlider(
    value: Float,
    onChange: (Float) -> Unit,
    firstFocus: FocusRequester,
) {
    val p = LocalTvosPalette.current
    var focused by remember { androidx.compose.runtime.mutableStateOf(false) }
    val percent = (value * 100f).toInt().coerceIn(0, 100)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$percent%", style = TvosType.value.copy(fontSize = 26.sp), color = p.label)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(p.sel)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) p.focus else p.ring,
                    shape = RoundedCornerShape(14.dp),
                )
                .focusRequester(firstFocus)
                .onFocusChanged { focused = it.isFocused }
                .onKeyEvent { event ->
                    if (event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                        return@onKeyEvent false
                    }
                    when (event.key) {
                        androidx.compose.ui.input.key.Key.DirectionLeft -> {
                            onChange(value - 0.02f)
                            true
                        }
                        androidx.compose.ui.input.key.Key.DirectionRight -> {
                            onChange(value + 0.02f)
                            true
                        }
                        else -> false
                    }
                }
                .focusable()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.track),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(value.coerceIn(0f, 1f))
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (focused) p.focus else p.label2),
                )
            }
        }
    }
}