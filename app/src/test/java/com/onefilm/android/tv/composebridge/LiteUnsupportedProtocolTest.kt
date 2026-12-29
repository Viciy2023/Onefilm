package com.onefilm.android.tv.composebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R2D-095 LITE 不支持外部协议判定（纯字符串逻辑）与 R2D-100 收藏/历史主键格式一致性。 */
class LiteUnsupportedProtocolTest {

    @Test
    fun liteBlocksUnsupportedSchemesAndTorrent() {
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("magnet:?xt=urn:btih:abc"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("MAGNET:?xt=urn:btih:abc"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("ed2k://|file|abc|123|/"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("Thunder://QUFtdDQ="))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("tvbus://123456"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("smb://192.168.1.2/share/a.mp4"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("smb:192.168.1.2"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("file:///sdcard/movie.torrent"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("https://example.com/a.torrent?token=1"))
        assertTrue(AppExternalIntentHandler.isLiteUnsupportedUrl("content://media/external/file/1", "application/x-bittorrent"))
    }

    @Test
    fun liteKeepsSupportedLinksUntouched() {
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("http://192.168.1.10/video.mp4"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("https://example.com/live.m3u8"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("rtmp://example.com/live/stream"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("rtsp://example.com/stream"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("content://media/external/video/media/42", "video/mp4"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("file:///sdcard/movie.mp4"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("jianpian://open?url=abc"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("https://example.com/torrent-guide.html"))
        assertFalse(AppExternalIntentHandler.isLiteUnsupportedUrl("", ""))
    }

    @Test
    fun primaryKeysMatchSaveFormat() {
        // 必须与 Keep.save(cid) / AppPlaybackHistoryStore.fullKey 的 siteKey@@@vodId@@@cid 格式一致
        assertEquals("site1@@@vodA@@@7", AppFavoriteStore.buildKeepFullKey("site1", "vodA", 7))
        assertEquals("site1@@@vodA@@@7", AppPlaybackHistoryStore.buildHistoryFullKey("site1", "vodA", 7))
        assertEquals("dm@@@1@@@0", AppFavoriteStore.buildKeepFullKey("dm", "1", 0))
    }
}
