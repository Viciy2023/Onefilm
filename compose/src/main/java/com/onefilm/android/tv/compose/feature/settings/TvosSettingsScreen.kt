package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.onefilm.android.tv.compose.design.tvos.TvosInfoCard
import com.onefilm.android.tv.compose.design.tvos.TvosLanguageSample
import com.onefilm.android.tv.compose.design.tvos.TvosOptionGrid
import com.onefilm.android.tv.compose.design.tvos.TvosPanel
import com.onefilm.android.tv.compose.design.tvos.TvosPosterPreview
import com.onefilm.android.tv.compose.design.tvos.TvosPreviewHint
import com.onefilm.android.tv.compose.design.tvos.TvosSegmentedControl
import com.onefilm.android.tv.compose.design.tvos.TvosSplashPreview
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosThemePreview
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.TvosWallpaperCards
import kotlinx.coroutines.delay

/**
 * S4.0：设置面板三栏骨架。
 *
 * 左：11 分类；中：当前分类全部设置项；右：当前项设置区。
 * 本阶段开关/选择为本地状态，地址/动作/信息/模型/网盘在 S4.x 接线到 SettingsDataSource。
 */
private enum class TvosSettingType { Switch, Choice, Url, Action, Info, Model, Space }

private data class TvosSettingItem(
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
        TvosSettingItem("点播接口", TvosSettingType.Url, "http://192.168.1.81:8899/onefilm/stable.json"),
        TvosSettingItem("直播接口", TvosSettingType.Url, "http://192.168.1.20:8899/onefilm/live.json"),
        TvosSettingItem("EPG 接口", TvosSettingType.Url, "跟随直播接口"),
        TvosSettingItem("壁纸接口", TvosSettingType.Url, "https://www.loliapi.com/acg/"),
        TvosSettingItem("弹幕 API", TvosSettingType.Url, "http://192.168.1.81:9321"),
        TvosSettingItem("MTranServer字幕接口", TvosSettingType.Url, "http://192.168.1.25:8989"),
        TvosSettingItem("AI字幕模型接口", TvosSettingType.Url, "https://api.deepseek.com"),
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

@Composable
fun TvosSettingsScreen(initialCategory: Int = 0) {
    TvosTheme(darkTheme = true) {
        val p = LocalTvosPalette.current
        var categoryIndex by remember { mutableIntStateOf(initialCategory.coerceIn(0, CATALOG.lastIndex)) }
        var itemIndex by remember { mutableIntStateOf(0) }
        val values = remember { mutableStateMapOf<String, String>() }
        val toggles = remember { mutableStateMapOf<String, Boolean>() }
        // 中栏值即时同步：设计 §3 要求「选项/开关 OK 后状态同步到中栏的值」，不等重启重读快照。
        val rowOverrides = remember { mutableStateMapOf<Int, String>() }
        var zone by remember { androidx.compose.runtime.mutableStateOf("cats") }
        val navFocus = remember { List(CATALOG.size) { FocusRequester() } }
        val itemFocus = remember { List(20) { FocusRequester() } }
        val detailFocus = remember { FocusRequester() }

        val category = CATALOG[categoryIndex]
        val snapshot = remember {
            runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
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

        val items = remember(categoryIndex, snapshot, languageLabels, dohOptions, wallpaperOptions) {
            category.items.map { item ->
                when {
                    item.label == "识别模型" -> item.copy(
                        value = "已装 2 / ${ComposeDependencies.tvosCatalog?.aiModelOptions()?.size ?: 11}",
                    )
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
        val current = items[itemIndex.coerceIn(0, items.lastIndex)]
        val key = "$categoryIndex/$itemIndex"

        fun applyChoice(label: String, optionIndex: Int, option: String) {
            values[key] = option
            rowOverrides[categoryIndex * 100 + itemIndex] = option
            if (categoryIndex != 1) return
            val ds = ComposeDependencies.settingsDataSource
            runCatching {
                when (label) {
                    "启动页" -> ds.setStartupTarget(optionIndex)
                    "界面语言" -> languageTags.getOrNull(optionIndex)?.let {
                        com.onefilm.android.tv.compose.bridge.LanguageBridge.apply(it)
                    }
                    "外观主题" -> {
                        ds.setThemeMode(optionIndex)
                        com.onefilm.android.tv.compose.design.ThemeController.apply(optionIndex)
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

        LaunchedEffect(zone, categoryIndex, itemIndex) {
            delay(30)
            runCatching {
                when (zone) {
                    "cats" -> navFocus[categoryIndex].requestFocus()
                    "items" -> itemFocus[itemIndex.coerceIn(0, itemFocus.lastIndex)].requestFocus()
                    "detail" -> detailFocus.requestFocus()
                }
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
                                // 显式把焦点交给右栏第一个控件：默认焦点搜索在分段控件上找不到目标。
                                if (current.type == TvosSettingType.Switch || current.type == TvosSettingType.Choice) {
                                    zone = "detail"
                                    true
                                } else {
                                    false
                                }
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
                    .padding(horizontal = 80.dp, vertical = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 左：分类
                Column(
                    modifier = Modifier
                        .width(300.dp)
                        .fillMaxHeight()
                        .onFocusChanged { if (it.hasFocus) zone = "cats" },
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
                                Text(cat.title, style = TvosType.value.copy(fontSize = 24.sp), color = Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                .onFocusChanged { if (it.hasFocus) zone = "items" }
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
                                            Text(item.label, style = TvosType.row, color = Color.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            text = when (item.type) {
                                                TvosSettingType.Switch -> if (toggles["$categoryIndex/$index"] ?: item.on) "开启" else "关闭"
                                                else -> rowOverrides[categoryIndex * 100 + index] ?: item.value
                                            },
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
                                .onFocusChanged { if (it.hasFocus) zone = "detail" }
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
                                Text(current.label, style = TvosType.page, color = p.label)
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
                                    }
                                }

                                else -> {
                                    Text(current.value, style = TvosType.value, color = p.label2)
                                    Spacer(Modifier.height(18.dp))
                                    Text(
                                        "S4.x 接线：地址编辑 / 动作 / 信息 / 模型 / 网盘空间",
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
}
