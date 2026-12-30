package androidx.media3.mpvplayer.audio;

/**
 * OneFilm: 声道混合矩阵工具。
 *
 * <p>矩阵约定：行 = 输出声道，列 = 输入声道（FFmpeg/mpv 标准顺序 FL,FR,FC,LFE,...）。
 * {@link #compose(float[][], float[][])} 表示先执行已有链路 chain、再执行新滤镜 next，
 * 返回矩阵乘积 next × chain（列数不匹配时安全回退为原链路）。
 *
 * <p>注：仅矩阵工厂与 compose 被 MPV 音效链使用；mixMono 等数组函数保持原有语义供 Exo 音频处理器使用。
 */
public final class AudioChannelMix {

    private AudioChannelMix() {
    }

    public static float mixMono(float[] samples) {
        if (samples == null || samples.length == 0) return 0f;
        float sum = 0f;
        for (float s : samples) sum += s;
        return sum / samples.length;
    }

    public static float mixStereoLeft(float[] samples) {
        return mixMono(samples);
    }

    public static float mixStereoRight(float[] samples) {
        return mixMono(samples);
    }

    /** 提升中置声道（索引 2 = FC）增益，其余声道保持 1.0 的 N×N 矩阵。 */
    public static float[][] createFrontCenterGainMix(int channelCount, float gain) {
        float[][] m = identity(channelCount);
        if (channelCount > 2) {
            m[2][2] = gain;
        }
        return m;
    }

    /**
     * 声道模式为 STEREO / REVERSE：多声道折叠为双声道输出（2×N 矩阵），REVERSE 时左右互换。
     * 左声道收 FL/FC 及左环绕分量，右声道收 FR/FC 及右环绕分量，归一化防过载。
     */
    public static float[][] createStereoMix(int channelCount, boolean reverse) {
        int n = Math.max(2, channelCount);
        float[][] m = new float[2][n];
        // 左/右声道归属权重
        float[] leftW = new float[n];
        float[] rightW = new float[n];
        leftW[0] = 1f;
        rightW[1] = 1f;
        if (n > 2) {
            // FC (index 2) 中心声道均分进左右；LFE (index 3) 不分以保低音干净；环绕/后环绕按奇偶归左右
            leftW[2] = 0.707f;
            rightW[2] = 0.707f;
            for (int i = 4; i < n; i++) {
                if ((i & 1) == 0) leftW[i] = 0.707f;
                else rightW[i] = 0.707f;
            }
        }
        float leftNorm = norm(leftW);
        float rightNorm = norm(rightW);
        for (int i = 0; i < n; i++) {
            float l = leftW[i] / leftNorm;
            float r = rightW[i] / rightNorm;
            if (reverse) {
                m[0][i] = r;
                m[1][i] = l;
            } else {
                m[0][i] = l;
                m[1][i] = r;
            }
        }
        return m;
    }

    /** 单声道模式：全部输入声道平均混成 1 路单声道（1×N 矩阵，FFmpeg 输出布局 mono）。 */
    public static float[][] createMonoMix(int channelCount) {
        int n = Math.max(1, channelCount);
        float[][] m = new float[1][n];
        float w = 1f / n;
        for (int i = 0; i < n; i++) m[0][i] = w;
        return m;
    }

    /** 左右平衡：正数衰减左声道右移声像，负数衰减右声道左移声像；N×N 矩阵保持原输出声道布局。 */
    public static float[][] createFrontBalanceMix(int channelCount, float balance) {
        int n = Math.max(1, channelCount);
        float[][] m = identity(n);
        float b = Math.max(-1f, Math.min(1f, balance));
        float leftGain = b > 0f ? 1f - b : 1f;
        float rightGain = b < 0f ? 1f + b : 1f;
        if (n >= 2) {
            m[0][0] = leftGain;
            m[1][1] = rightGain;
        }
        return m;
    }

    /** 计算复合变换：先应用已有链路 chain，再应用 next（即矩阵乘法 next × chain）。 */
    public static float[][] compose(float[][] chain, float[][] next) {
        if (chain == null || chain.length == 0 || next == null || next.length == 0) return chain != null ? chain : new float[0][0];
        int chainRows = chain.length;
        int chainCols = chain[0].length;
        int nextRows = next.length;
        int nextCols = next[0].length;
        // 允许 next 输出维度与 chain 输入对齐（nextCols == chainRows）
        if (nextCols != chainRows) return chain;
        float[][] out = new float[nextRows][chainCols];
        for (int r = 0; r < nextRows; r++) {
            for (int c = 0; c < chainCols; c++) {
                float sum = 0f;
                for (int k = 0; k < chainRows; k++) {
                    sum += next[r][k] * chain[k][c];
                }
                out[r][c] = sum;
            }
        }
        return out;
    }

    private static float norm(float[] w) {
        float s = 0f;
        for (float v : w) s += v * v;
        return s <= 0f ? 1f : (float) Math.sqrt(s);
    }

    private static float[][] identity(int channelCount) {
        if (channelCount <= 0) return new float[0][0];
        float[][] m = new float[channelCount][channelCount];
        for (int i = 0; i < channelCount; i++) m[i][i] = 1f;
        return m;
    }
}
