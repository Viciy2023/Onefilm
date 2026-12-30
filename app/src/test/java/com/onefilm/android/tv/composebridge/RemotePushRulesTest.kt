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
    fun pushedTargetFromQrPreservesExplicitTargetInsteadOfFallingBackToVod() {
        // 扫码 URL 携带的 target=epg/wall/danmaku/mtran/llm 必须原样透传，不能被分类器降级成 vod 再触发自动跳走
        assertEquals(
            "epg",
            RemotePushRules.classifyPushedSetting(
                com.onefilm.android.tv.compose.bridge.PushedSetting("http://192.168.1.81:1905/epg.xml", "", "epg")
            ).target,
        )
        assertEquals(
            "wall",
            RemotePushRules.classifyPushedSetting(
                com.onefilm.android.tv.compose.bridge.PushedSetting("https://example.com/wall.json", "", "wall")
            ).target,
        )
        assertEquals(
            "live",
            RemotePushRules.classifyPushedSetting(
                com.onefilm.android.tv.compose.bridge.PushedSetting("http://example.com/live.json", "", "live")
            ).target,
        )
        // 未带 target 的推送保持原行为：按当前页的 currentTargetHint 接收（例如当前在直播接口页）
        assertEquals(
            "live",
            RemotePushRules.classifyPushedSetting(
                com.onefilm.android.tv.compose.bridge.PushedSetting("http://example.com/live.json", "", ""),
                currentTargetHint = "live",
            ).target,
        )
    }

    @Test
    fun classifyOnlyKeepsEpgTargetInsteadOfDowngradingToVod() {
        val d = RemotePushRules.classifyPushedSetting(
            com.onefilm.android.tv.compose.bridge.PushedSetting("http://192.168.1.81:1905/epg.xml", "", "epg")
        )
        assertEquals("epg", d.target)
    }

    @Test
    fun labelForPushTargetMapsAllSevenInterfacesAndNeverFallsBackUnknownToVod() {
        assertEquals("点播接口", RemotePushRules.labelForPushTarget("vod"))
        assertEquals("直播接口", RemotePushRules.labelForPushTarget("live"))
        assertEquals("EPG 接口", RemotePushRules.labelForPushTarget("epg"))
        assertEquals("壁纸接口", RemotePushRules.labelForPushTarget("wall"))
        assertEquals("弹幕 API", RemotePushRules.labelForPushTarget("danmaku"))
        assertEquals("MTranServer字幕接口", RemotePushRules.labelForPushTarget("mtran"))
        assertEquals("AI字幕模型接口", RemotePushRules.labelForPushTarget("llm"))
        // 未知 target 必须返回 null，调用方绝不回退点播接口（防止回弹回归）
        assertNull(RemotePushRules.labelForPushTarget("unknown"))
        assertNull(RemotePushRules.labelForPushTarget(""))
        assertNull(RemotePushRules.labelForPushTarget(null))
    }

    @Test
    fun classifyWallDanmakuMtranLlmKeepTheirOwnTargetsNotVod() {
        for (t in listOf("wall", "danmaku", "mtran", "llm")) {
            val d = RemotePushRules.classifyPushedSetting(
                com.onefilm.android.tv.compose.bridge.PushedSetting("http://example.com/cfg", "", t)
            )
            assertEquals(t, d.target)
            assertEquals(SettingKind.ADDRESS_DRAFT, d.kind)
        }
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
