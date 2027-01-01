// SPDX-License-Identifier: GPL-3.0-or-later
package com.immersive.music.ui;

/** 6.7.104：通用 cubic-bezier 求值 + TimeInterpolator 包装。
 *
 *  动效参数（曲线数值）参照 Aurelis-Lyra（levimusic-android v1.9.9）的 Web UI，
 *  仅取参数，未拷代码；详见 THIRD_PARTY_NOTICES.md 与 /tmp/al_ui_motion.md。
 *  为什么自己算：PathInterpolator 在编译用的 android.jar 里没有（沿用 6.5.x 的结论）。
 */
final class Easing {
    private Easing() {}

    /** 求 cubic-bezier(x1,y1,x2,y2) 在横坐标 x 处的值（二分 24 次，足够 1e-7）。 */
    static float bezier(float x1, float y1, float x2, float y2, float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        float lo = 0f, hi = 1f, s = x;
        for (int i = 0; i < 24; i++) {
            s = (lo + hi) / 2f;
            final float u = 1f - s;
            final float bx = 3f * u * u * s * x1 + 3f * u * s * s * x2 + s * s * s;
            if (bx < x) lo = s; else hi = s;
        }
        final float u = 1f - s;
        return 3f * u * u * s * y1 + 3f * u * s * s * y2 + s * s * s;
    }

    /** 把一条 cubic-bezier 包成 TimeInterpolator。 */
    static android.animation.TimeInterpolator of(final float x1, final float y1,
                                                final float x2, final float y2) {
        return new android.animation.TimeInterpolator() {
            @Override public float getInterpolation(float t) {
                return bezier(x1, y1, x2, y2, t);
            }
        };
    }
}
