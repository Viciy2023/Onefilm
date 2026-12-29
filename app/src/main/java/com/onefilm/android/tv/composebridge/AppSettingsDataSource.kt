package com.onefilm.android.tv.composebridge

import android.content.Context
import android.net.Uri
import com.onefilm.android.tv.compose.R

import androidx.media3.common.DolbyVisionOutputPolicy
import com.onefilm.android.tv.App
import com.onefilm.android.tv.api.config.LiveConfig
import com.onefilm.android.tv.api.config.WallConfig
import com.onefilm.android.tv.bean.Config
import com.onefilm.android.tv.bean.DepotStore
import com.onefilm.android.tv.impl.Callback
import com.github.catvod.bean.Doh
import com.onefilm.android.tv.BuildConfig
import com.onefilm.android.tv.event.ServerEvent
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import com.onefilm.android.tv.compose.bridge.SettingsSnapshot
import com.onefilm.android.tv.compose.bridge.SearchSiteItem
import com.onefilm.android.tv.composebridge.SearchSettings
import com.onefilm.android.tv.compose.bridge.ServerEventBridge
import com.onefilm.android.tv.compose.bridge.HomeFeedCache
import com.onefilm.android.tv.compose.bridge.DetailCache
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.bridge.DanmakuProbeResult
import com.onefilm.android.tv.compose.bridge.EpgEntry
import com.github.catvod.net.OkHttp
import okhttp3.FormBody
import okhttp3.Request
import com.onefilm.android.tv.setting.DanmakuSetting
import com.onefilm.android.tv.setting.DecodeSetting
import com.onefilm.android.tv.setting.PlayerSetting
import com.onefilm.android.tv.setting.PreloadSetting
import com.onefilm.android.tv.setting.Setting
import com.onefilm.android.tv.setting.SpeedSetting
import com.onefilm.android.tv.setting.SubtitleSetting
import com.onefilm.android.tv.utils.FileUtil
import com.github.catvod.utils.Path
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val EPG_KEY = "live_epg_url"
private const val EPG_NAME_KEY = "live_epg_name"
private const val EPG_SAVED_KEY = "live_epg_saved"

class AppSettingsDataSource(private val context: Context) : SettingsDataSource {

    @Volatile
    private var cachedCacheSizeLabel: String = context.getString(R.string.settings_calculating)

    @Volatile
    private var cachedLatestVersion: String? = null

    @Volatile
    private var cachedLatestNotes: String? = null

    override suspend fun latestVersion(): String {
        cachedLatestVersion?.let { return it }
        val info = withContext(Dispatchers.IO) {
            runCatching { com.onefilm.android.tv.utils.UpdateManifest.fetch() }.getOrNull()
        }
        val version = info?.version.orEmpty()
        if (version.isNotBlank()) {
            cachedLatestVersion = version
            cachedLatestNotes = info?.notes.orEmpty()
        }
        return version
    }

    override suspend fun latestVersionNotes(): String {
        cachedLatestNotes?.let { return it }
        if (cachedLatestVersion.isNullOrBlank()) latestVersion()
        return cachedLatestNotes.orEmpty()
    }

    override fun epgUrlNow(): String = com.github.catvod.utils.Prefers.getString(EPG_KEY, "")

    override fun setEpgUrl(url: String) {
        com.github.catvod.utils.Prefers.put(EPG_KEY, url.trim())
    }

    override fun setStartupTarget(target: Int) {
        com.github.catvod.utils.Prefers.put(StartupTarget.KEY, target.coerceIn(StartupTarget.VOD, StartupTarget.LIVE))
    }

    override fun setEpgName(name: String) {
        com.github.catvod.utils.Prefers.put(EPG_NAME_KEY, name.trim())
    }

