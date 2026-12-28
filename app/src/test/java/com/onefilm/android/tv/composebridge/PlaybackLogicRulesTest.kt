package com.onefilm.android.tv.compose.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D15–D18：字幕循环、字幕颜色、屏蔽词分隔、片头片尾安全区间纯逻辑。 */
class PlaybackLogicRulesTest {

    @Test
    fun subtitleCyclesThroughAllTracksThenOffThenFirst() {
        // 3 条字幕轨：0 -> 1 -> 2 -> 关(-1) -> 0
        assertEquals(1, PlaybackLogicRules.nextSubtitleTarget(0, currentlyOff = false, trackCount = 3))
        assertEquals(2, PlaybackLogicRules.nextSubtitleTarget(1, currentlyOff = false, trackCount = 3))
        assertEquals(-1, PlaybackLogicRules.nextSubtitleTarget(2, currentlyOff = false, trackCount = 3))
        assertEquals(0, PlaybackLogicRules.nextSubtitleTarget(-1, currentlyOff = true, trackCount = 3))
        assertEquals(-2, PlaybackLogicRules.nextSubtitleTarget(0, currentlyOff = false, trackCount = 0))
    }

    @Test
    fun subtitleColorMatchesFiveColorPalette() {
        val palette = listOf(0xFFFFFFFF.toInt(), 0xFFFFFF00.toInt(), 0xFF00E5FF.toInt(), 0xFF76FF03.toInt(), 0xFFFF9800.toInt())
        assertEquals(1, PlaybackLogicRules.nextColorIndex(palette[0], palette))
        assertEquals(3, PlaybackLogicRules.nextColorIndex(palette[2], palette))
        assertEquals(0, PlaybackLogicRules.nextColorIndex(palette[4], palette))
        assertEquals(0, PlaybackLogicRules.nextColorIndex(12345, palette))
    }

    @Test
    fun subtitleTrackIdentityDistinguishesSameNameTracks() {
        val a = PlaybackLogicRules.trackIdentity(3, "1", "zh", "简体中文")
        val b = PlaybackLogicRules.trackIdentity(3, "2", "zh", "简体中文")
        val c = PlaybackLogicRules.trackIdentity(3, "1", "en", "简体中文")
        assertTrue(a != b)
        assertTrue(a != c)
        assertEquals(a, PlaybackLogicRules.trackIdentity(3, "1", "zh", "简体中文"))
    }

    @Test
    fun blockWordsSplitByCommaSemicolonSpaceAndNewline() {
        assertEquals(listOf("广告", "推广", "测试"), PlaybackLogicRules.parseBlockWords("广告, 推广\n测试"))
        assertEquals(listOf("a", "b", "c"), PlaybackLogicRules.parseBlockWords("a，b;c"))
        assertEquals(emptyList<String>(), PlaybackLogicRules.parseBlockWords("  "))
    }

    @Test
    fun markerSkipOnlyWithinSafeRanges() {
        val dur = 1_000_000L
        // 片头标记在 30 秒（3%）合法 -> 跳；在 300 秒（30%）剧中间误标 -> 不跳
        assertTrue(PlaybackLogicRules.shouldSkipOpening(30_000L, dur))
        assertFalse(PlaybackLogicRules.shouldSkipOpening(300_000L, dur))
        // 片尾标记在 80%（合理片尾区间）且播放进度已到 -> 触发；在 40% 剧中间误标 -> 绝不触发连环跳
        assertTrue(PlaybackLogicRules.shouldTriggerEnding(800_000L, dur, 800_000L))
        assertFalse(PlaybackLogicRules.shouldTriggerEnding(400_000L, dur, 410_000L))
        assertFalse(PlaybackLogicRules.shouldTriggerEnding(800_000L, dur, 500_000L))
    }
}
