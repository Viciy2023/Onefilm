package com.onefilm.android.tv.compose.bridge

import android.graphics.Bitmap

data class SettingsSnapshot(
    val engineMpv: Boolean,
    val background: Int,
    val bufferSeconds: Int,
    val playTimeoutSeconds: Int,
    val renderTexture: Boolean,
    val tunnel: Boolean,
    val audioPassThrough: Boolean,
    val audioPrefer: Boolean,
    val videoPrefer: Boolean,
    val dvPolicyLabel: String,
    val subtitleStyle: Int,
    val subtitleScale: Float,
    val subtitlePosition: Float,
    val subtitleColorLabel: String,
    val subtitleEdgeWidth: Float,
    val danmakuBlockWords: String,
    val danmakuShow: Boolean,
    val danmakuLoad: Boolean = false,
    val danmakuAuto: Boolean = false,
    val danmakuApi: String = "",
    val danmakuScale: Float,
    val danmakuTransparency: Float,
    val danmakuDurationMs: Long,
    val danmakuLines: Int,
    val preloadEnabled: Boolean,
    val preloadNext: Boolean,
    val preloadThreads: Int,
    val preloadSizeMb: Int,
    val ua: String,
    val version: String,
    val configUrl: String,
    val liveConfigUrl: String,
    val wallConfigUrl: String,
    /** 用户配置的 EPG 地址；为空表示跟随直播接口的 x-tvg-url。 */
    val epgUrl: String = "",
    /** 用户给 EPG 接口起的名称；为空时界面显示「EPG 接口」。 */
    val epgName: String = "",
    /** 启动页目标：0=点播界面，1=直播。 */
    val startupTarget: Int = 0,
    /** 已保存的 EPG 接口列表（current 表示当前生效）。 */
    val epgSaved: List<EpgEntry> = emptyList(),
    val incognito: Boolean,
    val aiSubtitleEnabled: Boolean = false,
    val dohLabel: String,
    val themeMode: Int,
    val posterStyle: Int = 0,
    val cacheDays: Int,
    val cacheSizeLabel: String,
    val wallpaperLabel: String,
    val forceUpdate: Boolean,
    /** 「检查更新」总开关，默认开。 */
    val updateCheck: Boolean = true,
    val searchThreads: Int = 16,
    val adblock: Boolean = true,
    /** 直播频道收藏总开关：关闭后底栏不显示收藏、频道面板不显示收藏组（数据保留）。 */
    val liveFavoriteEnabled: Boolean = true,
    val danmakuStyle: Int = 1,
    val danmakuColorMode: Int = 0,
    val danmakuBold: Boolean = true,
    val danmakuTopLines: Int = 3,
    val danmakuBottomLines: Int = 3,
    val danmakuTimeOffsetMs: Long = 0L,
    val danmakuMaxOnScreen: Int = 100,
    /** 当前安装渠道（TV / LITE / Mobile / Windows · ABI 或架构）。 */
    val channel: String = "",
)

/** 搜索线程候选值，设置页与搜索实现共用。 */
val SEARCH_THREAD_OPTIONS = listOf(12, 16, 24, 36, 48)

/** 弹幕接口探活结果：ok 表示连接可用，detail 是版本号 / HTTP 状态 / 异常摘要。 */
data class DanmakuProbeResult(val ok: Boolean, val detail: String)

/** 搜索源勾选项。 */
data class SearchSiteItem(
    val key: String,
    val name: String,
    val enabled: Boolean,
)

data class ConfigLine(
    val name: String,
    val url: String,
    val current: Boolean,
    val type: Int = 0,
    /** 0=未探测 1=单仓 2=多仓，仅用于「配置」列表的标签。 */
    val kind: Int = 0,
    /** 大模型端点的模型名（Config.home），仅 type=5 有值。 */
    val model: String = "",
    /** 该线路是否已保存密钥（仅 type=4/5），用于列表上的「已存密钥」标记。 */
    val hasKey: Boolean = false,
)

/** 已保存的 EPG 接口；current 表示当前生效（与直播接口的已保存线路同一套状态语义）。 */
data class EpgEntry(
    val name: String,
    val url: String,
    val current: Boolean = false,
)

/** Compose 设置页与旧 *Setting 类的桥接。 */
interface SettingsDataSource {
    /** 搜索并发候选档（LITE 低内存端提供 4/8 档，默认保持原档位兼容各端）。 */
    fun searchThreadOptions(): List<Int> = SEARCH_THREAD_OPTIONS
    fun load(): SettingsSnapshot

    /** 服务端最新版本号；失败返回空串。 */
    suspend fun latestVersion(): String = ""

    /** 服务端最新版本更新说明（更新清单 body）；失败返回空串。 */
    suspend fun latestVersionNotes(): String = ""

    /** 当前生效的 EPG 地址；空串表示跟随直播接口。 */
    fun epgUrlNow(): String = ""

