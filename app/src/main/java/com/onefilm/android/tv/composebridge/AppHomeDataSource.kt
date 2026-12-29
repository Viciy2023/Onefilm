package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.SiteApi
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.History
import com.onefilm.android.tv.bean.Keep
import com.onefilm.android.tv.bean.Result
import com.onefilm.android.tv.bean.Site
import com.onefilm.android.tv.compose.bridge.HomeCategory
import com.onefilm.android.tv.compose.bridge.HomeDataSource
import com.onefilm.android.tv.compose.bridge.HomeFeed
import com.onefilm.android.tv.compose.bridge.HomeFeedCache
import com.onefilm.android.tv.compose.bridge.HomeSection
import com.onefilm.android.tv.compose.bridge.HomeSiteOption
import com.onefilm.android.tv.compose.feature.category.CategoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

class AppHomeDataSource : HomeDataSource {

    /**
     * 磁盘缓存按「接口地址 + 主页源」隔离：
     * 首页影片永远来自接口 JSON 声明的主页源，切换站点不会换内容。
     *
     * <p>主页源优先取 ConfigHomeStore 里已经落盘的值，这样冷启动（VOD 配置尚未加载）
     * 读缓存时也能算出和 load() 写入时一致的键，不会因为 getHome() 还是空站点而读 miss。
     */
    private fun cacheKey(): String {
        val configUrl = VodConfig.getUrl().orEmpty()
        val homeKey = pinnedHomeKey().orEmpty()
        return "home_v2_" + configUrl.hashCode() + "_" + homeKey.hashCode() + "_" +
            com.github.catvod.utils.LocaleManager.get()
    }

    private companion object {
        /** 首帧快照有效期：只影响冷启动第一帧能不能用旧快照，启动后仍会照常刷新。 */
        const val CACHE_TTL_MS = 7L * 24 * 60 * 60_000L
    }

    /** 磁盘反序列化快照统一重建并回填 WebConfigStore 基址（避免冷启动首帧丢失网页入口基址或旧字段）。 */
    private fun rebuildSnapshot(cached: HomeFeed): HomeFeed {
        fun rebuildCards(cards: List<com.onefilm.android.tv.compose.bridge.MediaCard>) = cards.map { c ->
            c.webUrl?.let { com.onefilm.android.tv.compose.bridge.WebConfigStore.put(c.key, it) }
            com.onefilm.android.tv.compose.bridge.MediaCard(
                key = c.key, id = c.id, title = c.title, subtitle = c.subtitle, posterUrl = c.posterUrl,
                landscapeUrl = c.landscapeUrl, siteName = c.siteName, folder = c.folder, webUrl = c.webUrl,
                progress = c.progress, lastPlayedAt = c.lastPlayedAt, positionMs = c.positionMs, durationMs = c.durationMs,
            )
        }
        return cached.copy(
            hero = rebuildCards(cached.hero),
            sections = cached.sections.map { sec -> sec.copy(items = rebuildCards(sec.items)) },
        )
    }

    /** 冷启动预取：进 App 就开始拉配置 + 主页，把网络耗时藏在开屏动画后面。 */
    @Volatile
    private var prefetchJob: kotlinx.coroutines.Deferred<HomeFeed>? = null

    private val prefetchScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    init {
        // 后台预读首帧快照：赶在 Compose 首次组合前把 feed 放进内存，冷启动可直接出卡片。
        // 放到子线程，避免 App.onCreate 主线程多做一次反序列化。
        Thread {
            val cached = runCatching { DiskCache.read<HomeFeed>(cacheKey(), CACHE_TTL_MS) }.getOrNull()?.let(::rebuildSnapshot)
            if (cached != null && HomeFeedCache.feed == null) {
                HomeFeedCache.feed = cached
            }
        }.start()
    }

    fun prefetch() {
        if (prefetchJob != null) return
        prefetchJob = prefetchScope.async { doLoad() }
    }

