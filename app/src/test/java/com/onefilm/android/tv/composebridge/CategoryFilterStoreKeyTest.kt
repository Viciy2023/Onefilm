package com.onefilm.android.tv.composebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** D22：分类筛选缓存 key 按站点隔离，避免跨接口串筛选条件。 */
class CategoryFilterStoreKeyTest {

    @Test
    fun sameTidOnDifferentSitesGetsDistinctCacheKeys() {
        val k1 = CategoryFilterStore.cacheKey("siteA", "action")
        val k2 = CategoryFilterStore.cacheKey("siteB", "action")
        assertNotEquals(k1, k2)
        assertEquals(k1, CategoryFilterStore.cacheKey("siteA", "action"))
    }
}