    /** 保存用户配置的 EPG 地址；传空串即恢复「跟随直播接口」。 */
    fun setEpgUrl(url: String) {}

    /** EPG 接口名称（与点播/直播接口一致，可留空）。 */
    fun setEpgName(name: String) {}

    /** 启动页目标：0=点播界面，1=直播。 */
    fun setStartupTarget(target: Int) {}

    /** 保存一条 EPG 接口并设为当前（已存在同地址则更新名称）。 */
    fun saveEpg(name: String, url: String) {}

    /** 把已保存的 EPG 设为当前。 */
    fun selectEpg(url: String) {}

    /** 删除一条非当前的已保存 EPG。 */
    fun deleteEpg(url: String) {}

    /** EPG 地址探活：ok 表示能下载到节目单内容。 */
    suspend fun probeEpg(url: String): DanmakuProbeResult = DanmakuProbeResult(false, "")

    /** 缓存目录大小可能很大，后台计算，避免打开设置时阻塞主线程。 */
    suspend fun refreshCacheSize(): String = ""

    /** 当前设备是否具备可用的 MPV 运行时（默认 true，未覆盖时保持原有可选行为）。 */
    fun isMpvAvailable(): Boolean = true
    /** 当前包是否内置了可用的软解扩展（LITE 无软解扩展返回 false 隐藏软硬解切换假入口）。 */
    fun isSoftDecodeAvailable(): Boolean = true
    /** 「预加载下一集」开关真实值。 */
    fun isPreloadNextEnabled(): Boolean = true
    /** 字幕搜索 Token（供后续手机端输入设置挂载使用）。 */
    fun getSubtitleSearchToken(): String = ""
    fun setSubtitleSearchToken(token: String) {}
    fun setEngine(mpv: Boolean)
    fun setBackground(mode: Int)
    fun setBufferSeconds(seconds: Int)
    fun setRenderTexture(texture: Boolean)
    fun setTunnel(enabled: Boolean)
    fun setAudioPassThrough(enabled: Boolean)
    fun setAudioPrefer(enabled: Boolean)
    fun setVideoPrefer(enabled: Boolean)
    fun cycleDolbyVisionPolicy()

    /** Dolby Vision 输出策略：0=自动 1=强制支持 2=强制不支持。 */
    fun setDolbyVisionPolicy(index: Int) {}

    /** 播放超时（秒）。 */
    fun setPlayTimeout(seconds: Int) {}

    fun setSubtitleStyle(style: Int)
    fun setSubtitleScale(scale: Float)
    fun setSubtitlePosition(position: Float)
    fun setSubtitleEdgeWidth(width: Float)
    fun setDanmakuBlockWords(words: String)
    fun cycleSubtitleColor()

    /** 字幕颜色：按固定顺序（白/黄/青/绿/橙）直接选。 */
    fun setSubtitleColor(index: Int) {}

    fun setDanmakuShow(show: Boolean)
    fun setDanmakuLoad(enabled: Boolean)
    fun setDanmakuAuto(enabled: Boolean)
    fun setDanmakuApi(url: String)

    /** 探活弹幕接口：先试 /api/config，再按真实请求方式发一次极轻量搜索。 */
    suspend fun probeDanmakuApi(url: String): DanmakuProbeResult = DanmakuProbeResult(false, "")

    /** 倍速预设（来自 SpeedSetting），播放器菜单循环使用。 */
    fun speedPresets(): FloatArray = floatArrayOf(0.5f, 0.8f, 1f, 1.2f, 1.5f, 2f, 3f, 5f)
    fun setDanmakuScale(scale: Float)
    fun setDanmakuTransparency(value: Float)
    fun setDanmakuDuration(ms: Long)
    fun setDanmakuLines(lines: Int)
    fun setDanmakuStyle(mode: Int)
    fun setDanmakuColorMode(mode: Int)
    fun setDanmakuBold(bold: Boolean)
    fun setDanmakuTopLines(lines: Int)
    fun setDanmakuBottomLines(lines: Int)
    fun setDanmakuTimeOffsetMs(offset: Long)
    fun setDanmakuMaxOnScreen(value: Int)

    fun setPreloadEnabled(enabled: Boolean)
    fun setPreloadNext(enabled: Boolean)
    fun setPreloadThreads(threads: Int)
    fun setPreloadSizeMb(sizeMb: Int)

    fun resetUa()
    /** 设置自定义 UA；空串表示恢复默认。 */
    fun setUa(ua: String) {}
    /** 后台播放模式：0=关，1=后台播放，2=画中画。 */
    fun backgroundMode(): Int = 2

    /** 播放时的 m3u8 广告过滤开关。 */
    fun setAdblock(enabled: Boolean) {}

    /** 直播频道收藏总开关（同步读取，供菜单构建使用）。 */
    fun liveFavoriteEnabled(): Boolean = true

    fun setLiveFavorite(enabled: Boolean) {}

