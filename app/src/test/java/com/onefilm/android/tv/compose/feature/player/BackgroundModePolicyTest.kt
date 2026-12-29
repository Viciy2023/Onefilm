package com.onefilm.android.tv.compose.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundModePolicyTest {

    @Test
    fun modeZeroPauses() {
        assertEquals(BackgroundModePolicy.LeaveAction.PAUSE, BackgroundModePolicy.onUserLeave(0, true))
        assertEquals(BackgroundModePolicy.LeaveAction.PAUSE, BackgroundModePolicy.onUserLeave(0, false))
    }

    @Test
    fun modeOneKeepsBackgroundRegardlessOfPip() {
        assertEquals(BackgroundModePolicy.LeaveAction.KEEP_BACKGROUND, BackgroundModePolicy.onUserLeave(1, true))
        assertEquals(BackgroundModePolicy.LeaveAction.KEEP_BACKGROUND, BackgroundModePolicy.onUserLeave(1, false))
    }

    @Test
    fun modeTwoUsesPipOnlyWhenSupported() {
        assertEquals(BackgroundModePolicy.LeaveAction.ENTER_PIP, BackgroundModePolicy.onUserLeave(2, true))
        assertEquals(BackgroundModePolicy.LeaveAction.KEEP_BACKGROUND, BackgroundModePolicy.onUserLeave(2, false))
    }

    @Test
    fun unknownModeDefaultsToPause() {
        assertEquals(BackgroundModePolicy.LeaveAction.PAUSE, BackgroundModePolicy.onUserLeave(-1, true))
        assertEquals(BackgroundModePolicy.LeaveAction.PAUSE, BackgroundModePolicy.onUserLeave(99, true))
    }
}
