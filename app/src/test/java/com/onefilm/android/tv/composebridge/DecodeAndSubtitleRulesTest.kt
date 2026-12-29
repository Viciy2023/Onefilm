package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 解码偏好与字幕样式联动纯规则测试（批次 2）。 */
class DecodeAndSubtitleRulesTest {

    @Test
    fun audioSoftPreferenceOverridesHardWhenToggleOn() {
        assertTrue(PlaybackLogicRules.effectiveAudioSoft(menuSoft = false, preferAudioSoft = true))
        assertTrue(PlaybackLogicRules.effectiveAudioSoft(menuSoft = true, preferAudioSoft = false))
        assertFalse(PlaybackLogicRules.effectiveAudioSoft(menuSoft = false, preferAudioSoft = false))
    }

    @Test
    fun videoSoftPreferenceOverridesHardWhenToggleOn() {
        assertTrue(PlaybackLogicRules.effectiveVideoSoft(menuSoft = false, preferVideoSoft = true))
        assertFalse(PlaybackLogicRules.effectiveVideoSoft(menuSoft = false, preferVideoSoft = false))
    }

    @Test
    fun subtitleOutlinePxScalesWithEdgeWidthSetting() {
        assertEquals(0f, PlaybackLogicRules.subtitleOutlinePx(0f, density = 2f), 0.01f)
        assertEquals(3f, PlaybackLogicRules.subtitleOutlinePx(1f, density = 2f), 0.01f)
        assertEquals(6f, PlaybackLogicRules.subtitleOutlinePx(2f, density = 2f), 0.01f)
        assertEquals(12f, PlaybackLogicRules.subtitleOutlinePx(4f, density = 2f), 0.01f)
    }

    @Test
    fun subtitleStyleAfterColorPickSwitchesToCustomWhenNotAlreadyCustom() {
        // 自定义常量 2 = SubtitleSetting.STYLE_CUSTOM
        assertEquals(2, PlaybackLogicRules.subtitleStyleAfterColorPick(currentStyle = 0))
        assertEquals(2, PlaybackLogicRules.subtitleStyleAfterColorPick(currentStyle = 1))
        assertEquals(2, PlaybackLogicRules.subtitleStyleAfterColorPick(currentStyle = 2))
    }
}
