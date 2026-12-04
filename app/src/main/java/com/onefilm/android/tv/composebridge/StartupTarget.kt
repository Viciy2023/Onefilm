package com.onefilm.android.tv.composebridge

/**
 * 「启动页」设置：冷启动进入的页面。
 *
 * 键与取值由 TV/LITE 的 EntryActivity 与手机的 MobileEntryActivity 共用；
 * 只有明确等于 [LIVE] 时才进直播，其余异常值一律回落到点播。
 */
object StartupTarget {

    const val KEY = "startup_target"

    const val VOD = 0
    const val LIVE = 1

    @JvmStatic
    fun isLive(value: Int): Boolean = value == LIVE
}
