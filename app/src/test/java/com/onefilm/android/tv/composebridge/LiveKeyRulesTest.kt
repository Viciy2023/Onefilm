package com.onefilm.android.tv.compose.feature.live

import org.junit.Assert.assertEquals
import org.junit.Test

/** D20：直播数字键选台解析（台号优先，其次频道列表 1-based 序号）。 */
class LiveKeyRulesTest {

    @Test
    fun matchesChannelNumberFirstThenListOrder() {
        val numbers = listOf("1", "2", "12", "8")
        // 数字 12 精确匹配台号 "12"（下标 2）
        assertEquals(2, LiveKeyRules.resolveDigitIndex("12", numbers))
        // 前导零 "08" 匹配台号 "8"（下标 3）
        assertEquals(3, LiveKeyRules.resolveDigitIndex("08", numbers))
        // 未匹配台号但在列表序号范围内时回退列表序号（如数字 3 -> 第 3 个频道下标 2）
        assertEquals(2, LiveKeyRules.resolveDigitIndex("3", listOf("1", "2", "9", "8")))
    }

    @Test
    fun invalidNumbersReturnMinusOne() {
        assertEquals(-1, LiveKeyRules.resolveDigitIndex("0", listOf("1", "2")))
        assertEquals(-1, LiveKeyRules.resolveDigitIndex("99", listOf("1", "2")))
        assertEquals(-1, LiveKeyRules.resolveDigitIndex("", listOf("1", "2")))
    }
}
