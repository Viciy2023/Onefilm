package com.onefilm.android.tv.player.extractor;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** R2D-095：Source.fetch 在 LITE 分支抛 ExtractException 前的不支持协议识别。 */
public class SourceLiteProtocolTest {

    @Test
    public void matchesUnsupportedProtocolsCaseInsensitively() {
        assertTrue(Source.isLiteUnsupportedProtocol("magnet:?xt=urn:btih:deadbeef"));
        assertTrue(Source.isLiteUnsupportedProtocol("  MAGNET:?xt=urn:btih:deadbeef  "));
        assertTrue(Source.isLiteUnsupportedProtocol("ed2k://|file|x|1|/"));
        assertTrue(Source.isLiteUnsupportedProtocol("thunder://abc"));
        assertTrue(Source.isLiteUnsupportedProtocol("tvbus://12345"));
        assertTrue(Source.isLiteUnsupportedProtocol("smb://nas/video/a.mkv"));
    }

    @Test
    public void leavesNormalPlaybackUrlsAlone() {
        assertFalse(Source.isLiteUnsupportedProtocol(null));
        assertFalse(Source.isLiteUnsupportedProtocol(""));
        assertFalse(Source.isLiteUnsupportedProtocol("https://example.com/a.mp4"));
        assertFalse(Source.isLiteUnsupportedProtocol("http://nas/smb-video.mp4"));
        assertFalse(Source.isLiteUnsupportedProtocol("file:///sdcard/a.mp4"));
        assertFalse(Source.isLiteUnsupportedProtocol("jianpian://abc"));
    }
}
