package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.feature.settings.SettingValueRules
import org.junit.Assert.assertEquals
import org.junit.Test

/** D23：设置数值选项解析与选项索引匹配（与界面显示语言解耦）。 */
class SettingValueRulesTest {

    @Test
    fun playTimeoutSecondsFromIndexNeverDependsOnChineseUnitSuffix() {
        // 英文 options = ["5 sec", "10 sec", "15 sec", "30 sec", "60 sec"] 时必须取到 10 而不是解析失败回 15
        assertEquals(10, SettingValueRules.playTimeoutAtIndex(1, currentSeconds = 15))
        assertEquals(30, SettingValueRules.playTimeoutAtIndex(3, currentSeconds = 15))
        // 自定义历史值 20 秒已插入排序列表时仍按下标精准对应
        assertEquals(20, SettingValueRules.playTimeoutAtIndex(3, currentSeconds = 20))
        assertEquals(15, SettingValueRules.playTimeoutAtIndex(2, currentSeconds = 20))
        assertEquals(60, SettingValueRules.playTimeoutAtIndex(5, currentSeconds = 20))
    }

    @Test
    fun resolveOptionIndexFallsBackToNumericMatchInsteadOfAlwaysZero() {
        val options = listOf("1 秒", "2 秒", "5 秒", "10 秒")
        assertEquals(2, SettingValueRules.resolveOptionIndex("5 秒", options))
        assertEquals(3, SettingValueRules.resolveOptionIndex("10 秒", options))
        assertEquals(0, SettingValueRules.resolveOptionIndex("完全无匹配文本", options))
    }

    @Test
    fun timeoutRegexParsesSecondsAndMillisecondsSafely() {
        assertEquals(15_000L, SettingValueRules.parseTimeoutMs("15s"))
        assertEquals(30_000L, SettingValueRules.parseTimeoutMs("30 秒"))
        assertEquals(2_000L, SettingValueRules.parseTimeoutMs("2000ms"))
        assertEquals(12_500L, SettingValueRules.parseTimeoutMs("12.5秒"))
        assertEquals(15_000L, SettingValueRules.parseTimeoutMs("abc"))
        assertEquals(15_000L, SettingValueRules.parseTimeoutMs("0"))
        assertEquals(15_000L, SettingValueRules.parseTimeoutMs(null))
    }
}
