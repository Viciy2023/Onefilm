package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 弹幕三开关联动纯规则测试（对应用户确认：主带从、子可独立关、三条件满足才自动搜载）。 */
class DanmakuSwitchRulesTest {

    @Test
    fun masterOnTurnsAllThreeOnAndMasterOffTurnsAllThreeOff() {
        assertEquals(Triple(true, true, true), PlaybackLogicRules.danmakuMasterTransition(true))
        assertEquals(Triple(false, false, false), PlaybackLogicRules.danmakuMasterTransition(false))
    }

    @Test
    fun subToggleKeepsMasterAndChangesOnlyThatSubSwitch() {
        // S=true,L=true,A=true -> 单独关 A -> (true, true, false)
        assertEquals(Triple(true, true, false), PlaybackLogicRules.danmakuSubTransition(true, true, true, isLoad = false, next = false))
        assertEquals(Triple(true, false, true), PlaybackLogicRules.danmakuSubTransition(true, true, true, isLoad = true, next = false))
        // S=false -> 单独开 A 只开 A，S 仍为 false
        assertEquals(Triple(false, false, true), PlaybackLogicRules.danmakuSubTransition(false, false, false, isLoad = false, next = true))
    }

    @Test
    fun autoDanmakuAllowedOnlyWhenAllThreeOnAndApiConfigured() {
        assertTrue(PlaybackLogicRules.canAutoLoadDanmaku(show = true, load = true, auto = true, apiConfigured = true))
        assertFalse(PlaybackLogicRules.canAutoLoadDanmaku(show = false, load = true, auto = true, apiConfigured = true))
        assertFalse(PlaybackLogicRules.canAutoLoadDanmaku(show = true, load = false, auto = true, apiConfigured = true))
        assertFalse(PlaybackLogicRules.canAutoLoadDanmaku(show = true, load = true, auto = false, apiConfigured = true))
        assertFalse(PlaybackLogicRules.canAutoLoadDanmaku(show = true, load = true, auto = true, apiConfigured = false))
    }

    @Test
    fun sessionShowDefaultsOffAndSurvivesContentPrefixSwitch() {
        // 规则1运行期保持：冷启动会话初始 false；切不同影片不应改变会话开关
        assertFalse(PlaybackLogicRules.initialSessionDanmakuShow())
        assertTrue(PlaybackLogicRules.shouldKeepSessionDanmakuOnSwitch(previousSessionShow = true))
    }

    @Test
    fun blockWordsSplitSupportsSpaceCommaSemicolonAndNewline() {
        assertEquals(listOf("广告", "推广", "垃圾", "剧透"), PlaybackLogicRules.parseBlockWords("广告 推广,垃圾\n剧透"))
        assertEquals(listOf("a", "b"), PlaybackLogicRules.parseBlockWords("a，b"))
    }
}
