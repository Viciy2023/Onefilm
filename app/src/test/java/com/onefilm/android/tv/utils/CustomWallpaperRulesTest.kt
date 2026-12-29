package com.onefilm.android.tv.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomWallpaperRulesTest {

    @Test
    fun sampleSize_largeLandscape_scalesWithinMaxDim() {
        val s = CustomWallpaperStore.computeSampleSize(4000, 2000, 2560)
        assertTrue("sample size should be >= 2, got $s", s >= 2)
        assertTrue("4000/$s should <= 2560", 4000 / s <= 2560)
    }

    @Test
    fun sampleSize_smallImage_returns1() {
        assertEquals(1, CustomWallpaperStore.computeSampleSize(1920, 1080, 2560))
    }

    @Test
    fun sampleSize_invalidOrPortraitSafe() {
        assertEquals(1, CustomWallpaperStore.computeSampleSize(0, 100, 2560))
        assertEquals(1, CustomWallpaperStore.computeSampleSize(-10, -10, 2560))
        val s = CustomWallpaperStore.computeSampleSize(3000, 6000, 2560)
        assertTrue(6000 / s <= 2560)
    }

    @Test
    fun wallTypeFor_customKeepsExternalTypeSeparate() {
        // value=6 自定义壁纸固定静态图片 type=0，且不能改写外部壁纸（网络壁纸5）的类型
        assertEquals(0, CustomWallpaperStore.wallTypeFor(wall = 6, externalWallType = 2))
        assertEquals(2, CustomWallpaperStore.wallTypeFor(wall = 5, externalWallType = 2))
        assertEquals(0, CustomWallpaperStore.wallTypeFor(wall = 3, externalWallType = 2))
    }

    @Test
    fun nextCycleWallpaper_includesCustomValue6() {
        assertEquals(6, CustomWallpaperStore.nextCycleWallpaper(5))
        assertEquals(0, CustomWallpaperStore.nextCycleWallpaper(6))
        assertEquals(1, CustomWallpaperStore.nextCycleWallpaper(0))
    }
}
