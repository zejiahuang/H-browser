package com.h.browser.ui;

import android.content.Context;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

import androidx.core.view.ViewCompat;

import com.h.browser.data.Prefs;

/**
 * 全局动效规范：所有过渡的时长、插值器与开关都从这里取，避免各页面各写一套。
 * 系统「动画时长缩放」为 0 或用户在设置里关闭动效时，{@link #enabled(Context)} 返回 false，
 * 调用方据此直接落到终态，保证界面不会卡在中间态。
 */
public final class Motion {

    /** 淡入淡出、图标切换。 */
    public static final long FAST = 120;
    /** 位移进场。 */
    public static final long STD = 200;
    /** 位移退场。 */
    public static final long OUT = 160;
    /** 底栏升降。 */
    public static final long BAR = 180;
    /** 弹层面板进场位移。 */
    public static final int SHEET_LIFT_DP = 26;
    /** 弹层遮罩透明度：日间 / 夜间。 */
    public static final float SCRIM_DAY = 0.28f;
    public static final float SCRIM_NIGHT = 0.42f;
    /** 底栏投影系数：日间 / 夜间。 */
    public static final float SHADOW_DAY = 0.18f;
    public static final float SHADOW_NIGHT = 0.34f;

    private static final Interpolator ENTER = new DecelerateInterpolator(1.6f);
    private static final Interpolator EXIT = new AccelerateInterpolator(1.4f);
    private static final Interpolator STANDARD = new android.view.animation.PathInterpolator(
            0.2f, 0f, 0f, 1f);
    private static final Interpolator LINEAR = new LinearInterpolator();

    private Motion() {
    }

    public static Interpolator enter() {
        return ENTER;
    }

    public static Interpolator exit() {
        return EXIT;
    }

    public static Interpolator standard() {
        return STANDARD;
    }

    public static Interpolator linear() {
        return LINEAR;
    }

    /** 用户动效倍率（0 关闭 / 70 精简 / 100 标准 / 130 舒缓）。 */
    public static int scale() {
        return Prefs.motionScale();
    }

    /** 系统动画时长缩放为 0（无障碍或省电）时也视为关闭。 */
    public static boolean enabled(Context context) {
        if (context == null || scale() <= 0) {
            return false;
        }
        try {
            return android.provider.Settings.Global.getFloat(context.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 按用户倍率缩放时长；关闭动效时返回 0。 */
    public static long duration(Context context, long base) {
        if (!enabled(context)) {
            return 0;
        }
        return Math.max(1, Math.round(base * scale() / 100f));
    }

    public static void fadeIn(View view, long duration) {
        if (view == null) {
            return;
        }
        long d = duration(view.getContext(), duration);
        view.animate().cancel();
        view.setVisibility(View.VISIBLE);
        if (d <= 0) {
            view.setAlpha(1f);
            return;
        }
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(d).setInterpolator(standard()).start();
    }

    public static void fadeOut(View view, long duration, Runnable end) {
        if (view == null) {
            if (end != null) {
                end.run();
            }
            return;
        }
        long d = duration(view.getContext(), duration);
        view.animate().cancel();
        if (d <= 0) {
            view.setVisibility(View.GONE);
            view.setAlpha(1f);
            if (end != null) {
                end.run();
            }
            return;
        }
        view.animate().alpha(0f).setDuration(d).setInterpolator(standard())
                .withEndAction(() -> {
                    view.setVisibility(View.GONE);
                    view.setAlpha(1f);
                    if (end != null) {
                        end.run();
                    }
                }).start();
    }

    /** 从 from 交叉淡到 to：两者同一父容器时视觉最自然。 */
    public static void crossFade(View from, View to, long duration) {
        if (to != null) {
            to.animate().cancel();
            to.setVisibility(View.VISIBLE);
        }
        long d = duration(from == null ? (to == null ? null : to.getContext())
                : from.getContext(), duration);
        if (d <= 0) {
            if (to != null) {
                to.setAlpha(1f);
            }
            if (from != null) {
                from.setVisibility(View.GONE);
                from.setAlpha(1f);
            }
            return;
        }
        if (to != null) {
            to.setAlpha(0f);
            to.animate().alpha(1f).setDuration(d).setInterpolator(standard()).start();
        }
        if (from != null) {
            from.animate().cancel();
            from.animate().alpha(0f).setDuration(d).setInterpolator(standard())
                    .withEndAction(() -> {
                        from.setVisibility(View.GONE);
                        from.setAlpha(1f);
                    }).start();
        }
    }

    /** 一组 View 同时位移，进/退场共用同一时长与插值器。 */
    public static void lift(View[] views, float targetY, long duration, Runnable end) {
        if (views == null || views.length == 0) {
            if (end != null) {
                end.run();
            }
            return;
        }
        long d = duration(views[0].getContext(), duration);
        if (d <= 0) {
            for (View view : views) {
                if (view != null) {
                    view.animate().cancel();
                    view.setTranslationY(targetY);
                }
            }
            if (end != null) {
                end.run();
            }
            return;
        }
        android.animation.AnimatorSet set = new android.animation.AnimatorSet();
        java.util.List<android.animation.Animator> animators = new java.util.ArrayList<>();
        for (View view : views) {
            if (view == null) {
                continue;
            }
            view.animate().cancel();
            animators.add(android.animation.ObjectAnimator.ofFloat(
                    view, View.TRANSLATION_Y, view.getTranslationY(), targetY));
        }
        set.playTogether(animators);
        set.setDuration(d);
        set.setInterpolator(standard());
        if (end != null) {
            set.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    end.run();
                }
            });
        }
        set.start();
    }

    /** 遮罩渐显：纯黑全屏 View，透明度封顶 maxAlpha。 */
    public static void scrimIn(View scrim, float maxAlpha) {
        if (scrim == null) {
            return;
        }
        long d = duration(scrim.getContext(), FAST);
        scrim.animate().cancel();
        scrim.setVisibility(View.VISIBLE);
        if (d <= 0) {
            scrim.setAlpha(maxAlpha);
            return;
        }
        scrim.setAlpha(0f);
        scrim.animate().alpha(maxAlpha).setDuration(d).setInterpolator(enter()).start();
    }

    /** 遮罩渐隐，结束后隐藏（透明度复位，便于下次复用）。 */
    public static void scrimOut(View scrim) {
        if (scrim == null) {
            return;
        }
        long d = duration(scrim.getContext(), FAST);
        scrim.animate().cancel();
        if (d <= 0) {
            scrim.setAlpha(0f);
            scrim.setVisibility(View.GONE);
            return;
        }
        scrim.animate().alpha(0f).setDuration(d).setInterpolator(exit())
                .withEndAction(() -> scrim.setVisibility(View.GONE)).start();
    }

    /** 界面圆角（自绘卡片与弹层），返回 dp。 */
    public static int radiusDp() {
        return Prefs.uiRadius();
    }

    /** 无动画时立刻收敛到终态，供调用方在重建首帧使用。 */
    public static void snapVisible(View view, boolean visible) {
        if (view == null) {
            return;
        }
        ViewCompat.setAlpha(view, visible ? 1f : 0f);
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
