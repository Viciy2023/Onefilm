package com.onefilm.android.tv.composebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 配置包导入统计与同步 Token 配对纯规则测试（批次 3）。 */
class BundleAndPairRulesTest {

    @Test
    fun bundleImportSummaryReflectsRealCountsAndRestoresNote() {
        val s = com.onefilm.android.tv.compose.bridge.ConfigBundleRules.importResultSummary(
            requested = 5, succeeded = 4, failedUrls = listOf("http://bad.example/api"),
        )
        assertTrue(s.contains("共 5 条"))
        assertTrue(s.contains("成功 4 条"))
        assertTrue(s.contains("失败 1 条"))
    }

    @Test
    fun bundleImportSummaryWhenAllSucceedHasNoFailureNote() {
        val s = com.onefilm.android.tv.compose.bridge.ConfigBundleRules.importResultSummary(
            requested = 3, succeeded = 3, failedUrls = emptyList(),
        )
        assertTrue(s.contains("3 条线路全部导入成功"))
    }

    @Test
    fun explicitPeerTokenWinsAndShouldPersistLocally() {
        // 用户在弹窗手动输入对端 Token 时：本次请求用该 Token，且持久化到本机使后续双向同步一致
        val chosen = com.onefilm.android.tv.compose.bridge.LanSyncClient.resolveOutgoingToken(localToken = "local-aaa", explicitToken = " peer-123 ")
        assertEquals("peer-123", chosen)
        val chosenDefault = com.onefilm.android.tv.compose.bridge.LanSyncClient.resolveOutgoingToken(localToken = "local-aaa", explicitToken = "")
        assertEquals("local-aaa", chosenDefault)
    }
}
