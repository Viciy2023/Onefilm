package com.onefilm.android.tv.server.process;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ActionSecurityPolicyTest {

    @Test
    public void rejectsGetAndNonPostMethods() {
        assertFalse(ActionSecurityPolicy.isActionAllowed("GET", null, null, "192.168.1.5:9978"));
        assertFalse(ActionSecurityPolicy.isActionAllowed("HEAD", "http://192.168.1.5:9978", null, "192.168.1.5:9978"));
        assertFalse(ActionSecurityPolicy.isActionAllowed(null, null, null, "192.168.1.5:9978"));
    }

    @Test
    public void rejectsCrossOriginAndOpaqueOriginPosts() {
        assertFalse(ActionSecurityPolicy.isActionAllowed("POST", "http://evil.example", null, "192.168.1.5:9978"));
        assertFalse(ActionSecurityPolicy.isActionAllowed("POST", "null", null, "192.168.1.5:9978"));
        assertFalse(ActionSecurityPolicy.isActionAllowed("POST", "", "http://evil.example/page", "192.168.1.5:9978"));
        // 同源 IP 但端口不同同样拒绝
        assertFalse(ActionSecurityPolicy.isActionAllowed("POST", "http://192.168.1.5:8080", null, "192.168.1.5:9978"));
    }

    @Test
    public void allowsSameOriginBrowserAndLocalScriptPosts() {
        assertTrue(ActionSecurityPolicy.isActionAllowed("POST", "http://192.168.1.5:9978", null, "192.168.1.5:9978"));
        assertTrue(ActionSecurityPolicy.isActionAllowed("POST", "http://192.168.1.5:9978", "http://192.168.1.5:9978/index.html", "192.168.1.5:9978"));
        assertTrue(ActionSecurityPolicy.isActionAllowed("post", null, "http://192.168.1.5:9978/index.html", "192.168.1.5:9978"));
        assertTrue(ActionSecurityPolicy.isActionAllowed("POST", null, null, "127.0.0.1:9978"));
        assertTrue(ActionSecurityPolicy.isActionAllowed("POST", "http://[::1]:9978", null, "[::1]:9978"));
    }
}
