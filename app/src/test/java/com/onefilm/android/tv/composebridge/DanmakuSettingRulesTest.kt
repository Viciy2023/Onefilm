package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.feature.settings.DanmakuSettingRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D31/D41：弹幕接口 type=3 路由谓词与弹幕地址分隔规则。 */
class DanmakuSettingRulesTest {
    @Test
    fun onlyTypeThreeRoutesToDanmakuBranch() {
        assertTrue(DanmakuSettingRules.isDanmakuType(3))
        assertFalse(DanmakuSettingRules.isDanmakuType(0))
        assertFalse(DanmakuSettingRules.isDanmakuType(1))
        assertFalse(DanmakuSettingRules.isDanmakuType(2))
        assertFalse(DanmakuSettingRules.isDanmakuType(4))
    }

    @Test
    fun splitUrlsKeepsQueryCommaAndAmpersandIntact() {
        val urls = DanmakuSettingRules.splitDanmakuUrls("https://a.test/dm?a=1,2&b=3\nhttps://b.test/dm;c")
        assertEquals(listOf("https://a.test/dm?a=1,2&b=3", "https://b.test/dm", "c"), urls)
        val normal = DanmakuSettingRules.splitDanmakuUrls("https://a.test/api\nhttps://b.test/api；https://c.test/x")
        assertEquals(listOf("https://a.test/api", "https://b.test/api", "https://c.test/x"), normal)
        assertTrue(DanmakuSettingRules.splitDanmakuUrls("  ").isEmpty())
    }

    @Test
    fun danmakuHttpUrlValidation() {
        assertTrue(DanmakuSettingRules.isValidDanmakuHttpUrl("http://127.0.0.1:8080/api"))
        assertTrue(DanmakuSettingRules.isValidDanmakuHttpUrl("https://dm.test/api"))
        assertFalse(DanmakuSettingRules.isValidDanmakuHttpUrl("file:///sdcard/dm"))
        assertFalse(DanmakuSettingRules.isValidDanmakuHttpUrl(""))
    }
}
