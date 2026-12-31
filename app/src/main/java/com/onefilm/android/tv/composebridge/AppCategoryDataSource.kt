package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.SiteApi
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.compose.bridge.CategoryDataSource
import com.onefilm.android.tv.compose.bridge.CategoryFilterGroup
import com.onefilm.android.tv.compose.bridge.CategoryFilterOption
import com.onefilm.android.tv.compose.bridge.CategoryPage
import com.onefilm.android.tv.compose.feature.category.CategoryFilterController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppCategoryDataSource : CategoryDataSource {

    override suspend fun load(
        key: String,
        tid: String,
        page: Int,
        selected: Map<String, String>,
    ): CategoryPage = withContext(Dispatchers.IO) {
        VodConfig.get().ensureLoaded()
        // 磁盘缓存带配置 cid 隔离，避免切接口后同 key/tid 命中上一接口分类
        val scope = VodConfig.getCid().toString()
        val cacheKey = "category_${scope}_${key}_${tid}_${page}_${selected.hashCode()}_${com.github.catvod.utils.LocaleManager.get()}"
        // 仅首页读磁盘缓存：分页请求必须打真实接口，避免第二页永远拿旧快照/漏页
        if (page <= 1) DiskCache.read<CategoryPage>(cacheKey)?.let { cached ->
            if (cached.filters.isNotEmpty()) {
                CategoryFilterStore.putGroups(tid, cached.filters, key)
                // Compose 快照状态必须在主线程写入，避免与主线程首帧组合并发导致快照未应用崩溃
                withContext(Dispatchers.Main) { CategoryFilterController.refreshFilters() }
            }
            return@withContext cached
        }
        VodConfig.get().ensureLoaded()
        val extend = HashMap(selected)
        val result = SiteApi.categoryContent(key, tid, page.toString(), true, extend)
        android.util.Log.d("ComposeCategory", "key=$key tid=$tid list=${result.list.size} firstId=${result.list.firstOrNull()?.id} firstName=${result.list.firstOrNull()?.name}")
        val type = result.types.firstOrNull { it.typeId == tid }
        val filterGroups = if (!type?.filters.isNullOrEmpty()) {
            type!!.filters.map(CategoryFilterStore::fromFilter)
        } else {
            CategoryFilterStore.get(tid, key)
        }
        if (filterGroups.isNotEmpty()) {
            CategoryFilterStore.putGroups(tid, filterGroups, key)
            withContext(Dispatchers.Main) { CategoryFilterController.refreshFilters() }
        }
        val pc = result.pageCount ?: 0
        val hasMore = if (pc > 0) page < pc else result.list.size >= 10
        CategoryPage(
            title = type?.typeName.orEmpty(),
            items = HomeFeedMapper.fromVods(result.list, key),
            filters = filterGroups,
            page = page,
            hasMore = hasMore,
        ).also { if (page <= 1) DiskCache.write(cacheKey, it) }
    }

    override fun hasFilters(tid: String): Boolean =
        tid.isNotBlank() && CategoryFilterStore.get(tid).isNotEmpty()

    override fun hasFilters(key: String, tid: String): Boolean =
        tid.isNotBlank() && CategoryFilterStore.get(tid, key).isNotEmpty()
}
