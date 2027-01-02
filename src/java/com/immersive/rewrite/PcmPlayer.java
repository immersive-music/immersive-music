package com.immersive.rewrite;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaDataSource;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * 6.7.129：自写播放内核 —— MediaExtractor（解容器）+ MediaCodec（解音频）+ AudioTrack（出声）。
 *
 * 为什么要有它：系统 MediaPlayer 不吐 PCM，路线 A 的 EnvironmentalReverb 实测无效，
 * 想在音乐上加混响只能自己把解码链抓在手里（Channel 那套参数映射也要有 PCM 才能算）。
 *
 * 数据源三种（与 Backend 原来的三处 setDataSource 一一对应）：
 *   - 本地路径（含 YouTube/Spotify 的本地缓存 .m4a）
 *   - MediaDataSource（YouTube/Spotify 流式用的 YtStreamSource）
 *   - Context + Uri（domestic 音源的 http(s) 直链 + 请求头；content:// 本地 SAF）
 */
final class PcmPlayer {

    interface Callbacks {
        void onPrepared(PcmPlayer p);
        void onCompletion(PcmPlayer p);
        boolean onError(PcmPlayer p, int what, int extra);
    }

    private final Callbacks mCb;

    private String mPath;
    private MediaDataSource mDs;
    private Context mCtx;
    private Uri mUri;
    private Map<String, String> mHeaders;

    private MediaExtractor mEx;
    private MediaCodec mCodec;
    private AudioTrack mTrack;
    private ReverbDsp mDsp;

    private Thread mThread;
    private final Object mWait = new Object();

    private volatile boolean mRunning = true;
    private volatile boolean mReleased = false;
    private volatile boolean mPaused = true;
    private volatile boolean mPrepared = false;
    private volatile boolean mEnded = false;
    private volatile int mSeekMs = -1;

    private volatile int mDurMs = 0;
    private volatile long mBaseMs = 0;
    private volatile long mHeadBase = 0;
    private volatile long mFramesWritten = 0;
    private volatile int mRate = 44100;
    private volatile int mCh = 2;
    private volatile float mVol = 1f;

    private boolean mInputDone;
    private boolean mOutputDone;
    private byte[] mPcm = new byte[64 * 1024];
    private final MediaCodec.BufferInfo mInfo = new MediaCodec.BufferInfo();

    PcmPlayer(Callbacks cb) {
        mCb = cb;
    }

    void setDataSource(String path) {
        mPath = path;
    }

    void setDataSource(MediaDataSource ds) {
        mDs = ds;
    }

    void setDataSource(Context ctx, Uri uri) {
        mCtx = ctx;
        mUri = uri;
    }

    void setDataSource(Context ctx, Uri uri, Map<String, String> headers) {
        mCtx = ctx;
        mUri = uri;
        mHeaders = headers;
    }

    void setVolume(float l, float r) {
        mVol = Math.max(0f, Math.min(1f, (l + r) * 0.5f));
        final AudioTrack t = mTrack;
        if (t != null) {
            try { t.setVolume(mVol); } catch (Throwable ignored) {}
        }
    }

    void setReverbAmount(int pct) {
        final ReverbDsp d = mDsp;
        if (d != null) d.setAmount(Math.max(0, Math.min(100, pct)) / 100f);
    }

    void prepareAsync() {
        if (mThread != null) return;
        mThread = new Thread(new Runnable() {
            @Override public void run() { loop(); }
        }, "modpcm");
        mThread.start();
    }

    void start() {
        mPaused = false;
        synchronized (mWait) { mWait.notifyAll(); }
        final AudioTrack t = mTrack;
        if (t != null && mPrepared) {
            try { t.play(); } catch (Throwable ignored) {}
        }
    }

    void pause() {
        mPaused = true;
        final AudioTrack t = mTrack;
        if (t != null) {
            try { t.pause(); } catch (Throwable ignored) {}
        }
    }

    void seekTo(int ms) {
        mSeekMs = Math.max(0, ms);
        mEnded = false;
        synchronized (mWait) { mWait.notifyAll(); }
    }

    int getDuration() {
        return mDurMs;
    }

    boolean isPlaying() {
        return mPrepared && !mPaused && !mReleased;
    }

    int getCurrentPosition() {
        final int pending = mSeekMs;
        if (pending >= 0) return pending;
        final AudioTrack t = mTrack;
        if (t == null || !mPrepared) return (int) mBaseMs;
        long head = 0L;
        try { head = t.getPlaybackHeadPosition() & 0xFFFFFFFFL; } catch (Throwable ignored) {}
        long frames = head - mHeadBase;
        if (frames < 0) frames = 0;
        long ms = mBaseMs + frames * 1000L / Math.max(1, mRate);
        if (mDurMs > 0 && ms > mDurMs) ms = mDurMs;
        return (int) ms;
    }

    void release() {
        mReleased = true;
        mRunning = false;
        synchronized (mWait) { mWait.notifyAll(); }
        final Thread th = mThread;
        if (th != null && th != Thread.currentThread()) {
            try { th.join(900); } catch (InterruptedException ignored) {}
        }
        releaseAll();
    }

