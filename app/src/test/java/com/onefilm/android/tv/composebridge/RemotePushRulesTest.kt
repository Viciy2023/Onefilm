package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.bridge.RemotePushRules
import com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** D10/D11：网页推送设置键名路由与远程弹幕格式解析纯逻辑。 */
class RemotePushRulesTest {

    @Test
    fun settingKeysRouteToCorrectFieldsNotAddressDraft() {
        assertEquals(SettingKind.DANMAKU_API, RemotePushRules.mapSettingKind("danmaku"))
        assertEquals(SettingKind.DANMAKU_API, RemotePushRules.mapSettingKind("弹幕"))
        assertEquals(SettingKind.EPG_URL, RemotePushRules.mapSettingKind("epg"))
        assertEquals(SettingKind.EPG_URL, RemotePushRules.mapSettingKind("epg_url"))
        assertEquals(SettingKind.MTRAN_URL, RemotePushRules.mapSettingKind("mtran_url"))
        assertEquals(SettingKind.MTRAN_KEY, RemotePushRules.mapSettingKind("mtran_key"))
        assertEquals(SettingKind.LLM_URL, RemotePushRules.mapSettingKind("llm_url"))
        assertEquals(SettingKind.LLM_KEY, RemotePushRules.mapSettingKind("llm_key"))
        assertEquals(SettingKind.LLM_MODEL, RemotePushRules.mapSettingKind("llm_model"))
        assertEquals(SettingKind.ADDRESS_KEY, RemotePushRules.mapSettingKind("#key"))
        assertEquals(SettingKind.ADDRESS_MODEL, RemotePushRules.mapSettingKind("#model"))
        assertEquals(SettingKind.ADDRESS_DRAFT, RemotePushRules.mapSettingKind("vod_line"))
        assertEquals(SettingKind.ADDRESS_DRAFT, RemotePushRules.mapSettingKind(""))
    }

    @Test
    fun parseDanmakuReadsOptionalHeaderAndCurrentTime() {
        val d = RemotePushRules.parseDanmaku("[5.5,1,25,16711680] hello ", 60_000L)!!
        assertEquals(65_500L, d.timeMs)
        assertEquals(1, d.mode)
        assertEquals(25, d.size)
        assertEquals(16711680, d.color)
        assertEquals("hello", d.body)

        val plain = RemotePushRules.parseDanmaku("普通弹幕", 12_000L)!!
        assertEquals(12_000L, plain.timeMs)
        assertEquals(1, plain.mode)
        assertEquals("普通弹幕", plain.body)

        assertNull(RemotePushRules.parseDanmaku("   ", 0L))
        assertNull(RemotePushRules.parseDanmaku("", 0L))
    }
}
