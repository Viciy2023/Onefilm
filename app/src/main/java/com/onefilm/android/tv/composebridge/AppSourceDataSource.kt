package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.compose.bridge.SourceDataSource
import com.onefilm.android.tv.compose.bridge.SourceItem
import com.github.catvod.utils.Trans
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class AppSourceDataSource : SourceDataSource {

    /**
     * 跨站找片复用受控聚合搜索 [AppSearchDataSource]：
     * 自带禁用站点过滤、LITE .py 过滤、并发信号量上限、网盘/native 重型源串行与 Future.get 线程超时，
     * 不再在这里另起一套裸 async 全站并发（避免绕过勾选与原生 .so 并发崩溃风险）。
     */
    override suspend fun load(title: String): List<SourceItem> = withContext(Dispatchers.IO) {
        VodConfig.get().ensureLoaded()
        val key = Trans.t2s(title).trim()
        if (key.isEmpty()) return@withContext emptyList()
        val isLite = com.onefilm.android.tv.App.get().packageName.endsWith(".lite")

        val cached = SearchResultCache.items.filter { card ->
            val name = Trans.t2s(card.title)
            (name == key || name.contains(key)) &&
                !(isLite && LiteSupportPolicy.isPythonSpec(VodConfig.get().getSite(card.key)?.api, card.key))
        }
        if (cached.isNotEmpty()) {
            return@withContext cached.map { card ->
                SourceItem(
                    siteName = VodConfig.get().getSite(card.key)?.name.orEmpty(),
                    key = card.key,
                    id = card.id,
                    title = card.title,
                    subtitle = card.subtitle,
                    posterUrl = card.posterUrl,
                )
            }.distinctBy { "${it.key}:${it.id}" }
        }

        val found = LinkedHashMap<String, SourceItem>()
        // 受控搜索内部已有总超时与单站超时，外层再加一道总兜底保证一定返回
        withTimeoutOrNull(18_000L) {
            AppSearchDataSource().search(key, 1).collect { progress ->
                for (card in progress.items) {
                    val cardKey = card.key
                    if (cardKey.isBlank() || card.id.isBlank()) continue
                    if (isLite && LiteSupportPolicy.isPythonSpec(VodConfig.get().getSite(cardKey)?.api, cardKey)) continue
                    val tName = Trans.t2s(card.title)
                    if (tName != key && !tName.contains(key)) continue
                    val idKey = "${cardKey}:${card.id}"
                    if (!found.containsKey(idKey)) {
                        found[idKey] = SourceItem(
                            siteName = VodConfig.get().getSite(cardKey)?.name.orEmpty(),
                            key = cardKey,
                            id = card.id,
                            title = card.title,
                            subtitle = card.subtitle,
                            posterUrl = card.posterUrl,
                        )
                    }
                }
            }
        }
        val results = found.values.toList().sortedByDescending { Trans.t2s(it.title) == key }
        if (results.isNotEmpty()) {
            SearchResultCache.items = (results.map { item ->
                com.onefilm.android.tv.compose.bridge.MediaCard(
                    key = item.key,
                    id = item.id,
                    title = item.title,
                    subtitle = item.subtitle,
                    posterUrl = item.posterUrl,
                )
            } + SearchResultCache.items).distinctBy { "${it.key}:${it.id}" }
        }
        results
    }
}
