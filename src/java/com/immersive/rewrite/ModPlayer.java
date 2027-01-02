package com.immersive.rewrite;

import android.content.Context;
import android.media.MediaDataSource;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.util.Map;

/**
 * 6.7.129：播放器门面。Backend 里原来的 MediaPlayer 调用全部改成走这里，调用面一致。
 *
 *   - 混响关（默认，prefs ui_reverb=false）：内部就是系统 MediaPlayer，行为与之前完全一致。
 *   - 混响开：内部是自写内核 PcmPlayer（MediaExtractor + MediaCodec + AudioTrack），
 *     混响在 PCM 上叠加（ReverbDsp）。
 *
 * 引擎在构造时决定（同一个对象不中途换引擎）；设置里切换开关时 Backend 会重开当前曲目。
 */
public final class ModPlayer {

    public interface OnPreparedListener { void onPrepared(ModPlayer p); }
    public interface OnCompletionListener { void onCompletion(ModPlayer p); }
    public interface OnErrorListener { boolean onError(ModPlayer p, int what, int extra); }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile boolean sReverbOn = false;
    private static volatile int sReverbAmt = 50;

    /** 由 Backend 在读完设置 / 切换开关时调用。 */
    public static void setReverb(boolean on, int amt) {
        sReverbOn = on;
        sReverbAmt = Math.max(0, Math.min(100, amt));
    }

    public static boolean reverbOn() { return sReverbOn; }

    public static int reverbAmount() { return sReverbAmt; }

    public static void setReverbAmount(int amt) {
        sReverbAmt = Math.max(0, Math.min(100, amt));
    }

    private final boolean mPcm;
    private MediaPlayer mMp;
    private PcmPlayer mPc;
    private OnPreparedListener mOnPrepared;
    private OnCompletionListener mOnCompletion;
    private OnErrorListener mOnError;

    public ModPlayer() {
        mPcm = sReverbOn;
        if (mPcm) {
            mPc = new PcmPlayer(new PcmPlayer.Callbacks() {
                @Override public void onPrepared(PcmPlayer p) {
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (mOnPrepared != null) mOnPrepared.onPrepared(ModPlayer.this);
                        }
                    });
                }

                @Override public void onCompletion(PcmPlayer p) {
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (mOnCompletion != null) mOnCompletion.onCompletion(ModPlayer.this);
                        }
                    });
                }

                @Override public boolean onError(PcmPlayer p, final int what, final int extra) {
                    MAIN.post(new Runnable() {
                        @Override public void run() {
                            if (mOnError != null) mOnError.onError(ModPlayer.this, what, extra);
                        }
                    });
                    return true;
                }
            });
        } else {
            mMp = new MediaPlayer();
        }
    }

    public void setAudioStreamType(int type) {
        if (!mPcm) mMp.setAudioStreamType(type);
    }

    public void setDataSource(String path) throws IOException {
        if (mPcm) mPc.setDataSource(path);
        else mMp.setDataSource(path);
    }

    public void setDataSource(MediaDataSource src) throws IOException {
        if (mPcm) mPc.setDataSource(src);
        else mMp.setDataSource(src);
    }

    public void setDataSource(Context ctx, Uri uri) throws IOException {
        if (mPcm) mPc.setDataSource(ctx, uri);
        else mMp.setDataSource(ctx, uri);
    }

    public void setDataSource(Context ctx, Uri uri, Map<String, String> headers)
            throws IOException {
        if (mPcm) mPc.setDataSource(ctx, uri, headers);
        else mMp.setDataSource(ctx, uri, headers);
    }

    public void setOnPreparedListener(final OnPreparedListener l) {
        mOnPrepared = l;
        if (!mPcm) {
            mMp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    if (l != null) l.onPrepared(ModPlayer.this);
                }
            });
        }
    }

    public void setOnCompletionListener(final OnCompletionListener l) {
        mOnCompletion = l;
        if (!mPcm) {
            mMp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer mp) {
                    if (l != null) l.onCompletion(ModPlayer.this);
                }
            });
        }
    }

    public void setOnErrorListener(final OnErrorListener l) {
        mOnError = l;
        if (!mPcm) {
            mMp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    return l != null && l.onError(ModPlayer.this, what, extra);
                }
            });
        }
    }

    public void prepareAsync() {
        if (mPcm) mPc.prepareAsync();
        else mMp.prepareAsync();
    }

    public void start() {
        if (mPcm) mPc.start();
        else mMp.start();
    }

    public void pause() {
        if (mPcm) mPc.pause();
        else mMp.pause();
    }

    public void seekTo(int ms) {
        if (mPcm) mPc.seekTo(ms);
        else mMp.seekTo(ms);
    }

    public int getCurrentPosition() {
        return mPcm ? mPc.getCurrentPosition() : mMp.getCurrentPosition();
    }

    public int getDuration() {
        return mPcm ? mPc.getDuration() : mMp.getDuration();
    }

    public void setVolume(float left, float right) {
        if (mPcm) mPc.setVolume(left, right);
        else mMp.setVolume(left, right);
    }

    /** 拖动「混响强度」滑块时实时生效（只有自写内核才有意义）。 */
    public void setReverbAmountLive(int pct) {
        if (mPcm) mPc.setReverbAmount(pct);
    }

    public void release() {
        if (mPcm) {
            try { mPc.release(); } catch (Throwable ignored) {}
        } else {
            try { mMp.release(); } catch (Throwable ignored) {}
        }
    }

    public boolean isPlaying() {
        if (mPcm) return mPc.isPlaying();
        try { return mMp.isPlaying(); } catch (Throwable t) { return false; }
    }
}
