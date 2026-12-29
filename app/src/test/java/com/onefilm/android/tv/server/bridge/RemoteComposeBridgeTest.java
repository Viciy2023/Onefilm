package com.onefilm.android.tv.server.bridge;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 9978 RemoteComposeBridge 纯 Java 注册/注销与结果契约测试。 */
public class RemoteComposeBridgeTest {

    @After
    public void tearDown() {
        RemoteComposeBridge.unregister();
    }

    private static RemoteComposeBridge.Handler handler(boolean subtitleOk) {
        return new RemoteComposeBridge.Handler() {
            @Override
            public RemoteComposeBridge.BridgeResult playLocalFile(String absoluteOrUriPath) {
                return absoluteOrUriPath != null && absoluteOrUriPath.startsWith("file:")
                        ? RemoteComposeBridge.BridgeResult.ok()
                        : RemoteComposeBridge.BridgeResult.error(400, "invalid uri");
            }

            @Override
            public RemoteComposeBridge.BridgeResult addLocalSubtitle(String filePath) {
                return subtitleOk ? RemoteComposeBridge.BridgeResult.ok()
                        : RemoteComposeBridge.BridgeResult.error(409, "not playing");
            }
        };
    }

    @Test
    public void registerAndSafeUnregisterTrackIdentity() {
        assertFalse(RemoteComposeBridge.isRegistered());
        RemoteComposeBridge.Handler h1 = handler(true);
        RemoteComposeBridge.Handler h2 = handler(false);
        RemoteComposeBridge.register(h1);
        assertSameHandler(h1, RemoteComposeBridge.getHandler());
        RemoteComposeBridge.unregister(h2);
        assertSameHandler(h1, RemoteComposeBridge.getHandler());
        RemoteComposeBridge.unregister(h1);
        assertFalse(RemoteComposeBridge.isRegistered());
    }

    @Test
    public void defaultOptionalMethodsAndResultsBehavePredictably() {
        RemoteComposeBridge.Handler h = handler(false);
        assertNull(h.sendDanmaku("hi"));
        assertNull(h.getPlaybackState());
        RemoteComposeBridge.BridgeResult err = h.addLocalSubtitle("/TV/a.srt");
        assertFalse(err.isOk());
        assertEquals(409, err.getHttpStatus());
        assertEquals("not playing", err.getMessage());
        assertTrue(h.playLocalFile("file:///TV/a.mp4").isOk());
        assertFalse(h.playLocalFile("/TV/a.mp4").isOk());
    }

    private static void assertSameHandler(RemoteComposeBridge.Handler expected, RemoteComposeBridge.Handler actual) {
        assertTrue("expected same handler instance", expected == actual);
    }
}