    private void loop() {
        try {
            if (!openExtractor()) {
                Backend.pcmLog("pcm openExtractor FAIL path=" + (mPath == null ? "" : mPath)
                        + " ds=" + (mDs != null) + " uri=" + (mUri == null ? "" : mUri));
                error(100, 1);
                return;
            }
            if (!openCodec()) {
                Backend.pcmLog("pcm openCodec FAIL");
                error(100, 2);
                return;
            }
            if (!openTrack(mRate, mCh)) {
                Backend.pcmLog("pcm openTrack FAIL rate=" + mRate + " ch=" + mCh);
                error(100, 3);
                return;
            }
            mDsp = new ReverbDsp(mRate, mCh, ModPlayer.reverbAmount() / 100f);
            mPrepared = true;
            Backend.pcmLog("pcm ready rate=" + mRate + " ch=" + mCh + " dur=" + mDurMs
                    + " reverb=" + ModPlayer.reverbAmount());
            mCb.onPrepared(this);

            while (mRunning && !mReleased) {
                if (mPaused) {
                    synchronized (mWait) {
                        if (mPaused && mRunning && !mReleased) mWait.wait(80);
                    }
                    continue;
                }
                if (mSeekMs >= 0) {
                    doSeek();
                    continue;
                }
                if (!step()) {
                    drainAndComplete();
                    return;
                }
            }
        } catch (Throwable t) {
            Backend.pcmLog("pcm loop EX " + t);
            if (!mReleased) error(100, 5);
        } finally {
            releaseAll();
        }
    }

    /** 喂输入 + 取输出。返回 false = 解码到流尾。 */
    private boolean step() throws Exception {
        final MediaCodec codec = mCodec;
        if (!mInputDone) {
            final int inIdx = codec.dequeueInputBuffer(6000);
            if (inIdx >= 0) {
                final ByteBuffer ib = codec.getInputBuffer(inIdx);
                final int size = (ib == null) ? -1 : mEx.readSampleData(ib, 0);
                if (size < 0) {
                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    mInputDone = true;
                } else {
                    final long pts = mEx.getSampleTime();
                    codec.queueInputBuffer(inIdx, 0, size, pts < 0 ? 0 : pts, 0);
                    mEx.advance();
                }
            }
        }
        for (int k = 0; k < 6; k++) {
            final int outIdx = codec.dequeueOutputBuffer(mInfo, k == 0 ? 6000 : 0);
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break;
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                onOutFormat(codec.getOutputFormat());
                continue;
            }
            if (outIdx == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) continue;
            if (outIdx < 0) break;
            final int size = mInfo.size;
            if (size > 0) {
                final ByteBuffer ob = codec.getOutputBuffer(outIdx);
                if (ob != null) {
                    ob.position(mInfo.offset);
                    ob.limit(mInfo.offset + size);
                    writePcm(ob, size);
                }
            }
            final boolean eos = (mInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            codec.releaseOutputBuffer(outIdx, false);
            if (eos) {
                mOutputDone = true;
                return false;
            }
        }
        return true;
    }

    private void writePcm(ByteBuffer ob, int size) {
        final AudioTrack t = mTrack;
        if (t == null) return;
        byte[] buf = mPcm;
        if (buf.length < size) {
            buf = mPcm = new byte[size + 1024];
        }
        try {
            ob.get(buf, 0, size);
        } catch (Throwable e) {
            Backend.pcmLog("pcm ob.get EX " + e);
            return;
        }
        final ReverbDsp dsp = mDsp;
        if (dsp != null) {
            try { dsp.process(buf, size); } catch (Throwable e) {
                Backend.pcmLog("pcm dsp EX " + e);
            }
        }
        final int frameBytes = 2 * Math.max(1, mCh);
        int off = 0;
        while (off < size && mRunning && !mReleased) {
            int n;
            try {
                n = t.write(buf, off, size - off);
            } catch (Throwable e) {
                Backend.pcmLog("pcm write EX " + e);
                return;
            }
            if (n <= 0) {
                if (n < 0) Backend.pcmLog("pcm write ret=" + n);
                break;
            }
            off += n;
        }
        mFramesWritten += size / frameBytes;
    }

