package com.onefilm.android.tv.service;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** D04：PlaybackService 外部 MediaController 连接分级策略。 */
public class PlaybackAccessPolicyTest {

    @Test
    public void selfPackageGetsFullAccess() {
        assertEquals(PlaybackAccessPolicy.Level.FULL,
                PlaybackAccessPolicy.evaluate("com.onefilm.android.tv", "com.onefilm.android.tv", false));
        assertEquals(PlaybackAccessPolicy.Level.FULL,
                PlaybackAccessPolicy.evaluate("com.onefilm.android.tv.mobile", "com.onefilm.android.tv.mobile", true));
    }

    @Test
    public void systemUiBluetoothOrSameSignatureGetsMediaControlOnly() {
        assertEquals(PlaybackAccessPolicy.Level.TRUSTED_SYSTEM,
                PlaybackAccessPolicy.evaluate("com.android.systemui", "com.onefilm.android.tv", true));
        assertEquals(PlaybackAccessPolicy.Level.TRUSTED_SYSTEM,
                PlaybackAccessPolicy.evaluate("com.android.bluetooth", "com.onefilm.android.tv", true));
    }

    @Test
    public void untrustedThirdPartyIsRejected() {
        assertEquals(PlaybackAccessPolicy.Level.REJECT,
                PlaybackAccessPolicy.evaluate("com.evil.app", "com.onefilm.android.tv", false));
        assertEquals(PlaybackAccessPolicy.Level.REJECT,
                PlaybackAccessPolicy.evaluate(null, "com.onefilm.android.tv", false));
        assertEquals(PlaybackAccessPolicy.Level.REJECT,
                PlaybackAccessPolicy.evaluate("", "com.onefilm.android.tv", false));
    }
}
