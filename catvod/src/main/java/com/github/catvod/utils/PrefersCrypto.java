package com.github.catvod.utils;

import android.os.Build;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.KeyStoreSpi;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * SharedPreferences 敏感值（Cookie / 网盘 Token）透明加密封装。
 *
 * 兼容策略：
 * - 值以 {@code enc1$<iv>$<cipher>} 存储；读到旧明文时原样返回，下次写入自动升级为密文；
 * - Android Keystore 仅在 API 23+ 使用（API 21-22 与 Keystore 异常环境自动降级为原明文存储）；
 * - Keystore 异常带 60s 冷却，避免每次读取重复阻塞；绝不因加解密失败导致崩溃或清空用户登录态。
 */
public final class PrefersCrypto {

    private static final String TAG = "PrefersCrypto";
    private static final String PREFIX = "enc1$";
    private static final String KEY_ALIAS = "onefilm_pref_aes_key";
    private static final String KEYSTORE_TYPE = "AndroidKeyStore";


    private static volatile SecretKey cachedKey;
    private static volatile long keystoreRetryAfterMs = 0L;

    private PrefersCrypto() {
    }

    public static boolean isSensitiveKey(String key) {
        if (key == null) return false;
        return key.startsWith("cookie_") || key.startsWith("cloud_token_");
    }

    public static boolean isEncryptedValue(String value) {
        return value != null && value.startsWith(PREFIX) && value.length() > PREFIX.length();
    }

    public static String encryptIfNeeded(String value) {
        if (value == null || value.isEmpty() || isEncryptedValue(value)) return value;
        if (Build.VERSION.SDK_INT < 23) return value;
        try {
            SecretKey key = getOrCreateKey();
            String enc = encryptWithKey(key, value);
            return enc != null ? enc : value;
        } catch (Throwable t) {
            Log.w(TAG, "Keystore encrypt unavailable, fallback to plain: " + t.getMessage());
            keystoreRetryAfterMs = System.currentTimeMillis() + 60_000L;
            return value;
        }
    }

    public static String decryptIfNeeded(String value) {
        if (value == null || !isEncryptedValue(value)) return value;
        if (Build.VERSION.SDK_INT < 23) return "";
        try {
            SecretKey key = getOrCreateKey();
            String dec = decryptWithKey(key, value);
            if (dec != null) return dec;
        } catch (Throwable t) {
            Log.w(TAG, "Keystore decrypt failed: " + t.getMessage());
        }
        // 解不开时不把 enc1$... 密文当 Cookie 发给服务器，返回空串让上层走未登录处理
        return "";
    }

    public static String encryptWithKey(SecretKey key, String plain) {
        if (plain == null) return null;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] data = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return PREFIX + java.util.Base64.getEncoder().encodeToString(iv)
                    + "$" + java.util.Base64.getEncoder().encodeToString(data);
        } catch (Throwable t) {
            Log.w(TAG, "encrypt failed: " + t.getMessage());
            return null;
        }
    }

    public static String decryptWithKey(SecretKey key, String stored) {
        if (stored == null) return null;
        if (!isEncryptedValue(stored)) return stored;
        try {
            String body = stored.substring(PREFIX.length());
            int sep = body.indexOf('$');
            if (sep <= 0 || sep >= body.length() - 1) return null;
            byte[] iv = java.util.Base64.getDecoder().decode(body.substring(0, sep));
            byte[] data = java.util.Base64.getDecoder().decode(body.substring(sep + 1));
            if (iv == null || data == null || iv.length < 12) return null;
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        }
    }

    private static SecretKey getOrCreateKey() throws Exception {
        SecretKey existing = cachedKey;
        if (existing != null) return existing;
        synchronized (PrefersCrypto.class) {
            if (cachedKey != null) return cachedKey;
            if (System.currentTimeMillis() < keystoreRetryAfterMs) throw new IllegalStateException("Keystore cooling down");
            KeyStore ks = KeyStore.getInstance(KEYSTORE_TYPE);
            ks.load(null);
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                cachedKey = ((KeyStore.SecretKeyEntry) entry).getSecretKey();
                return cachedKey;
            }
            KeyGenerator generator = KeyGenerator.getInstance("AES", KEYSTORE_TYPE);
            generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            cachedKey = generator.generateKey();
            return cachedKey;
        }
    }
}
