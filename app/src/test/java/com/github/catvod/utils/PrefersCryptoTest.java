package com.github.catvod.utils;

import org.junit.Test;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** D05：Android Cookie/Token 透明加密存储格式与双兼容迁移测试。 */
public class PrefersCryptoTest {

    @Test
    public void onlyCookieAndCloudTokenKeysAreSensitive() {
        assertTrue(PrefersCrypto.isSensitiveKey("cookie_pan.quark.cn"));
        assertTrue(PrefersCrypto.isSensitiveKey("cloud_token_pan.aliyundrive.com"));
        assertFalse(PrefersCrypto.isSensitiveKey("config_url"));
        assertFalse(PrefersCrypto.isSensitiveKey("epg"));
        assertFalse(PrefersCrypto.isSensitiveKey(null));
    }

    @Test
    public void encryptedFormatRoundTripsAndUsesRandomIv() throws Exception {
        byte[] rawKey = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        SecretKey key = new SecretKeySpec(rawKey, "AES");

        String cipher1 = PrefersCrypto.encryptWithKey(key, "cookie-value=abc; token=xyz");
        String cipher2 = PrefersCrypto.encryptWithKey(key, "cookie-value=abc; token=xyz");
        assertTrue(PrefersCrypto.isEncryptedValue(cipher1));
        assertNotEquals(cipher1, cipher2); // GCM IV 随机，不能产生确定性密文

        assertEquals("cookie-value=abc; token=xyz", PrefersCrypto.decryptWithKey(key, cipher1));
        // 非加密旧明文原样返回（双兼容迁移）
        assertEquals("plain-cookie", PrefersCrypto.decryptWithKey(key, "plain-cookie"));
        assertEquals("", PrefersCrypto.decryptWithKey(key, ""));
        assertNull(PrefersCrypto.decryptWithKey(key, null));
    }

    @Test
    public void wrongKeyReturnsNullInsteadOfThrowing() throws Exception {
        SecretKey k1 = new SecretKeySpec("0123456789abcdef".getBytes(StandardCharsets.UTF_8), "AES");
        SecretKey k2 = new SecretKeySpec("fedcba9876543210".getBytes(StandardCharsets.UTF_8), "AES");
        String cipher = PrefersCrypto.encryptWithKey(k1, "secret");
        assertNull(PrefersCrypto.decryptWithKey(k2, cipher));
    }
}