    /** 磁盘快照读取（IO 线程，不阻塞主线程）。 */
    override suspend fun cachedFeed(): HomeFeed? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val cached = runCatching { DiskCache.read<HomeFeed>(cacheKey(), CACHE_TTL_MS) }.getOrNull()?.let(::rebuildSnapshot)
        HomeFeedCache.feed = cached
        cached
    }

    /** 接口 JSON 自己声明的主页源；优先用落盘记录，取不到时退回当前站点。 */
    private fun pinnedHomeKey(): String? {
        val url = VodConfig.getUrl().orEmpty()
        val pinned = ConfigHomeStore.get(url)
        if (!pinned.isNullOrBlank()) return pinned
        return runCatching { VodConfig.get().getHome().key }.getOrNull()
    }

    private fun pinnedHomeSite(): Site {
        val key = pinnedHomeKey()
        val site = if (key.isNullOrBlank()) VodConfig.get().getHome() else VodConfig.get().getSite(key)
        val base = site.takeIf { it.key.isNotBlank() } ?: VodConfig.get().getHome()
        // LITE 下若接口 home 指向 .py 源：回退到首个可见非 .py 源，避免首页空白且弹窗里看不到当前源
        if (isLitePythonSite(base)) {
            val fallback = VodConfig.get().getSites().firstOrNull { s ->
                s.key.isNotBlank() && !s.isHide() && !isLitePythonSite(s)
            }
            if (fallback != null) return fallback
        }
        return base
    }

    /** LITE 无 Python 运行库：在运行包名为 .lite 时把 Python(.py) 站点从源列表过滤（其它端零影响）。 */
    private fun isLitePythonSite(site: Site): Boolean {
        val isLite = runCatching { com.onefilm.android.tv.App.get().packageName.endsWith(".lite") }.getOrDefault(false)
        return LiteSupportPolicy.isLiteUnsupportedPythonSite(site, isLite)
    }

    override fun sites(): List<HomeSiteOption> {
        val homeKey = runCatching { VodConfig.get().getHome().key }.getOrNull().orEmpty()
        return VodConfig.get().getSites()
            .filter { it.key.isNotBlank() && !it.isHide() && !isLitePythonSite(it) }
            .map { HomeSiteOption(it.key, it.name.orEmpty(), it.key == homeKey) }
    }

    override fun setHomeSite(key: String): Boolean {
        val site = VodConfig.get().getSite(key)
        if (site.key.isBlank()) return false
        // 持久化 + RefreshEvent.home() 都在 VodConfig 里完成
        VodConfig.get().setHome(site)
        // 站点变了：分类缓存与旧主页快照都属于上一个首页源，必须失效（清全部 home_ 前缀不限 URL hash）
        CategoryCache.clear()
        HomeFeedCache.feed = null
        DiskCache.deletePrefix("home_")
        return true
    }

    override suspend fun load(): HomeFeed {
        val job = prefetchJob
        prefetchJob = null
        if (job != null) {
            // 预取只在进程启动、用户还无法改配置的时间窗内发生，直接复用即可
            runCatching { job.await() }.getOrNull()?.let { return it }
        }
        return doLoad()
    }

    private suspend fun doLoad(): HomeFeed = withContext(Dispatchers.IO) {
        VodConfig.get().ensureLoaded()
        val selected = VodConfig.get().getHome()
        val homeSite = pinnedHomeSite()
        if (homeSite.key.isNullOrBlank()) {
            return@withContext HomeFeed(emptyList(), emptyList())
        }
        // LITE 下当前选中源若为 .py：分类跟随回退到可用 homeSite，避免分类请求空桩
        val effectiveSelected = if (isLitePythonSite(selected)) homeSite else selected

        // 首页影片：永远取接口声明的主页源
        val homeResult = runCatching { SiteApi.homeContent(homeSite) }.getOrNull()
        // 分类：跟随用户选中的站点；它没有分类时用主页源的
        val selectedResult: Result? = if (effectiveSelected.key != homeSite.key) {
            runCatching { SiteApi.homeContent(effectiveSelected) }.getOrNull()
        } else {
            homeResult
        }
        val typeSource = selectedResult?.takeIf { it.types.orEmpty().isNotEmpty() } ?: homeResult

        val list = homeResult?.list.orEmpty().filter { !it.name.orEmpty().isNullOrBlank() }
        val types = typeSource?.types.orEmpty()
        android.util.Log.d(
            "ComposeHome",
            "home=${homeSite.key} selected=${selected.key} list=${list.size} types=${types.size}",
        )

        val vods = HomeFeedMapper.fromVods(list, homeSite.key)
        val hero = (vods.filter { !it.posterUrl.isNullOrBlank() }.ifEmpty { vods }).take(5)
        val categories = types.map { HomeCategory(selected.key.ifBlank { homeSite.key }, it.typeId, it.typeName) }
        CategoryFilterStore.put(selected.key.ifBlank { homeSite.key }, types)
        val sections = buildList {
            HomeFeedMapper.fromHistory(History.get()).takeIf { it.isNotEmpty() }?.let {
                add(HomeSection("", it, key = "history"))
            }
            HomeFeedMapper.fromKeeps(Keep.getVod()).takeIf { it.isNotEmpty() }?.let {
                add(HomeSection("", it, key = "favorites"))
            }
            if (vods.isNotEmpty()) add(HomeSection("", vods, key = "recommend"))
        }
        HomeFeed(
            hero = hero,
            sections = sections,
            categories = categories,
            siteName = selected.name.orEmpty(),
            notice = homeResult?.msg.orEmpty(),
            // 「纯设置型」按用户当前选中的站点判断（配置中心这类站点条目全是动作卡）
            settingsStyleSite = selectedResult != null &&
                selectedResult.list.orEmpty().none { !it.pic.orEmpty().isNullOrBlank() } &&
                typeSource?.types.orEmpty().isNotEmpty(),
            // 分类来自接口自己的主页源 → 分类里的影片卡走搜索结果；
            // 来自用户单独挑选的站点 → 走详情播放。
            categoryToSearch = selected.key == homeSite.key,
        ).also {
            HomeFeedCache.feed = it
            DiskCache.write(cacheKey(), it)
        }
    }
}
