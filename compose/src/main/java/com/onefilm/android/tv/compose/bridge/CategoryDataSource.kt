package com.onefilm.android.tv.compose.bridge

import java.io.Serializable

data class CategoryFilterOption(val name: String, val value: String) : Serializable

data class CategoryFilterGroup(
    val key: String,
    val name: String,
    val options: List<CategoryFilterOption>,
) : Serializable

data class CategoryPage(
    val title: String,
    val items: List<MediaCard>,
    val filters: List<CategoryFilterGroup> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
) : Serializable

interface CategoryDataSource {
    suspend fun load(
        key: String,
        tid: String,
        page: Int = 1,
        selected: Map<String, String> = emptyMap(),
    ): CategoryPage

    /** 该分类是否有筛选条件（用于分类页标签上的漏斗图标）。 */
    fun hasFilters(tid: String): Boolean = false
    /** 按站点隔离查询是否有筛选条件（默认回退旧接口兼容其它端实现）。 */
    fun hasFilters(key: String, tid: String): Boolean = hasFilters(tid)
}