    /** 已保存的 EPG 列表（name to url），存成 JSON 数组。 */
    private fun epgEntries(): MutableList<Pair<String, String>> {
        val raw = com.github.catvod.utils.Prefers.getString(EPG_SAVED_KEY, "")
        val list = mutableListOf<Pair<String, String>>()
        if (raw.isBlank()) return list
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isEmpty()) continue
                list.add(obj.optString("name").trim() to url)
            }
        }
        return list
    }

    private fun saveEpgEntries(list: List<Pair<String, String>>) {
        val arr = org.json.JSONArray()
        list.forEach { (name, url) ->
            arr.put(org.json.JSONObject().put("name", name).put("url", url))
        }
        com.github.catvod.utils.Prefers.put(EPG_SAVED_KEY, arr.toString())
    }

    override fun saveEpg(name: String, url: String) {
        val target = url.trim()
        if (target.isEmpty()) {
            // 空串明确清空当前 EPG（回到跟随直播接口），不再静默 return 后由 UI 谎报「已保存」
            setEpgName("")
            setEpgUrl("")
            return
        }
        val n = name.trim()
        val list = epgEntries()
        // 首次升级或旧版只存了当前地址：先把旧接口补进列表，保存新接口后它会显示「删除」
        val prevUrl = com.github.catvod.utils.Prefers.getString(EPG_KEY, "").trim()
        val prevName = com.github.catvod.utils.Prefers.getString(EPG_NAME_KEY, "").trim()
        if (prevUrl.isNotEmpty() && prevUrl != target && list.none { it.second == prevUrl }) {
            list.add(0, prevName to prevUrl)
        }
        val index = list.indexOfFirst { it.second == target }
        if (index >= 0) list[index] = n to target else list.add(n to target)
        saveEpgEntries(list)
        setEpgName(n)
        setEpgUrl(target)
    }

    override fun selectEpg(url: String) {
        val target = url.trim()
        if (target.isEmpty()) return
        val entry = epgEntries().firstOrNull { it.second == target } ?: return
        setEpgName(entry.first)
        setEpgUrl(entry.second)
    }

    override fun deleteEpg(url: String) {
        val target = url.trim()
        if (target.isEmpty()) return
        val list = epgEntries()
        val removed = list.removeAll { it.second == target }
        if (removed) saveEpgEntries(list)
        // 删的是当前项：有其它已保存接口就自动切过去，否则回到「跟随直播接口」
        if (target == com.github.catvod.utils.Prefers.getString(EPG_KEY, "")) {
            val next = list.firstOrNull()
            if (next != null) {
                setEpgName(next.first)
                setEpgUrl(next.second)
            } else {
                setEpgName("")
                setEpgUrl("")
            }
        }
    }

    override suspend fun probeEpg(url: String): DanmakuProbeResult = withContext(Dispatchers.IO) {
        val target = url.trim()
        if (target.isEmpty()) return@withContext DanmakuProbeResult(false, "")
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            return@withContext DanmakuProbeResult(false, "http(s):// required")
        }
        runCatching {
            OkHttp.newCall(OkHttp.client(8_000L), target).execute().use { response ->
                if (!response.isSuccessful) return@runCatching DanmakuProbeResult(false, "HTTP ${response.code}")
                val body = response.body?.bytes() ?: ByteArray(0)
                if (body.isEmpty()) return@runCatching DanmakuProbeResult(false, "empty body")
                val gzip = body.size >= 2 && body[0] == 0x1f.toByte() && body[1] == 0x8b.toByte()
                val head = String(body, 0, minOf(body.size, 512), Charsets.UTF_8)
                val xml = gzip || head.contains("<tv") || head.contains("<?xml")
                DanmakuProbeResult(xml, if (gzip) "XML.GZ" else "HTTP ${response.code}")
            }
        }.getOrElse { DanmakuProbeResult(false, it.message.orEmpty()) }
    }

    init {
        EventBus.getDefault().register(this)
        Thread {
            cachedCacheSizeLabel = runCatching {
                FileUtil.byteCountToDisplaySize(Path.size(Path.cache()))
            }.getOrDefault("—")
        }.start()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onServerEvent(event: ServerEvent) {
        when (event.type()) {
            ServerEvent.Type.SETTING -> com.onefilm.android.tv.compose.bridge.ServerEventBridge.pushSetting(event.text(), event.name())
            ServerEvent.Type.SEARCH -> com.onefilm.android.tv.compose.bridge.ServerEventBridge.pushSearch(event.text())
            ServerEvent.Type.PUSH -> {
                // 网页推送播放：复用主壳已常驻订阅的 ExternalPlaybackRequest 播放桥（本地文件直链，网络地址走解析）
                val url = event.text()?.trim().orEmpty()
                if (url.isNotEmpty()) {
                    val direct = url.startsWith("file:") || url.startsWith("content:")
                    com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest.pending =
                        com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest.Request(url, direct)
                }
            }
            else -> Unit
        }
    }

    private var wallLoading = false

    private val subtitleColors = listOf(
        context.getString(R.string.player_color_white) to SubtitleSetting.SUBTITLE_COLOR_WHITE,
        context.getString(R.string.player_color_yellow) to SubtitleSetting.SUBTITLE_COLOR_YELLOW,
        context.getString(R.string.player_color_cyan) to SubtitleSetting.SUBTITLE_COLOR_CYAN,
        context.getString(R.string.player_color_green) to SubtitleSetting.SUBTITLE_COLOR_GREEN,
        context.getString(R.string.player_color_orange) to SubtitleSetting.SUBTITLE_COLOR_ORANGE,
    )

    /** 当前安装包选中的 ABI：优先按 nativeLibraryDir 目录名映射（拆分 APK 才能看出实际安装架构）。 */
    private fun installedAbi(): String {
        val dir = context.applicationInfo.nativeLibraryDir.orEmpty().trimEnd('/').substringAfterLast('/')
        return when (dir) {
            "arm64" -> "arm64-v8a"
            "arm" -> "armeabi-v7a"
            "x86_64" -> "x86_64"
            "x86" -> "x86"
            else -> android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "—"
        }
    }

    override fun load(): SettingsSnapshot {        ensureWallpaperLoadedIfNeeded()
        return SettingsSnapshot(
        engineMpv = PlayerSetting.isMpv() && isMpvAvailable(),
        background = PlayerSetting.getBackground(),
        bufferSeconds = PlayerSetting.getBuffer(),
        playTimeoutSeconds = PlayerSetting.getPlayTimeout(),
        renderTexture = PlayerSetting.getRender() == PlayerSetting.RENDER_TEXTURE,
        tunnel = DecodeSetting.isTunnel(),
        audioPassThrough = DecodeSetting.isAudioPassThrough(),
        audioPrefer = DecodeSetting.isAudioPrefer(),
        videoPrefer = DecodeSetting.isVideoPrefer(),
        dvPolicyLabel = dolbyLabel(DecodeSetting.getDolbyVisionOutputPolicy()),
        subtitleStyle = SubtitleSetting.getStyleMode(),
        subtitleScale = SubtitleSetting.getScale(),
        subtitlePosition = SubtitleSetting.getPosition(),
        subtitleColorLabel = subtitleColors.firstOrNull {
            it.second == SubtitleSetting.getTextBaseColor()
        }?.first ?: context.getString(R.string.settings_custom),
        subtitleEdgeWidth = SubtitleSetting.getEdgeWidth(),
        danmakuBlockWords = com.github.catvod.utils.Prefers.getString("compose_danmaku_block_words"),
        danmakuShow = com.onefilm.android.tv.compose.feature.player.DanmakuController.enabled,
        danmakuLoad = DanmakuSetting.isLoad(),
        danmakuAuto = DanmakuSetting.isAuto(),
        danmakuApi = DanmakuSetting.getEffectiveApiUrl().orEmpty(),
        danmakuScale = DanmakuSetting.getTextScale(),
        danmakuTransparency = DanmakuSetting.getTransparency(),
        danmakuDurationMs = DanmakuSetting.getDurationMs(),
        danmakuLines = DanmakuSetting.getMaxScrollLines(),
        danmakuStyle = DanmakuSetting.getStyleMode(),
        danmakuColorMode = DanmakuSetting.getColorMode(),
        danmakuBold = DanmakuSetting.isTextBold(),
        danmakuTopLines = DanmakuSetting.getMaxTopLines(),
        danmakuBottomLines = DanmakuSetting.getMaxBottomLines(),
        danmakuTimeOffsetMs = DanmakuSetting.getTimeOffsetMs(),
        danmakuMaxOnScreen = DanmakuSetting.getMaxOnScreen(),
        preloadEnabled = PreloadSetting.isEnabled(),
        preloadNext = PreloadSetting.isNextEpisodeEnabled(),
        preloadThreads = PreloadSetting.getThreads(),
        preloadSizeMb = PreloadSetting.getSizeMb(),
        ua = Setting.getUa(),
        version = BuildConfig.VERSION_NAME,
        channel = AppChannel.label(
            context.packageName,
            installedAbi(),
            android.os.Build.SUPPORTED_ABIS.toList(),
        ),
        configUrl = VodConfig.getUrl().orEmpty(),
        liveConfigUrl = LiveConfig.getUrl().orEmpty(),
        wallConfigUrl = WallConfig.getUrl().orEmpty(),
        startupTarget = com.github.catvod.utils.Prefers.getInt(StartupTarget.KEY, StartupTarget.VOD),
        epgUrl = com.github.catvod.utils.Prefers.getString(EPG_KEY, ""),
        epgName = com.github.catvod.utils.Prefers.getString(EPG_NAME_KEY, ""),
        epgSaved = run {
            val current = com.github.catvod.utils.Prefers.getString(EPG_KEY, "").trim()
            val saved = epgEntries().map { EpgEntry(it.first, it.second, it.second == current) }
            if (current.isNotEmpty() && saved.none { it.current }) {
                listOf(EpgEntry(com.github.catvod.utils.Prefers.getString(EPG_NAME_KEY, ""), current, true)) + saved
            } else {
                saved
            }
        },
        incognito = Setting.isIncognito(),
        aiSubtitleEnabled = com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle?.enabledState?.value ?: false,
        dohLabel = runCatching { Doh.objectFrom(Setting.getDoh()).getName() }.getOrNull().orEmpty(),
        themeMode = com.github.catvod.utils.Prefers.getInt("compose_theme_mode", 0),
        posterStyle = com.github.catvod.utils.Prefers.getInt("compose_poster_style", 0),
        cacheDays = Setting.getHistoryDays(),
        cacheSizeLabel = cachedCacheSizeLabel,
        wallpaperLabel = when (Setting.getWall()) {
            0 -> context.getString(R.string.settings_wall_none)
            5 -> context.getString(R.string.settings_wall_network)
            6 -> context.getString(R.string.settings_wall_custom)
            else -> context.getString(R.string.settings_wall_solid, Setting.getWall())
        },
        forceUpdate = Setting.getForceUpdate(),
        updateCheck = Setting.getUpdate(),
        searchThreads = SearchSettings.threads(),
        adblock = Setting.isAdblock(),
        liveFavoriteEnabled = Setting.isLiveFavorite(),
        )
    }

    override suspend fun refreshCacheSize(): String {
        val label = runCatching {
            withContext(Dispatchers.IO) {
                FileUtil.byteCountToDisplaySize(Path.size(Path.cache()))
            }
        }.getOrDefault("—")
        cachedCacheSizeLabel = label
        return label
    }

    override fun setAdblock(enabled: Boolean) {
        Setting.putAdblock(enabled)
    }

    override fun liveFavoriteEnabled(): Boolean = Setting.isLiveFavorite()

    override fun setLiveFavorite(enabled: Boolean) {
        Setting.putLiveFavorite(enabled)
    }

    override fun isMpvAvailable(): Boolean =
        runCatching { com.onefilm.android.tv.player.mpv.MpvUtil.isAvailable() }.getOrDefault(false)

    override fun isSoftDecodeAvailable(): Boolean =
        runCatching { com.onefilm.android.tv.player.SoftDecodeSupport.isSoftDecodeMenuAvailable() }.getOrDefault(false)

    override fun isPreloadNextEnabled(): Boolean =
        runCatching { com.onefilm.android.tv.setting.PreloadSetting.isNextEpisodeEnabled() }.getOrDefault(true)

    override fun getSubtitleSearchToken(): String =
        // runCatching.getOrDefault 只在抛异常时替换；getEffectiveToken() 正常返回 Java null 时也必须经 orEmpty 兜底
        runCatching { com.onefilm.android.tv.setting.SubtitleSetting.getEffectiveToken() }.getOrNull().orEmpty()

    override fun setSubtitleSearchToken(token: String) {
        com.onefilm.android.tv.setting.SubtitleSetting.putSearchToken(token.trim())
    }

    override fun setEngine(mpv: Boolean) {
        val target = mpv && isMpvAvailable()
        PlayerSetting.putEngine(if (target) PlayerSetting.ENGINE_MPV else PlayerSetting.ENGINE_EXO)
    }

    override fun setBackground(mode: Int) {
        PlayerSetting.putBackground(mode)
    }

    override fun setBufferSeconds(seconds: Int) {
        PlayerSetting.putBuffer(seconds)
    }

    override fun setRenderTexture(texture: Boolean) {
        PlayerSetting.putRender(if (texture) PlayerSetting.RENDER_TEXTURE else PlayerSetting.RENDER_SURFACE)
    }

    override fun setTunnel(enabled: Boolean) {
        DecodeSetting.putTunnel(enabled)
    }

    override fun setAudioPassThrough(enabled: Boolean) {
        DecodeSetting.putAudioPassThrough(enabled)
    }

    override fun setAudioPrefer(enabled: Boolean) {
        DecodeSetting.putAudioPrefer(enabled)
    }

    override fun setVideoPrefer(enabled: Boolean) {
        DecodeSetting.putVideoPrefer(enabled)
    }

    override fun cycleDolbyVisionPolicy() {
        val next = when (DecodeSetting.getDolbyVisionOutputPolicy()) {
            DolbyVisionOutputPolicy.AUTO -> DolbyVisionOutputPolicy.ASSUME_SUPPORTED
            DolbyVisionOutputPolicy.ASSUME_SUPPORTED -> DolbyVisionOutputPolicy.ASSUME_UNSUPPORTED
            else -> DolbyVisionOutputPolicy.AUTO
        }
        DecodeSetting.putDolbyVisionOutputPolicy(next)
    }

    override fun setDolbyVisionPolicy(index: Int) {
        val next = when (index.coerceIn(0, 2)) {
            1 -> DolbyVisionOutputPolicy.ASSUME_SUPPORTED
            2 -> DolbyVisionOutputPolicy.ASSUME_UNSUPPORTED
            else -> DolbyVisionOutputPolicy.AUTO
        }
        DecodeSetting.putDolbyVisionOutputPolicy(next)
    }

    override fun setPlayTimeout(seconds: Int) {
        PlayerSetting.putPlayTimeout(seconds)
    }

    override fun setSubtitleStyle(style: Int) {
        SubtitleSetting.putStyleMode(style)
        SubtitleSetting.notifyStyleChanged()
    }

    override fun setSubtitleScale(scale: Float) {
        SubtitleSetting.putScale(scale)
    }

    override fun setSubtitlePosition(position: Float) {
        SubtitleSetting.putPosition(position)
    }

    override fun setSubtitleEdgeWidth(width: Float) {
        SubtitleSetting.putEdgeWidth(width)
    }

    override fun setDanmakuBlockWords(words: String) {
        com.github.catvod.utils.Prefers.put("compose_danmaku_block_words", words)
        // 立即重过滤当前集已加载内存弹幕并刷新屏幕（无需重新下载/换集）
        runCatching { com.onefilm.android.tv.compose.feature.player.DanmakuController.applyBlockWordsNow() }
    }

    override fun cycleSubtitleColor() {
        val current = SubtitleSetting.getTextBaseColor()
        val index = subtitleColors.indexOfFirst { it.second == current }
        val next = subtitleColors[(index + 1).takeIf { it >= 0 }?.mod(subtitleColors.size) ?: 0]
        SubtitleSetting.putTextColor(next.second)
        // 颜色仅在自定义样式下覆盖片源：选颜色自动切到自定义样式（2）
        if (SubtitleSetting.getStyleMode() != com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.subtitleStyleAfterColorPick(SubtitleSetting.getStyleMode())) {
            SubtitleSetting.putStyleMode(2)
        }
        SubtitleSetting.notifyStyleChanged()
    }

    override fun setSubtitleColor(index: Int) {
        val color = subtitleColors[index.coerceIn(0, subtitleColors.lastIndex)].second
        SubtitleSetting.putTextColor(color)
        if (SubtitleSetting.getStyleMode() != com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.subtitleStyleAfterColorPick(SubtitleSetting.getStyleMode())) {
            SubtitleSetting.putStyleMode(2)
        }
        SubtitleSetting.notifyStyleChanged()
    }


    override fun setDanmakuShow(show: Boolean) {
        // 主开关「显示弹幕」联动：开主→显示/加载/自动搜索三开；关主→三关（冷启动由 App 清零，运行期不写持久开启态）
        val (s, l, a) = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.danmakuMasterTransition(show)
        DanmakuSetting.putShow(s)
        DanmakuSetting.putLoad(l)
        DanmakuSetting.putAuto(a)
        com.onefilm.android.tv.compose.feature.player.DanmakuController.applySwitchChange(s)
    }

    override fun setDanmakuLoad(enabled: Boolean) {
        // 子开关独立切换：保持主开关状态不变（主开关状态以会话真源读取）
        val curShow = com.onefilm.android.tv.compose.feature.player.DanmakuController.enabled
        val (s, l, a) = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.danmakuSubTransition(
            curShow, DanmakuSetting.isLoad(), DanmakuSetting.isAuto(), isLoad = true, next = enabled,
        )
        DanmakuSetting.putShow(s)
        DanmakuSetting.putLoad(l)
        DanmakuSetting.putAuto(a)
        com.onefilm.android.tv.compose.feature.player.DanmakuController.applySwitchChange(s)
    }

    override fun setDanmakuAuto(enabled: Boolean) {
        val curShow = com.onefilm.android.tv.compose.feature.player.DanmakuController.enabled
        val (s, l, a) = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.danmakuSubTransition(
            curShow, DanmakuSetting.isLoad(), DanmakuSetting.isAuto(), isLoad = false, next = enabled,
        )
        DanmakuSetting.putShow(s)
        DanmakuSetting.putLoad(l)
        DanmakuSetting.putAuto(a)
        com.onefilm.android.tv.compose.feature.player.DanmakuController.applySwitchChange(s)
    }

    override fun setDanmakuApi(url: String) {
        DanmakuSetting.putApiUrl(url.trim())
    }

    override fun speedPresets(): FloatArray = SpeedSetting.getPresets()

    override suspend fun probeDanmakuApi(url: String): DanmakuProbeResult = withContext(Dispatchers.IO) {
        val target = url.trim()
        if (target.isEmpty()) return@withContext DanmakuProbeResult(false, "")
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            return@withContext DanmakuProbeResult(false, "http(s):// required")
        }
        // 1) danmu_api 风格：/api/config 返回 JSON（含 version），最快也最能说明服务端活着
        probeConfig(target)?.let { return@withContext DanmakuProbeResult(true, it) }
        // 2) 其它服务端：按真实请求方式发一次不可能命中的搜索，只看 HTTP 是否可达
        probeSearch(target)
    }

    /** GET {origin}/api/config，成功时返回版本号。 */
    private fun probeConfig(target: String): String? = runCatching {
        val uri = Uri.parse(target)
        val host = uri.host ?: return@runCatching null
        val port = if (uri.port > 0) ":${uri.port}" else ""
        val configUrl = "${uri.scheme}://$host$port/api/config"
        OkHttp.newCall(OkHttp.client(8_000L), configUrl).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            val body = response.body?.string().orEmpty()
            val version = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
            if (version.isNullOrBlank()) "HTTP ${response.code}" else "v$version"
        }
    }.getOrNull()

    /** 按真实请求方式探活：模板地址走 GET，否则 POST 一次轻量搜索。 */
    private fun probeSearch(target: String): DanmakuProbeResult = runCatching {
        val client = OkHttp.client(12_000L)
        val call = if (target.contains("{name}") || target.contains("{episode}")) {
            OkHttp.newCall(
                client,
                target.replace("{name}", "OneFilmProbe").replace("{episode}", "1"),
            )
        } else {
            val body = FormBody.Builder().add("name", "OneFilmProbe").add("episode", "1").build()
            client.newCall(Request.Builder().url(target).post(body).build())
        }
        call.execute().use { response ->
            DanmakuProbeResult(response.isSuccessful, "HTTP ${response.code}")
        }
    }.getOrElse { error ->
        DanmakuProbeResult(false, (error.message ?: error.javaClass.simpleName).take(120))
    }

    override fun setDanmakuScale(scale: Float) {
        DanmakuSetting.putTextScale(scale)
    }

    override fun setDanmakuTransparency(value: Float) {
        DanmakuSetting.putTransparency(value)
    }

    override fun setDanmakuDuration(ms: Long) {
        DanmakuSetting.putDurationMs(ms)
    }

    override fun setDanmakuLines(lines: Int) {
        DanmakuSetting.putMaxScrollLines(lines)
    }

    override fun setDanmakuStyle(mode: Int) {
        DanmakuSetting.putStyleMode(mode)
    }

    override fun setDanmakuColorMode(mode: Int) {
        DanmakuSetting.putColorMode(mode)
    }

    override fun setDanmakuBold(bold: Boolean) {
        DanmakuSetting.putTextBold(bold)
    }

    override fun setDanmakuTopLines(lines: Int) {
        DanmakuSetting.putMaxTopLines(lines)
    }

    override fun setDanmakuBottomLines(lines: Int) {
        DanmakuSetting.putMaxBottomLines(lines)
    }

    override fun setDanmakuTimeOffsetMs(offset: Long) {
        DanmakuSetting.putTimeOffsetMs(offset)
    }

    override fun setDanmakuMaxOnScreen(value: Int) {
        DanmakuSetting.putMaxOnScreen(value)
    }

    override fun setPreloadEnabled(enabled: Boolean) {
        PreloadSetting.putEnabled(enabled)
    }

    override fun setPreloadNext(enabled: Boolean) {
        PreloadSetting.putNextEpisodeEnabled(enabled)
    }

    override fun setPreloadThreads(threads: Int) {
        PreloadSetting.putThreads(threads)
    }

    override fun setPreloadSizeMb(sizeMb: Int) {
        PreloadSetting.putSizeMb(sizeMb)
        // 容量上限支持运行时动态调整：立即按新配额清理超额预加载缓存，无需重启 App
        runCatching { com.onefilm.android.tv.player.exo.ExoMediaSourceFactory.trimCacheToLimitNow() }
    }

    override fun resetUa() {
        Setting.putUa("")
    }

    override fun setUa(ua: String) {
        Setting.putUa(ua.trim())
    }

    override fun backgroundMode(): Int = PlayerSetting.getBackground()

    override fun loadConfig(
        type: Int,
        url: String,
        name: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        val isDepotLine = type == 0 && DepotStore.isLine(url)
        val existing = runCatching { Config.findExisting(url, type) }.getOrNull()
        val config = existing?.type(type) ?: Config.transientConfig(type, url, name)
        if (name.isNotBlank()) config.setName(name)
        val callback = object : Callback() {
            override fun success() {
                // 用户重新保存点播/直播接口：恢复「自动补齐直播线路」
                if (type == 0 || type == 1) Config.setLiveImportDisabled(false)
                if (!isDepotLine) config.update()
                if (type == 0 && isDepotLine) DepotStore.selectLine(url)
                if (type == 0) {
                    // 换接口后必须丢掉首页、分类与详情缓存（含旧配置缓存，不能用新 URL hash 去删）：
                    HomeFeedCache.feed = null
                    com.onefilm.android.tv.compose.bridge.DetailCache.clear()
                    com.onefilm.android.tv.compose.feature.category.CategoryCache.clear()
                    DiskCache.deletePrefix("home_")
                    DiskCache.deletePrefix("detail_")
                    DiskCache.deletePrefix("category_")
                }
                if (type == 1) {
                    com.github.catvod.utils.Prefers.put("compose_live_url", url)
                }
                if (type == 2) {
                    Setting.putWall(5)
                    Setting.putWallType(Setting.getExternalWallType())
                }
                App.post { onResult(true, "") }
            }

            override fun error(msg: String) {
                App.post { onResult(false, msg) }
            }
        }
        when (type) {
            0 -> VodConfig.load(config, callback)
            1 -> LiveConfig.load(config, callback)
            else -> WallConfig.load(config, callback)
        }
    }

    override fun cancelConfigLoad(type: Int) {
        when (type) {
            0 -> VodConfig.cancelLoad()
            1 -> LiveConfig.cancelLoad()
            2 -> WallConfig.cancelLoad()
            -1 -> {
                VodConfig.cancelLoad()
                LiveConfig.cancelLoad()
                WallConfig.cancelLoad()
            }
        }
    }

    override fun configLines(type: Int): List<ConfigLine> {
        val currentUrl = when (type) {
            0 -> VodConfig.getUrl()
            1 -> LiveConfig.getUrl()
            2 -> WallConfig.getUrl()
            else -> extraCurrentUrl(type)
        }.orEmpty()
        if (type in 3..5) ensureExtraLineMigrated(type, currentUrl)
        return Config.getAll(type).map { config ->
            ConfigLine(
                name = config.desc.orEmpty().ifBlank { config.url.orEmpty() },
                url = config.url.orEmpty(),
                current = config.url.orEmpty() == currentUrl,
                type = type,
                kind = if (type == 0) DepotStore.kind(config.url.orEmpty()) else 0,
                model = if (type == 5) config.home.orEmpty() else "",
                hasKey = if (type in 4..5) {
                    runCatching {
                        AiSecretStore.getScoped(AppAiTranslator.secretScope(config.url.orEmpty())).isNotEmpty()
                    }.getOrDefault(false)
                } else {
                    false
                },
            )
        }
    }

    /** 弹幕 / MTran / 大模型的当前地址（AI 只认用户显式保存过的值，不把默认地址当成当前线路）。 */
    private fun extraCurrentUrl(type: Int): String = when (type) {
        3 -> com.onefilm.android.tv.setting.DanmakuSetting.getApiUrl()
        4 -> com.github.catvod.utils.Prefers.getString(AppAiTranslator.KEY_MTRAN_URL, "")
        5 -> com.github.catvod.utils.Prefers.getString(AppAiTranslator.KEY_BASE_URL, "")
        else -> ""
    }.orEmpty()

    /**
     * 旧版本只存了「当前一条」，第一次打开列表时把它补成一条已保存线路，
     * 密钥也迁移到按地址区分的加密槽，避免升级后看起来「没有已保存线路」。
     */
    private fun ensureExtraLineMigrated(type: Int, currentUrl: String) {
        if (currentUrl.isBlank()) return
        val all = Config.getAll(type)
        // 当前地址（含网页推送/旧版本单条配置）不在列表里时补一条
        if (all.any { it.url == currentUrl }) return
        val name = when (type) {
            3 -> "弹幕接口"
            4 -> AppAiTranslator.mtranName()
            5 -> AppAiTranslator.llmName()
            else -> ""
        }
        val config = Config.find(currentUrl, type)
        if (name.isNotBlank()) config.setName(name)
        config.update()
        if (type == 4 || type == 5) {
            val currentKey = if (type == 4) AppAiTranslator.mtranToken() else AppAiTranslator.apiKey()
            if (currentKey.isNotBlank()) {
                AiSecretStore.putScoped(AppAiTranslator.secretScope(currentUrl), currentKey)
            }
        }
    }

    override suspend fun detectConfigKinds() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val pending = runCatching { configLines(0) }
            .getOrDefault(emptyList())
            .filter { it.kind == DepotStore.KIND_UNKNOWN }
            .take(12)
        for (line in pending) {
            runCatching {
                val text = com.github.catvod.net.OkHttp.string(line.url)
                when {
                    text.contains("\"urls\"") -> DepotStore.markDepot(line.url)
                    text.contains("\"sites\"") -> DepotStore.markSingle(line.url)
                }
            }
        }
    }

    override fun allConfigLines(): List<ConfigLine> {
        // 多仓里的线路只在线路弹窗展示，不混进「配置」列表（兼容旧版本残留的数据）
        val depotLines = runCatching { DepotStore.lines().map { it.url }.toSet() }.getOrDefault(emptySet())
        return listOf(0, 1).flatMap { configLines(it) }
            .filter { it.url !in depotLines }
    }

    override fun depotName(): String = runCatching {
        // 只有当前加载的接口属于这个仓库时，才显示仓库名
        if (DepotStore.isActive(VodConfig.getUrl().orEmpty())) DepotStore.currentName() else ""
    }.getOrDefault("")

    override fun depotLines(): List<ConfigLine> = runCatching {
        if (!DepotStore.isActive(VodConfig.getUrl().orEmpty())) return emptyList()
        val current = DepotStore.selectedLine()
        DepotStore.lines().map { entry ->
            ConfigLine(
                name = entry.name.ifBlank { entry.url },
                url = entry.url,
                current = entry.url == current,
                type = 0,
            )
        }
    }.getOrDefault(emptyList())

    override fun selectDepotLine(url: String, name: String, onResult: (Boolean, String) -> Unit) {
        // 选中状态在加载成功后由 loadConfig 写入，失败时保留原线路。
        loadConfig(0, url, name, onResult)
    }

    override fun deleteConfigLine(type: Int, url: String) {
        val activeUrl = when (type) {
            0 -> VodConfig.getUrl()
            1 -> LiveConfig.getUrl()
            2 -> WallConfig.getUrl()
            else -> extraCurrentUrl(type)
        }.orEmpty()
        Config.delete(url, type)
        if (type == 1) {
            // 直播入口优先读这个 Prefers，删线路后必须同步清掉，否则残留 URL 会被 Config.find 临时重建
            val saved = com.github.catvod.utils.Prefers.getString("compose_live_url")
            if (Config.getAll(1).isEmpty()) {
                Config.setLiveImportDisabled(true)
                com.github.catvod.utils.Prefers.put("compose_live_url", "")
            } else if (url == saved) {
                com.github.catvod.utils.Prefers.put("compose_live_url", "")
            }
        }
        if (type in 3..5) {
            if (type == 4 || type == 5) {
                AiSecretStore.removeScoped(AppAiTranslator.secretScope(url))
            }
            if (activeUrl == url) {
                val next = Config.getAll(type).firstOrNull()
                if (next != null && !next.url.isNullOrBlank()) applyEndpointLine(type, next.url) else clearActiveConfig(type)
            }
            return
        }
        if (activeUrl == url || Config.getAll(type).isEmpty()) clearActiveConfig(type)
    }

    override fun saveEndpointLine(type: Int, name: String, url: String, key: String, model: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val cleanName = name.trim()
        val config = Config.find(cleanUrl, type)
        if (cleanName.isNotEmpty()) config.setName(cleanName)
        if (type == 5) config.setHome(model.trim())
        config.update()
        when (type) {
            3 -> com.onefilm.android.tv.setting.DanmakuSetting.putApiUrl(cleanUrl)
            4 -> {
                AppAiTranslator.setMTranUrl(cleanUrl)
                AppAiTranslator.setMTranName(cleanName)
                persistAiKey(4, cleanUrl, key)
            }
            5 -> {
                AppAiTranslator.setBaseUrl(cleanUrl)
                AppAiTranslator.setLLMName(cleanName)
                AppAiTranslator.setTranslationModel(model.trim())
                persistAiKey(5, cleanUrl, key)
            }
        }
    }

    /** 输入框留空表示「不修改」：优先沿用该线路已保存的密钥，其次沿用当前线路的密钥。 */
    private fun persistAiKey(type: Int, url: String, key: String) {
        val scope = AppAiTranslator.secretScope(url)
        val given = key.trim()
        val existing = AiSecretStore.getScoped(scope)
        val effective = if (given.isNotEmpty()) given else existing
        if (effective.isNotEmpty()) AiSecretStore.putScoped(scope, effective)
        if (type == 4) AppAiTranslator.setMTranToken(effective) else AppAiTranslator.setApiKey(effective)
    }

    override fun applyEndpointLine(type: Int, url: String) {
        val config = Config.getAll(type).firstOrNull { it.url == url } ?: return
        when (type) {
            3 -> com.onefilm.android.tv.setting.DanmakuSetting.putApiUrl(url)
            4 -> {
                AppAiTranslator.setMTranUrl(url)
                AppAiTranslator.setMTranName(config.name.orEmpty())
                AppAiTranslator.setMTranToken(AiSecretStore.getScoped(AppAiTranslator.secretScope(url)))
            }
            5 -> {
                AppAiTranslator.setBaseUrl(url)
                AppAiTranslator.setLLMName(config.name.orEmpty())
                AppAiTranslator.setTranslationModel(config.home.orEmpty())
                AppAiTranslator.setApiKey(AiSecretStore.getScoped(AppAiTranslator.secretScope(url)))
            }
        }
    }

    override fun clearEndpointKey(type: Int, url: String) {
        if (type != 4 && type != 5) return
        AiSecretStore.removeScoped(AppAiTranslator.secretScope(url))
        if (type == 4 && AppAiTranslator.mtranUrl() == url) AppAiTranslator.setMTranToken("")
        if (type == 5 && AppAiTranslator.baseUrl() == url) AppAiTranslator.setApiKey("")
    }

    private fun clearActiveConfig(type: Int) {
        when (type) {
            0 -> {
                VodConfig.get().clear().config(Config.create(0))
                com.github.catvod.utils.Prefers.put("config_0", "")
            }
            1 -> {
                LiveConfig.get().clear().config(Config.create(1))
                com.github.catvod.utils.Prefers.put("config_1", "")
                com.github.catvod.utils.Prefers.put("compose_live_url", "")
            }
            3 -> com.onefilm.android.tv.setting.DanmakuSetting.putApiUrl("")
            4 -> {
                AppAiTranslator.setMTranUrl("")
                AppAiTranslator.setMTranName("")
                AppAiTranslator.setMTranToken("")
            }
            5 -> {
                AppAiTranslator.setBaseUrl("")
                AppAiTranslator.setLLMName("")
                AppAiTranslator.setApiKey("")
                AppAiTranslator.setTranslationModel("")
            }
            else -> {
                WallConfig.get().config(Config.create(2))
                com.github.catvod.utils.Prefers.put("config_2", "")
            }
        }
    }

    override fun setDoh(value: String) {
        Setting.putDoh(value)
        runCatching { OkHttp.dns().setDoh { Doh.objectFrom(Setting.getDoh()) } }
    }

    override fun dohOptions(): List<Pair<String, String>> = runCatching {
        VodConfig.get().doh.map { it.getName() to it.toString() }
    }.getOrDefault(emptyList())

    override fun cycleDoh() {
        val items = VodConfig.get().doh
        val current = Setting.getDoh()
        // 第一档固定是「跟随配置」（空值）：之前只在预设之间循环，一旦设成预设就回不到默认，
        // 网络连不上该 DNS 时会导致所有域名解析失败（播放 0 KB/s）。
        val currentIndex = if (current.isBlank()) {
            0
        } else {
            (items.indexOf(Doh.objectFrom(current)) + 1).takeIf { it > 0 } ?: 0
        }
        val nextIndex = (currentIndex + 1) % (items.size + 1)
        val next = if (nextIndex == 0) "" else items[nextIndex - 1].toString()
        Setting.putDoh(next)
        // 立即重新初始化 OkHttp 的 DNS，无需重启 App。
        runCatching { OkHttp.dns().setDoh { Doh.objectFrom(Setting.getDoh()) } }
    }

    override fun cyclePlayTimeout() {
        val values = listOf(5, 10, 15, 20, 30, 45, 60)
        val current = PlayerSetting.getPlayTimeout()
        PlayerSetting.putPlayTimeout(values[(values.indexOf(current).takeIf { it >= 0 } ?: 2).let { (it + 1) % values.size }])
    }

    override fun setIncognito(enabled: Boolean) {
        Setting.putIncognito(enabled)
    }

    // ---- AI 字幕 ----

    override fun aiSubtitleEnabled(): Boolean =
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle?.isEnabled() ?: false

    override fun setAiSubtitleEnabled(enabled: Boolean) {
        // 同步驱动 Bridge 内存 enabledState，使设置开关与播放器 AI 字幕 UI 状态一致，不再分裂空转
        val bridge = com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle
        if (bridge != null) {
            bridge.setEnabled(enabled)
        } else if (!enabled) {
            runCatching { com.onefilm.android.tv.aisubtitle.AiSubtitleEngine.get().shutdown() }
        }
    }

    override fun aiSubtitleAvailable(): Boolean =
        runCatching { com.onefilm.android.tv.aisubtitle.AiSubtitleEngine.modelReady(context) }.getOrDefault(false)

    override fun aiSubtitleModelLabel(): String {
        val dir = com.onefilm.android.tv.aisubtitle.AiSubtitleEngine.modelDir(context)
        val sizeMb = runCatching { dir.listFiles()?.sumOf { it.length() }?.div(1024.0 * 1024.0) ?: 0.0 }.getOrDefault(0.0)
        return if (aiSubtitleAvailable()) "普通话 · 已安装 · %.1f MB".format(sizeMb) else "普通话 · 未安装"
    }

    override fun setForceUpdate(enabled: Boolean) {
        Setting.putForceUpdate(enabled)
    }

    override fun setUpdateCheck(enabled: Boolean) {
        Setting.putUpdate(enabled)
    }

    override fun setThemeMode(mode: Int) {
        com.github.catvod.utils.Prefers.put("compose_theme_mode", mode.coerceIn(0, 2))
    }

    override fun setPosterStyle(style: Int) {
        com.github.catvod.utils.Prefers.put("compose_poster_style", if (style == 1) 1 else 0)
    }

    override fun configPushUrl(): String = runCatching {
        com.onefilm.android.tv.server.Server.get().getAddress(4) + "&target=vod"
    }.getOrDefault("")

    override fun liveConfigPushUrl(): String = runCatching {
        com.onefilm.android.tv.server.Server.get().getAddress(4) + "&target=live"
    }.getOrDefault("")

    override fun searchPushUrl(): String = runCatching {
        com.onefilm.android.tv.server.Server.get().getAddress(1)
    }.getOrDefault("")

    override fun qrBitmap(content: String, size: Int): android.graphics.Bitmap? = runCatching {
        QrCodeRenderer.render(content, size)
    }.getOrNull()

    override fun setCacheDays(days: Int) {
        Setting.putHistoryDays(days)
    }

    override fun searchThreadOptions(): List<Int> =
        if (SearchSettings.isLite()) listOf(4, 8, 12, 16) else com.onefilm.android.tv.compose.bridge.SEARCH_THREAD_OPTIONS

    override fun setSearchThreads(threads: Int) {
        SearchSettings.putThreads(threads)
    }

    override fun searchSites(): List<SearchSiteItem> = runCatching {
        val disabled = SearchSettings.disabledSites(VodConfig.getUrl().orEmpty())
        VodConfig.get().sites
            .filter { it.isSearchable }
            .map { SearchSiteItem(key = it.key, name = it.name, enabled = it.key !in disabled) }
    }.getOrDefault(emptyList())

    override fun setSearchSiteEnabled(key: String, enabled: Boolean) {
        SearchSettings.setSiteEnabled(VodConfig.getUrl().orEmpty(), key, enabled)
    }

    override fun setAllSearchSites(enabled: Boolean) {
        val keys = runCatching {
            VodConfig.get().sites.filter { it.isSearchable }.map { it.key }
        }.getOrDefault(emptyList())
        SearchSettings.setAllEnabled(VodConfig.getUrl().orEmpty(), keys, enabled)
    }

    override fun clearCache() {
        Path.clear(Path.cache())
        HomeFeedCache.feed = null
        DetailCache.clear()
        com.onefilm.android.tv.compose.feature.category.CategoryCache.clear()
        SearchResultCache.items = emptyList()
        runCatching {
            Path.files().listFiles { _, name -> name.startsWith("vod_config_") }
                ?.forEach { it.delete() }
        }
    }

    override fun exportDiagnostics(): String = runCatching {
        com.onefilm.android.tv.utils.CrashLog.export(com.github.catvod.Init.context())
    }.getOrDefault("")

    override fun shouldShowStorageIntro(): Boolean =
        !Setting.getStorageIntroDone() && android.os.Build.VERSION.SDK_INT >= 23

    override fun markStorageIntroDone() {
        Setting.putStorageIntroDone(true)
    }

    private fun ensureWallpaperLoadedIfNeeded() {
        if (Setting.getWall() != 5) return
        ensureWallpaperLoaded()
    }

    private fun ensureWallpaperLoaded() {
        if (wallLoading || Path.wall(0).exists()) return
        wallLoading = true
        WallConfig.load(
            Config.create(2).url(WallConfig.getUrl()),
            object : Callback() {
                override fun success() {
                    wallLoading = false
                    Setting.putWallType(Setting.getExternalWallType())
                    com.onefilm.android.tv.event.ConfigEvent.wall()
                }

                override fun error(msg: String) {
                    wallLoading = false
                }
            },
        )
    }

    override fun hasCustomWallpaper(): Boolean =
        com.onefilm.android.tv.utils.CustomWallpaperStore.hasImage(context)

    override fun saveCustomWallpaperFromUri(uri: android.net.Uri): Pair<Boolean, String?> =
        com.onefilm.android.tv.utils.CustomWallpaperStore.saveFromUri(context, uri)

    override fun loadCustomWallpaperPreview(maxDim: Int): android.graphics.Bitmap? =
        com.onefilm.android.tv.utils.CustomWallpaperStore.loadPreviewBitmap(context, maxDim)

    override fun setWallpaper(value: Int) {
        val next = value.coerceIn(0, 6)
        Setting.putWall(next)
        Setting.putWallType(
            com.onefilm.android.tv.utils.CustomWallpaperStore.wallTypeFor(next, Setting.getExternalWallType())
        )
        if (next == 5) ensureWallpaperLoaded()
        com.onefilm.android.tv.event.ConfigEvent.wall()
    }

    override fun cycleWallpaper() {
        val next = com.onefilm.android.tv.utils.CustomWallpaperStore.nextCycleWallpaper(Setting.getWall())
        Setting.putWall(next)
        Setting.putWallType(
            com.onefilm.android.tv.utils.CustomWallpaperStore.wallTypeFor(next, Setting.getExternalWallType())
        )
        if (next == 5) ensureWallpaperLoaded()
        com.onefilm.android.tv.event.ConfigEvent.wall()
    }

    private fun dolbyLabel(mode: Int): String = when (mode) {
        DolbyVisionOutputPolicy.ASSUME_SUPPORTED -> context.getString(R.string.settings_dv_force_on)
        DolbyVisionOutputPolicy.ASSUME_UNSUPPORTED -> context.getString(R.string.settings_dv_force_off)
        else -> context.getString(R.string.settings_dv_auto)
    }
}
