package com.onefilm.android.tv.composebridge

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「启动页」目标的纯逻辑测试。
 *
 * 不读取 SharedPreferences：只验证冷启动分流时的判定，任何异常值都必须回落到点播。
 */
class StartupTargetTest {

    @Test
    fun liveValueStartsLive() {
        assertTrue(StartupTarget.isLive(StartupTarget.LIVE))
    }

    @Test
    fun vodAndUnknownValuesStartVod() {
        listOf(StartupTarget.VOD, -1, 2, 99).forEach { value ->
            assertFalse("value=$value should not start live", StartupTarget.isLive(value))
        }
    }
}
