package com.onefilm.android.tv.ui.activity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** D04：WebLoginActivity 的 tv-spider 指令与 Cookie 保存域名校验。 */
public class WebLoginSecurityTest {

    @Test
    public void closeCommandOnlyMatchesExactCommand() {
        assertTrue(WebLoginSecurity.isCloseCommand("close", null));
        assertTrue(WebLoginSecurity.isCloseCommand(null, "/close"));
        // 拒绝原来 contains("close") 造成的误触发（例如页面内带 close 子串的跳转路径）
        assertFalse(WebLoginSecurity.isCloseCommand(null, "/closeDialog"));
        assertFalse(WebLoginSecurity.isCloseCommand(null, "/api/close_account"));
        assertFalse(WebLoginSecurity.isCloseCommand("login", "/page"));
        assertFalse(WebLoginSecurity.isCloseCommand(null, null));
    }

    @Test
    public void cookieSaveDomainMustMatchTargetCookieDomains() {
        java.util.List<String> allowed = Collections.singletonList("https://pan.quark.cn/list");
        assertTrue(WebLoginSecurity.isUrlUnderAllowedDomains("https://pan.quark.cn/s/abc", allowed));
        assertTrue(WebLoginSecurity.isUrlUnderAllowedDomains("https://m.pan.quark.cn/s/abc", allowed));
        // 兄弟子域属于 options.cookieUrls() 各自循环收集的职责，不属于当前页 URL 的严格子域补充范围
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains("https://drive-pc.quark.cn/d/1", allowed));
        // 登录过程中跳到的无关第三方域、伪造后缀域不得写入 CookieStore
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains("https://evil-quark.cn/steal", allowed));
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains("https://quark.cn.evil.com/x", allowed));
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains("about:blank", allowed));
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains(null, allowed));

        java.util.List<String> multi = Arrays.asList("https://www.aliyundrive.com/", "https://passport.aliyun.com/");
        assertTrue(WebLoginSecurity.isUrlUnderAllowedDomains("https://passport.aliyun.com/login.htm", multi));
        assertFalse(WebLoginSecurity.isUrlUnderAllowedDomains("https://www.google.com/", multi));
    }
}
