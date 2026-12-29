package com.onefilm.android.tv.sync

import com.onefilm.android.tv.compose.bridge.ConfigBundleRules
import com.onefilm.android.tv.compose.bridge.ConfigBundleV1
import com.onefilm.android.tv.compose.bridge.DiagSanitizer
import com.onefilm.android.tv.compose.bridge.LanSyncMerger
import com.onefilm.android.tv.compose.bridge.SyncFavItem
import com.onefilm.android.tv.compose.bridge.SyncHistItem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanSyncContractTest {

    @Test
    fun mergeUsesStableBizKeyWithoutRoomCidAndLastWriteWins() {
        val local = listOf(
            SyncFavItem(key = "siteA", id = "1001", title = "旧标题", updatedAt = 100L),
        )
        val remote = listOf(
            SyncFavItem(key = "siteA", id = "1001", title = "新标题", updatedAt = 200L),
            SyncFavItem(key = "siteB", id = "2002", title = "另一台新增", updatedAt = 150L),
        )
        val merged = LanSyncMerger.mergeFavorites(local, remote)
        assertEquals(2, merged.size)
        val updated = merged.first { it.bizKey == LanSyncMerger.bizKey("siteA", "1001") }
        assertEquals("新标题", updated.title)
        assertTrue(merged.any { it.key == "siteB" })
    }

    @Test
    fun tombstonePreventsResurrectionOnEqualOrOlderTimestamp() {
        val tombstone = SyncHistItem(key = "siteA", id = "1001", updatedAt = 500L, deleted = true)
        val staleAlive = SyncHistItem(key = "siteA", id = "1001", updatedAt = 300L, deleted = false)
        val merged = LanSyncMerger.mergeHistory(listOf(tombstone), listOf(staleAlive))
        assertEquals(1, merged.size)
        assertTrue(merged.first().deleted)

        val equalMerge = LanSyncMerger.mergeHistory(listOf(tombstone), listOf(staleAlive.copy(updatedAt = 500L)))
        assertTrue(equalMerge.first().deleted)
    }

    @Test
    fun configBundleContainsNoSecretsAndParsesBack() {
        val json = """
            {"version":1,"vodLines":[{"name":"主源","url":"https://v.example.com/api.php?token=keep"}],"liveLines":[],"danmakuApi":"https://d.example.com","epgUrl":""}
        """.trimIndent()
        val parsed = ConfigBundleRules.parse(json)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.vodLines.size)
        assertEquals("v.example.com", ConfigBundleRules.domainOf(parsed.vodLines[0].url))
        val lines = ConfigBundleRules.summaryLineDomains(parsed)
        assertTrue(lines.any { it.contains("v.example.com") })
        assertFalse(ConfigBundleV1::class.java.declaredFields.any { it.name.lowercase().contains("cookie") || it.name.lowercase().contains("password") })
    }

    @Test
    fun sanitizerMasksSensitiveQueryValues() {
        val url = "https://example.com/play?token=abc123&id=42&Sign=XYZ#frag"
        val out = DiagSanitizer.redactUrlQuerySecrets(url)
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("XYZ"))
        assertTrue(out.contains("token=***"))
        assertTrue(out.contains("Sign=***"))
        assertTrue(out.contains("id=42"))
        assertTrue(out.endsWith("#frag"))
        assertEquals("plain-url", DiagSanitizer.redactUrlQuerySecrets("plain-url"))
    }

    @Test
    fun configBundleStripRemovesSensitivePairsAndUserInfo() {
        val raw = "https://user:pass@api.example.com/play?token=secret&page=2&key=abc"
        val clean = ConfigBundleRules.stripSensitiveQueryParams(raw)
        assertFalse(clean.contains("secret"))
        assertFalse(clean.contains("user:pass"))
        assertTrue(clean.contains("page=2"))
        assertEquals("https://api.example.com/play?page=2", clean)
        assertEquals("https://api.example.com/play", ConfigBundleRules.stripSensitiveQueryParams("https://api.example.com/play?token=abc"))
    }
}
