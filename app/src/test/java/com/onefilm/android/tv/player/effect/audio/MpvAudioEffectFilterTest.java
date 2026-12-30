package com.onefilm.android.tv.player.effect.audio;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.media3.mpvplayer.audio.MpvAudioFilter;

import org.junit.Test;

public class MpvAudioEffectFilterTest {

    private AudioEffectConfig config(short[] levels, int boost, int preamp, int channelMode, int balance) {
        return new AudioEffectConfig(levels, 0, boost, preamp, false, 0, balance, channelMode);
    }

    @Test
    public void enablingEqNeverMutesAudio() {
        short[] levels = new short[]{600, 300, 0, 0, 0, 0, 0, 0, 0, 0}; // +6dB @32Hz, +3dB @64Hz
        MpvAudioFilter chain = MpvAudioEffectFilter.create(config(levels, 0, 0, AudioChannelMode.AUTO, 0), 2);
        String s = chain.toMpvFilterChain();
        assertFalse("must never mute with volume=0: " + s, s.contains("volume=0.0000"));
        assertTrue(s, s.contains("equalizer=f=32:"));
        assertFalse(s, s.contains("f=32000"));
    }

    @Test
    public void headroomUsesLinearGainAboveZero() {
        short[] levels = new short[]{600, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        // 开启 bands 且 preamp=0 时有效 preamp = -maxLevel = -600 centi-dB => 线性增益约 0.5
        MpvAudioFilter chain = MpvAudioEffectFilter.create(config(levels, 0, 0, AudioChannelMode.AUTO, 0), 2);
        String s = chain.toMpvFilterChain();
        assertFalse(s, s.contains("volume=0.0000"));
        assertTrue("expected headroom volume ~0.5: " + s, s.contains("volume=0.50"));
    }

    @Test
    public void channelModesEmitRealPanFilters() {
        short[] levels = new short[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        // 仅声道模式变化时 config.hasEffect() 依赖配置项，用非零 EQ 触发 hasBands 同时验证共存不静音
        short[] eqWithMono = new short[]{200, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        MpvAudioFilter monoChain = MpvAudioEffectFilter.create(config(eqWithMono, 0, 0, AudioChannelMode.MONO, 0), 2);
        String mono = monoChain.toMpvFilterChain();
        assertTrue(mono, mono.contains("pan=mono|"));
        assertFalse(mono, mono.contains("volume=0.0000"));

        MpvAudioFilter reverseChain = MpvAudioEffectFilter.create(config(eqWithMono, 0, 0, AudioChannelMode.REVERSE, 0), 2);
        String rev = reverseChain.toMpvFilterChain();
        assertTrue(rev, rev.contains("pan=stereo|c0=1.000*c1|c1=1.000*c0"));

        MpvAudioFilter balanceChain = MpvAudioEffectFilter.create(config(eqWithMono, 0, 0, AudioChannelMode.AUTO, 50), 2);
        String bal = balanceChain.toMpvFilterChain();
        assertTrue(bal, bal.contains("pan=stereo|") && bal.contains("0.500*c0"));
    }
}
