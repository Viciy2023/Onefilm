package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.bean.Filter
import com.onefilm.android.tv.compose.bridge.CategoryFilterGroup
import com.onefilm.android.tv.compose.bridge.CategoryFilterOption
import java.util.concurrent.ConcurrentHashMap

/** 旧版首页会把站点分类的筛选条件缓存起来；分类页从这里取（按 站点key|分类tid 隔离防跨站串数据）。 */
object CategoryFilterStore {

    private val store = ConcurrentHashMap<String, List<CategoryFilterGroup>>()

    @JvmStatic
    fun cacheKey(siteKey: String, tid: String): String = "${siteKey.orEmpty()}|${tid.orEmpty()}"

    @JvmStatic
    fun put(types: List<com.onefilm.android.tv.bean.Class>) = put("", types)

    fun put(siteKey: String, types: List<com.onefilm.android.tv.bean.Class>) {
        types.forEach { type ->
            if (type.typeId != null) store[cacheKey(siteKey, type.typeId)] = type.filters.map(::fromFilter)
        }
    }

    fun get(tid: String): List<CategoryFilterGroup> = get(tid, "")

    fun get(tid: String, siteKey: String): List<CategoryFilterGroup> = store[cacheKey(siteKey, tid)].orEmpty()

    /** 分类页加载时拿到的筛选条件也缓存起来，供标签图标判断。 */
    @JvmOverloads
    fun putGroups(tid: String, groups: List<CategoryFilterGroup>, siteKey: String = "") {
        if (tid.isNotBlank() && groups.isNotEmpty()) store[cacheKey(siteKey, tid)] = groups
    }

    fun fromFilter(filter: Filter): CategoryFilterGroup = CategoryFilterGroup(
        key = filter.key.orEmpty(),
        name = filter.name.orEmpty(),
        options = filter.value.map { CategoryFilterOption(it.n.orEmpty(), it.v.orEmpty()) },
    )
}