    private void doSeek() throws Exception {
        final int target = Math.max(0, mSeekMs);
        mSeekMs = -1;
        final AudioTrack t = mTrack;
        if (t != null) {
            try { t.pause(); } catch (Throwable ignored) {}
            try { t.flush(); } catch (Throwable ignored) {}
        }
        try { mCodec.flush(); } catch (Throwable ignored) {}
        try { mCodec.start(); } catch (Throwable ignored) {}
        mEx.seekTo(target * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
        mInputDone = false;
        mOutputDone = false;
        if (mDsp != null) mDsp.reset();
        mBaseMs = target;
        mFramesWritten = 0;
        mHeadBase = (t != null) ? (t.getPlaybackHeadPosition() & 0xFFFFFFFFL) : 0;
        if (t != null && !mPaused) {
            try { t.play(); } catch (Throwable ignored) {}
        }
        Backend.pcmLog("pcm seek -> " + target + "ms");
    }

    private void drainAndComplete() throws Exception {
        final AudioTrack t = mTrack;
        if (t != null) {
            final long deadline = System.currentTimeMillis() + 5000L;
            while (mRunning && !mReleased && System.currentTimeMillis() < deadline) {
                long head = 0L;
                try { head = t.getPlaybackHeadPosition() & 0xFFFFFFFFL; } catch (Throwable ignored) {}
                if (head - mHeadBase >= mFramesWritten) break;
                Thread.sleep(20);
            }
        }
        if (mRunning && !mReleased) {
            mEnded = true;
            Backend.pcmLog("pcm eos pos=" + getCurrentPosition());
            mCb.onCompletion(this);
        }
    }

    private boolean openExtractor() {
        try {
            final MediaExtractor ex = new MediaExtractor();
            if (mDs != null) {
                ex.setDataSource(mDs);
            } else if (mPath != null && !mPath.isEmpty()) {
                ex.setDataSource(mPath);
            } else if (mCtx != null && mUri != null) {
                final Map<String, String> h = (mHeaders != null) ? mHeaders
                        : new HashMap<String, String>();
                ex.setDataSource(mCtx, mUri, h);
            } else {
                return false;
            }
            mEx = ex;
            return true;
        } catch (Throwable e) {
            Backend.pcmLog("pcm extractor EX " + e);
            return false;
        }
    }

    private boolean openCodec() {
        try {
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < mEx.getTrackCount(); i++) {
                final MediaFormat f = mEx.getTrackFormat(i);
                final String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = f;
                    break;
                }
            }
            if (track < 0 || fmt == null) return false;
            mEx.selectTrack(track);
            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                mRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            }
            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                final int c = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                if (c > 0) mCh = Math.min(2, c);
            }
            try {
                if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                    mDurMs = (int) (fmt.getLong(MediaFormat.KEY_DURATION) / 1000L);
                }
            } catch (Throwable ignored) {}
            final String mime = fmt.getString(MediaFormat.KEY_MIME);
            final MediaCodec codec = MediaCodec.createDecoderByType(mime);
            codec.configure(fmt, null, null, 0);
            codec.start();
            mCodec = codec;
            return true;
        } catch (Throwable e) {
            Backend.pcmLog("pcm codec EX " + e);
            return false;
        }
    }

    private boolean openTrack(int rate, int ch) {
        try {
            final int mask = (ch == 1) ? AudioFormat.CHANNEL_OUT_MONO
                    : AudioFormat.CHANNEL_OUT_STEREO;
            final int minBuf = AudioTrack.getMinBufferSize(rate, mask,
                    AudioFormat.ENCODING_PCM_16BIT);
            final int bufSize = Math.max(minBuf * 2, 32768);
            final AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(mask)
                            .build())
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            t.setVolume(mVol);
            mTrack = t;
            if (!mPaused) {
                try { t.play(); } catch (Throwable ignored) {}
            }
            return true;
        } catch (Throwable e) {
            Backend.pcmLog("pcm track EX " + e);
            return false;
        }
    }

    /** 解码器输出的真实采样率/声道数可能和容器头不一样（AAC 常见）：变了就重建输出轨与混响。 */
    private void onOutFormat(MediaFormat f) {
        try {
            final int r = f.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? f.getInteger(MediaFormat.KEY_SAMPLE_RATE) : mRate;
            final int c = f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : mCh;
            if (r == mRate && c == mCh) return;
            mRate = r;
            if (c > 0) mCh = Math.min(2, c);
            final AudioTrack old = mTrack;
            if (old != null) {
                try { old.pause(); old.flush(); old.release(); } catch (Throwable ignored) {}
            }
            mTrack = null;
            openTrack(mRate, mCh);
            mDsp = new ReverbDsp(mRate, mCh, ModPlayer.reverbAmount() / 100f);
            mHeadBase = 0;
            mFramesWritten = 0;
            Backend.pcmLog("pcm outFmt rate=" + mRate + " ch=" + mCh);
        } catch (Throwable e) {
            Backend.pcmLog("pcm outFmt EX " + e);
        }
    }

    private void error(int what, int extra) {
        if (mReleased) return;
        try { mCb.onError(this, what, extra); } catch (Throwable ignored) {}
    }

    private void releaseAll() {
        final AudioTrack t = mTrack;
        mTrack = null;
        if (t != null) {
            try { t.pause(); } catch (Throwable ignored) {}
            try { t.flush(); } catch (Throwable ignored) {}
            try { t.release(); } catch (Throwable ignored) {}
        }
        final MediaCodec c = mCodec;
        mCodec = null;
        if (c != null) {
            try { c.stop(); } catch (Throwable ignored) {}
            try { c.release(); } catch (Throwable ignored) {}
        }
        final MediaExtractor ex = mEx;
        mEx = null;
        if (ex != null) {
            try { ex.release(); } catch (Throwable ignored) {}
        }
        mPrepared = false;
    }
}
