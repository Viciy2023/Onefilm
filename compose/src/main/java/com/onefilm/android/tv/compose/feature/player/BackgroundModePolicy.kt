package com.onefilm.android.tv.compose.feature.player

/**
 * 后台播放策略纯逻辑（0=关闭/暂停，1=后台继续播放，2=画中画）：
 * 当 PiP 系统能力不可用但用户设为 2 时，退回后台继续播放而不是强行杀声。
 */
object BackgroundModePolicy {

    enum class LeaveAction { PAUSE, KEEP_BACKGROUND, ENTER_PIP }

    fun onUserLeave(mode: Int, systemSupportsPip: Boolean): LeaveAction = when (mode) {
        1 -> LeaveAction.KEEP_BACKGROUND
        2 -> if (systemSupportsPip) LeaveAction.ENTER_PIP else LeaveAction.KEEP_BACKGROUND
        else -> LeaveAction.PAUSE
    }
}
