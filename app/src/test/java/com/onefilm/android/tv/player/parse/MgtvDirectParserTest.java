package com.onefilm.android.tv.player.parse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MgtvDirectParserTest {

    @Test
    public void testIsMgtvPageUrl() {
        assertTrue(MgtvDirectParser.isMgtvPageUrl("https://www.mgtv.com/b/801520/24931282.html"));
        assertTrue(MgtvDirectParser.isMgtvPageUrl("http://mgtv.com/b/801520/24931282.html?from=abc"));
        assertFalse(MgtvDirectParser.isMgtvPageUrl("https://example.com/b/801520/24931282.html"));
        assertFalse(MgtvDirectParser.isMgtvPageUrl("fakehost-mgtv.com/123"));
        assertFalse(MgtvDirectParser.isMgtvPageUrl(null));
        assertFalse(MgtvDirectParser.isMgtvPageUrl(""));
    }

    @Test
    public void testExtractVideoId() {
        assertEquals("24931282", MgtvDirectParser.extractVideoId("https://www.mgtv.com/b/801520/24931282.html"));
        assertEquals("24931282", MgtvDirectParser.extractVideoId("https://www.mgtv.com/b/801520/24931282.html?part=1"));
        assertNull(MgtvDirectParser.extractVideoId("https://www.mgtv.com/channel"));
    }
}
