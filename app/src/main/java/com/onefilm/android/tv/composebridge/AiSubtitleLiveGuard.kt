package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.player.PlayerManager
import com.onefilm.android.tv.setting.DecodeSetting
import com.onefilm.android.tv.setting.PlayerSetting

/**
 * 直播开启 AI 字幕前的环境检查。
 *
 * <p>AI 字幕依赖 Exo 的 `AudioProcessor` 抽头，两条路径会拿不到 PCM：
 * <ul>
 *   <li>MPV 引擎：音频由 libmpv 输出，不经过 AudioSink；</li>
 *   <li>隧道模式：音频绕过 AudioSink 的 AudioProcessor 链。</li>
 * </ul>
 *
 * <p>这里直接把环境切到可用状态（Exo + 关隧道），返回需要提示用户的文案。
 * 不做静默失效：调用方必须把返回值展示出来。
 */
object AiSubtitleLiveGuard {

    /** 返回提示文案；空串表示无需改动。 */
    @JvmStatic
    fun ensurePcmAvailable(manager: PlayerManager?): String {
        val messages = ArrayList<String>(2)
        // 内置 MPV 自带音频 PCM 旁路可直接喂识别模型；仅当 PCM 抽头不可用（如旧设备/未内置）才回退 Exo
        val mpvPcmAvailable = runCatching {
            com.onefilm.android.tv.player.mpv.MpvUtil.isPcmCaptureSupported()
        }.getOrDefault(false)
        if (PlayerSetting.isMpv() && !mpvPcmAvailable) {
            PlayerSetting.putEngine(PlayerSetting.ENGINE_EXO)
            manager?.setEngine(PlayerSetting.ENGINE_EXO)
            messages.add("当前 MPV 音频抽头不可用，已自动切换 Exo 引擎以支持 AI 字幕")
        }
        if (DecodeSetting.isTunnelingEnabled()) {
            DecodeSetting.putTunnel(false)
            messages.add("已关闭隧道模式以支持 AI 字幕")
        }
        return messages.joinToString("；")
    }
}
