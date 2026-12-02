package com.h.browser.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;

import com.h.browser.R;

/**
 * 主题切换免闪：recreate 前先把窗口底色预涂成目标深浅色的 surface，
 * 重建后的首帧就是最终底色，不再出现白闪或青底一闪。
 *
 * 注意：不能对 decor 做淡出动画再重建。重建后的窗口会停留在旧帧，
 * 屏幕一直显示上一套配色，实测 Android 12 模拟器上必现。
 */
public final class ThemeSwap {

    private ThemeSwap() {
    }

    /** 按目标深浅模式取 surface 颜色（不改变当前 Context 的配置）。 */
    public static int surfaceFor(Context context, boolean night) {
        try {
            Configuration config = new Configuration(context.getResources().getConfiguration());
            config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                    | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
            Context themed = context.createConfigurationContext(config);
            return themed.getResources().getColor(R.color.surface);
        } catch (Throwable t) {
            return context.getResources().getColor(R.color.surface);
        }
    }

    /** 预涂窗口背景，使重建首帧即为目标底色。 */
    public static void prepare(Activity activity, boolean night) {
        if (activity == null) {
            return;
        }
        try {
            activity.getWindow().setBackgroundDrawable(
                    new ColorDrawable(surfaceFor(activity, night)));
        } catch (Throwable ignored) {
        }
    }

    /** 按当前主题再预涂一次（语言、字号等与深浅无关的重建）。 */
    public static void prepare(Activity activity) {
        if (activity == null) {
            return;
        }
        prepare(activity, Glass.night(activity));
    }
}