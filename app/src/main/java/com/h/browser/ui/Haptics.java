package com.h.browser.ui;

import android.content.Context;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;

import com.h.browser.data.Prefs;

/** 触感反馈统一入口：同时尊重应用内开关与系统「触感反馈」设置。 */
public final class Haptics {

    private Haptics() {
    }

    public static boolean enabled(Context context) {
        if (context == null || !Prefs.haptics()) {
            return false;
        }
        try {
            return Settings.System.getInt(context.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0;
        } catch (Throwable t) {
            return true;
        }
    }

    public static void tap(View view) {
        feedback(view, HapticFeedbackConstants.VIRTUAL_KEY);
    }

    public static void longPress(View view) {
        feedback(view, HapticFeedbackConstants.LONG_PRESS);
    }

    private static void feedback(View view, int constant) {
        if (view == null || !enabled(view.getContext())) {
            return;
        }
        view.performHapticFeedback(constant);
    }
}
