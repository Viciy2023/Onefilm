package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.compose.bridge.UpdateDialogPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D07：保留强制更新默认 true 前提下的弹窗退出与忽略版本规则。 */
class UpdateDialogPolicyTest {

    @Test
    fun forcedUpdateOnlyAllowsDismissOnErrorOrInstallReady() {
        assertFalse(UpdateDialogPolicy.canDismiss(force = true, downloading = false, hasError = false, installReady = false))
        assertFalse(UpdateDialogPolicy.canDismiss(force = true, downloading = true, hasError = true, installReady = false))
        // 下载/安装失败时即使强制更新也必须允许用户退出弹窗
        assertTrue(UpdateDialogPolicy.canDismiss(force = true, downloading = false, hasError = true, installReady = false))
        // 安装包已下载并调起安装器后允许退出弹窗
        assertTrue(UpdateDialogPolicy.canDismiss(force = true, downloading = false, hasError = false, installReady = true))
    }

    @Test
    fun nonForcedUpdateDismissibleWheneverNotDownloading() {
        assertTrue(UpdateDialogPolicy.canDismiss(force = false, downloading = false, hasError = false, installReady = false))
        assertFalse(UpdateDialogPolicy.canDismiss(force = false, downloading = true, hasError = false, installReady = false))
    }

    @Test
    fun ignoredVersionOnlySkipsAutoCheckNotManualCheck() {
        assertTrue(UpdateDialogPolicy.shouldSkipIgnoredVersion(code = 82, ignoredVersion = 82, manual = false))
        assertFalse(UpdateDialogPolicy.shouldSkipIgnoredVersion(code = 82, ignoredVersion = 82, manual = true))
        assertFalse(UpdateDialogPolicy.shouldSkipIgnoredVersion(code = 83, ignoredVersion = 82, manual = false))
        assertFalse(UpdateDialogPolicy.shouldSkipIgnoredVersion(code = 0, ignoredVersion = 82, manual = false))
    }
}
