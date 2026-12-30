package androidx.media3.mpvplayer.audio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MpvAudioFilterTest {

    @Test
    public void equalizerUsesExactHzNotScaledKhz() {
        MpvAudioFilter chain = new MpvAudioFilter.Builder()
                .addEqualizer("eq0", 32.0, 6.0)
                .addEqualizer("eq9", 16000.0, -3.0)
                .build();
        String s = chain.toMpvFilterChain();
        assertTrue(s, s.contains("equalizer=f=32:"));
        assertTrue(s, s.contains("equalizer=f=16000:"));
        assertFalse(s, s.contains("f=32000"));
        assertFalse(s, s.contains("f=16000000"));
    }

    @Test
    public void volumeNeverProducesZeroMute() {
        MpvAudioFilter chain = new MpvAudioFilter.Builder()
                .addVolume("zero", 0.0)
                .addVolume("neg", -0.5)
                .addVolume("neutral", 1.0)
                .build();
        assertEquals("", chain.toMpvFilterChain());
        MpvAudioFilter chain2 = new MpvAudioFilter.Builder().addVolume("headroom", 0.5).build();
        assertEquals("lavfi=[volume=0.5000]", chain2.toMpvFilterChain());
    }

    @Test
    public void matricesComposeDimensionsAndProducePan() {
        // 先中置增益（6x6），再声道立体声折叠（2x6），最后平衡（2x2）
        float[][] center = AudioChannelMix.createFrontCenterGainMix(6, 1.5f);
        float[][] stereo = AudioChannelMix.createStereoMix(6, false);
        float[][] balance = AudioChannelMix.createFrontBalanceMix(2, 0.5f);
        assertEquals(6, center.length);
        assertEquals(1.5f, center[2][2], 0.0001f);
        assertEquals(1.0f, center[0][0], 0.0001f);

        float[][] step1 = AudioChannelMix.compose(AudioChannelMix.createFrontCenterGainMix(6, 1.0f), stereo);
        assertEquals(2, step1.length);
        assertEquals(6, step1[0].length);

        float[][] step2 = AudioChannelMix.compose(step1, balance);
        assertEquals(2, step2.length);
        assertEquals(6, step2[0].length);
        String pan = MpvAudioFilter.Builder.buildPanExpression(step2);
        assertNotNull(pan);
        assertTrue(pan, pan.startsWith("pan=stereo|"));
    }

    @Test
    public void monoAndReverseMatricesAreNonIdentity() {
        float[][] mono = AudioChannelMix.createMonoMix(2);
        assertEquals(1, mono.length);
        assertEquals(0.5f, mono[0][0], 0.0001f);
        assertEquals("pan=mono|c0=0.500*c0+0.500*c1", MpvAudioFilter.Builder.buildPanExpression(mono));

        float[][] reverse = AudioChannelMix.createStereoMix(2, true);
        String pan = MpvAudioFilter.Builder.buildPanExpression(reverse);
        assertEquals("pan=stereo|c0=1.000*c1|c1=1.000*c0", pan);

        assertEquals(null, MpvAudioFilter.Builder.buildPanExpression(AudioChannelMix.compose(new float[][]{{1f, 0f}, {0f, 1f}}, new float[][]{{1f, 0f}, {0f, 1f}})));
    }
}
