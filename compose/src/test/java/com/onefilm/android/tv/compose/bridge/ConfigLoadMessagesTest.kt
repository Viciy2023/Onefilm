package com.onefilm.android.tv.compose.bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigLoadMessagesTest {
    @Test
    fun timeoutMessageDetection() {
        assertTrue(ConfigLoadMessages.isTimeout("timeout"))
        assertTrue(ConfigLoadMessages.isTimeout("connect timed out"))
        assertTrue(ConfigLoadMessages.isTimeout("加载超时，请检查网络或接口地址。"))
        assertFalse(ConfigLoadMessages.isTimeout("HTTP 404"))
    }

    @Test
    fun shortErrorKeepsOnlyFirstNonBlankLine() {
        assertEquals("获取配置失败", ConfigLoadMessages.shortError("\n获取配置失败\n第二行"))
        assertEquals("", ConfigLoadMessages.shortError(null))
    }
}
