package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 弹幕颜色模式、屏蔽词即时过滤与磁盘缓存配额纯规则测试（批次 5）。 */
class DanmakuVisualAndCacheRulesTest {

    @Test
    fun randomColorModeUsesInstanceSeedNotTextHash() {
        val a = PlaybackLogicRules.danmakuColorIndex(colorMode = 2, sequence = 0, randomSeed = 17, paletteSize = 10)
        val b = PlaybackLogicRules.danmakuColorIndex(colorMode = 2, sequence = 1, randomSeed = 99, paletteSize = 10)
        assertEquals(17 % 10, a)
        assertEquals(99 % 10, b)
    }

    @Test
    fun colorfulModeCyclesPaletteBySequenceDistinctFromRandom() {
        val c0 = PlaybackLogicRules.danmakuColorIndex(colorMode = 3, sequence = 0, randomSeed = 12345, paletteSize = 5)
        val c1 = PlaybackLogicRules.danmakuColorIndex(colorMode = 3, sequence = 1, randomSeed = 12345, paletteSize = 5)
        assertEquals(0, c0)
        assertEquals(1, c1)
        assertEquals(4, PlaybackLogicRules.danmakuColorIndex(colorMode = 3, sequence = 4, randomSeed = 1, paletteSize = 5))
    }

    @Test
    fun filterBlockWordsRemovesMatchingImmediately() {
        val texts = listOf("hello world", "这是广告别买", "正常弹幕")
        val words = PlaybackLogicRules.parseBlockWords("广告 推广")
        val after = PlaybackLogicRules.filterDanmakuTexts(texts, words)
        assertEquals(listOf("hello world", "正常弹幕"), after)
    }

    @Test
    fun diskCachePrunePlanDeletesOldestUntilWithinLimit() {
        val entries = listOf(
            Triple("a", 300L, 100L),
            Triple("b", 300L, 200L),
            Triple("c", 300L, 300L),
        )
        val toDelete = PlaybackLogicRules.lruPrunePlan(entries, limitBytes = 500L)
        assertEquals(listOf("a", "b"), toDelete)
        assertTrue(PlaybackLogicRules.lruPrunePlan(entries, limitBytes = 1000L).isEmpty())
    }
}
