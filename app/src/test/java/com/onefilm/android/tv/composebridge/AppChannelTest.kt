package com.onefilm.android.tv.composebridge

import org.junit.Assert.assertEquals
import org.junit.Test

class AppChannelTest {

    @Test
    fun tvUsesInstalledAbi() {
        assertEquals(
            "TV · arm64-v8a",
            AppChannel.label("com.onefilm.android.tv", "arm64-v8a", listOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals(
            "TV · armeabi-v7a",
            AppChannel.label("com.onefilm.android.tv", "armeabi-v7a", listOf("arm64-v8a", "armeabi-v7a")),
        )
    }

    @Test
    fun liteIsFixedToArmeabiV7a() {
        assertEquals(
            "LITE · armeabi-v7a",
            AppChannel.label("com.onefilm.android.tv.lite", "arm64-v8a", listOf("arm64-v8a")),
        )
    }

    @Test
    fun mobileKeepsExistingSupportedAbiLabel() {
        assertEquals(
            "Mobile · arm64-v8a",
            AppChannel.label("com.onefilm.android.tv.mobile", null, listOf("arm64-v8a", "armeabi-v7a")),
        )
    }
}
