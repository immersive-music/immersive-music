package com.immersive.rewrite;

import java.util.Arrays;

/**
 * 6.7.129：自写混响（Freeverb 结构：8 梳状 + 4 全通 + 4 抽头早期反射）。
 *
 * 参数语义参照 USS-Shenzhou/Channel（GPL-3.0）公开的 OpenAL EAXREVERB 参数与
 * RayTraceCalculator 在「无命中」时的默认取值：
 *   rt60 = 1.5s、hfGain = 0.9、earlyRefGain = 0.05、earlyRefDelay = 7ms、lateRefGain = 0.5。
 * 用到的都是公开声学关系（T60 = -3L / log10(g)、一阶低通阻尼），
 * 本文件代码为自行编写，没有复制 Channel 或其他项目的源码。
 *
 * 映射：
 *   rt60  → 每个梳状器的环路增益 g = 10^(-3*L/(rt60*rate))
 *   hfGain（高频增益）→ 反馈支路一阶低通阻尼（高频衰减更快）
 *   earlyRefDelay/Gain → 4 抽头早期反射
 *   强度（0..100%）→ 湿声混入量（线性）
 */
final class ReverbDsp {

    private static final int[] COMB_T = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
    private static final int[] AP_T = {556, 441, 341, 225};
    private static final int SPREAD = 23;
    /** 梳状器输入缩放（Freeverb 的 fixedgain）。 */
    private static final float FIXED_GAIN = 0.015f;
    /** 湿声总增益上限（对齐 Channel 的 lateRefGain 默认 0.5）。 */
    private static final float WET_SCALE = 0.5f;
    private static final float[] EARLY_TAP_GAIN = {1f, 0.72f, 0.52f, 0.34f};
    /** rt60（秒）：Channel 无命中时的默认值。 */
    private static final float RT60 = 1.5f;
    /** 阻尼：hfGain = 0.9 → 0.12。 */
    private static final float DAMP = 0.12f;
    /** 早期反射基准增益（Channel 默认 earlyRefGain = 0.05）。 */
    private static final float EARLY_GAIN = 0.05f;

    private final int mRate;
    private final int mCh;
    private final float[][][] mCombBuf = new float[2][8][];
    private final int[][] mCombPos = new int[2][8];
    private final float[][] mCombLp = new float[2][8];
    private final float[][] mCombFb = new float[2][8];
    private final float[][][] mApBuf = new float[2][4][];
    private final int[][] mApPos = new int[2][4];
    private final float[] mEarlyBuf;
    private final int[] mEarlyTap;
    private int mEarlyPos;

    private volatile float mWet = 0.5f;

    ReverbDsp(int rate, int channels, float amount) {
        mRate = Math.max(8000, rate);
        mCh = Math.max(1, Math.min(2, channels));
        final float scale = mRate / 44100f;
        for (int c = 0; c < 2; c++) {
            final int spread = (c == 1) ? SPREAD : 0;
            for (int i = 0; i < 8; i++) {
                final int len = Math.max(16, Math.round((COMB_T[i] + spread) * scale));
                mCombBuf[c][i] = new float[len];
                final double g = Math.pow(10.0, -3.0 * len / (RT60 * (double) mRate));
                mCombFb[c][i] = (float) Math.min(0.985, g);
            }
            for (int i = 0; i < 4; i++) {
                mApBuf[c][i] = new float[Math.max(8, Math.round((AP_T[i] + spread) * scale))];
            }
        }
        final int d0 = Math.max(8, Math.round(0.007f * mRate));
        mEarlyTap = new int[]{d0, Math.round(d0 * 1.31f), Math.round(d0 * 1.73f),
                Math.round(d0 * 2.13f)};
        int need = 8;
        for (int t : mEarlyTap) need = Math.max(need, t + 8);
        mEarlyBuf = new float[need];
        setAmount(amount);
    }

    /** amount：0..1。 */
    void setAmount(float amount) {
        mWet = Math.max(0f, Math.min(1f, amount));
    }

    void reset() {
        for (int c = 0; c < 2; c++) {
            for (int i = 0; i < 8; i++) {
                Arrays.fill(mCombBuf[c][i], 0f);
                mCombLp[c][i] = 0f;
                mCombPos[c][i] = 0;
            }
            for (int i = 0; i < 4; i++) {
                Arrays.fill(mApBuf[c][i], 0f);
                mApPos[c][i] = 0;
            }
        }
        Arrays.fill(mEarlyBuf, 0f);
        mEarlyPos = 0;
    }

    /** 原地处理 16-bit 小端 PCM。 */
    void process(byte[] pcm, int byteCount) {
        final int frameBytes = 2 * mCh;
        final int frames = byteCount / frameBytes;
        if (frames <= 0) return;
        final boolean stereo = mCh == 2;
        final float wet = mWet;
        if (wet <= 0.0001f) return;
        final float damp = DAMP;
        final float damp2 = 1f - damp;
        final float wetMix = WET_SCALE * wet;
        final float eg = EARLY_GAIN * wet;
        int o = 0;
        for (int f = 0; f < frames; f++, o += frameBytes) {
            final int lRaw = (short) ((pcm[o] & 0xFF) | ((pcm[o + 1] & 0xFF) << 8));
            final int rRaw = stereo
                    ? (short) ((pcm[o + 2] & 0xFF) | ((pcm[o + 3] & 0xFF) << 8)) : lRaw;
            final float l = lRaw / 32768f;
            final float r = rRaw / 32768f;

            // 早期反射
            mEarlyBuf[mEarlyPos] = (l + r) * 0.5f;
            float early = 0f;
            for (int t = 0; t < 4; t++) {
                int idx = mEarlyPos - mEarlyTap[t];
                if (idx < 0) idx += mEarlyBuf.length;
                early += mEarlyBuf[idx] * EARLY_TAP_GAIN[t];
            }
            if (++mEarlyPos >= mEarlyBuf.length) mEarlyPos = 0;
            early *= eg;

            final float x = (l + r) * 0.5f * FIXED_GAIN;
            float wetL = 0f;
            float wetR = 0f;
            for (int c = 0; c < 2; c++) {
                float sum = 0f;
                for (int i = 0; i < 8; i++) {
                    final float[] buf = mCombBuf[c][i];
                    int p = mCombPos[c][i];
                    final float outv = buf[p];
                    final float lp = outv * damp2 + mCombLp[c][i] * damp;
                    mCombLp[c][i] = lp;
                    buf[p] = x + lp * mCombFb[c][i];
                    if (++p >= buf.length) p = 0;
                    mCombPos[c][i] = p;
                    sum += outv;
                }
                for (int i = 0; i < 4; i++) {
                    final float[] buf = mApBuf[c][i];
                    int p = mApPos[c][i];
                    final float bufout = buf[p];
                    final float outv = -sum + bufout;
                    buf[p] = sum + bufout * 0.5f;
                    if (++p >= buf.length) p = 0;
                    mApPos[c][i] = p;
                    sum = outv;
                }
                if (c == 0) wetL = sum;
                else wetR = sum;
            }

            final float outL = l + wetL * wetMix + early;
            final float outR = stereo ? (r + wetR * wetMix + early) : outL;
            put(pcm, o, outL);
            if (stereo) put(pcm, o + 2, outR);
        }
    }

    private static void put(byte[] pcm, int o, float v) {
        int s = (int) (v * 32767f);
        if (s > 32767) s = 32767;
        if (s < -32768) s = -32768;
        pcm[o] = (byte) (s & 0xFF);
        pcm[o + 1] = (byte) ((s >> 8) & 0xFF);
    }
}
