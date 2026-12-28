package com.onefilm.android.tv.service;

/**
 * PlaybackService 外部 MediaController 访问分级：
 * - FULL：自家包名（完整媒体库与自定义命令）；
 * - TRUSTED_SYSTEM：系统核心/蓝牙 UID（uid < 10000）或同签名应用（仅媒体控制命令，禁止注入任意外部 URI）；
 * - REJECT：未知第三方 App（拒绝连接，防止外部控制播放、读取媒体库或干扰队列）。
 */
public final class PlaybackAccessPolicy {

    public enum Level { FULL, TRUSTED_SYSTEM, REJECT }

    private PlaybackAccessPolicy() {
    }

    public static Level evaluate(String controllerPackage, String hostPackage, boolean isTrustedSystemOrSameSig) {
        if (controllerPackage == null || controllerPackage.isEmpty() || hostPackage == null) return Level.REJECT;
        if (controllerPackage.equals(hostPackage)) return Level.FULL;
        return isTrustedSystemOrSameSig ? Level.TRUSTED_SYSTEM : Level.REJECT;
    }
}