    fun loadConfig(
        type: Int,
        url: String,
        name: String = "",
        onResult: (Boolean, String) -> Unit,
    )

    /** 取消/作废正在进行的配置加载（超时、返回或切换其他线路时调用）。 */
    fun cancelConfigLoad(type: Int = -1) {}
    fun configLines(type: Int): List<ConfigLine>
    fun allConfigLines(): List<ConfigLine>
    fun deleteConfigLine(type: Int, url: String)

    /** 额外接口（3=弹幕, 4=MTran, 5=大模型）：保存一条线路并设为当前。 */
    fun saveEndpointLine(type: Int, name: String, url: String, key: String, model: String) {}

    /** 额外接口：把已保存线路设为当前（含密钥/模型）。 */
    fun applyEndpointLine(type: Int, url: String) {}

    /** 额外接口：清除指定线路保存的密钥。 */
    fun clearEndpointKey(type: Int, url: String) {}

    /** 后台探测未加载过的接口是单仓还是多仓（用于「配置」列表标签）。 */
    suspend fun detectConfigKinds() {}

    /** 当前多仓（仓库）名称；不是多仓时为空串。 */
    fun depotName(): String = ""

    /** 当前仓库包含的线路；不是多仓时为空列表。 */
    fun depotLines(): List<ConfigLine> = emptyList()

    /** 切换仓库里的某条线路（等价于加载这条线路的接口配置）。 */
    fun selectDepotLine(url: String, name: String, onResult: (Boolean, String) -> Unit) {
        loadConfig(0, url, name, onResult)
    }
    /** UI 专用：直接设置 DoH（传 Doh 的 JSON 字符串；空串=跟随配置）。 */
    fun setDoh(value: String) {}
    /** DoH 预设列表（显示名 -> 存储值），供弹窗选项使用。 */
    fun dohOptions(): List<Pair<String, String>> = emptyList()
    fun cycleDoh()
    fun cyclePlayTimeout()
    fun setIncognito(enabled: Boolean)
    fun setForceUpdate(enabled: Boolean)

    /** 「检查更新」总开关：关掉后彻底不再检查版本。 */
    fun setUpdateCheck(enabled: Boolean) {}
    fun configPushUrl(): String
    /** 直播接口推送二维码地址（默认回退 configPushUrl 保持兼容，网页显式带 target=live）。 */
    fun liveConfigPushUrl(): String = configPushUrl()
    /** 远程搜索推送地址（9978 网页的搜索页，tab=1）；空字符串表示不可用。 */
    fun searchPushUrl(): String = ""
    fun qrBitmap(content: String, size: Int): Bitmap?
    fun setThemeMode(mode: Int)
    fun setPosterStyle(style: Int)
    fun setCacheDays(days: Int)
    fun clearCache()
    /** UI 专用：直接设置壁纸值（0–6，对应 Setting.getWall；6 为自定义壁纸）。 */
    fun setWallpaper(value: Int) {}

    /** 自定义壁纸（value=6）：本机是否已存图片。 */
    fun hasCustomWallpaper(): Boolean = false

    /** 自定义壁纸（value=6）：从系统选图 Uri 保存到应用私有目录，返回 Pair(成功, 失败原因)。 */
    fun saveCustomWallpaperFromUri(uri: android.net.Uri): Pair<Boolean, String?> =
        false to "当前版本不支持自定义壁纸"

    /** 自定义壁纸（value=6）：加载卡片缩略图。 */
    fun loadCustomWallpaperPreview(maxDim: Int = 480): android.graphics.Bitmap? = null

    fun cycleWallpaper()

    /** 搜索线程数（12/16/24/36/48）。 */
    fun setSearchThreads(threads: Int) {}

    /** 当前点播接口下所有可搜索站点，按配置顺序返回。 */
    fun searchSites(): List<SearchSiteItem> = emptyList()

    /** 勾选/取消单个站点是否参与搜索。 */
    fun setSearchSiteEnabled(key: String, enabled: Boolean) {}

    /** 一次勾选/取消全部站点。 */
    fun setAllSearchSites(enabled: Boolean) {}

    /** 导出诊断信息（环境 + 最近一次崩溃）到 Download 目录，返回路径；失败返回空串。 */
    fun exportDiagnostics(): String = ""

    /** 首次启动是否展示存储权限说明。 */
    /** AI 字幕：总开关（默认关）。 */
    fun aiSubtitleEnabled(): Boolean = false

    fun setAiSubtitleEnabled(enabled: Boolean) {}

    /** AI 字幕：模型是否已安装可用（宿主探测）。 */
    fun aiSubtitleAvailable(): Boolean = false

    /** AI 字幕：模型状态描述（用于设置页展示）。 */
    fun aiSubtitleModelLabel(): String = ""

    fun shouldShowStorageIntro(): Boolean = false

    fun markStorageIntroDone() {}
}
