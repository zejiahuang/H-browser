package com.h.browser.ui;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.h.browser.R;

/**
 * 底部轻提示：替代直接贴屏幕底的 Snackbar，自动让开悬浮底栏，
 * 并与 {@link UndoBar} 共用一个槽位，同屏最多一条。
 */
public final class ToastBar {

    private static final long DURATION = 2000L;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable DISMISS = ToastBar::hide;

    private static View bar;

    private ToastBar() {
    }

    /**
     * @param barHeight 当前底栏占用的高度（px），底栏隐藏时传 0。
     */
    public static void show(Activity activity, String message, int barHeight) {
        if (activity == null || activity.isFinishing() || message == null) {
            return;
        }
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        UndoBar.hide();
        hide();

        LinearLayout barView = new LinearLayout(activity);
        barView.setOrientation(LinearLayout.HORIZONTAL);
        barView.setGravity(Gravity.CENTER_VERTICAL);
        barView.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 10),
                Ui.dp(activity, 18), Ui.dp(activity, 10));
        barView.setBackground(Glass.panelFallback(activity, Math.max(18, Motion.radiusDp() - 4)));
        barView.setClickable(false);

        TextView text = new TextView(activity);
        text.setText(com.h.browser.i18n.L.t(message));
        text.setTextSize(Ui.BODY);
        text.setTextColor(Ui.color(activity, R.color.on_surface));
        text.setMaxLines(2);
        text.setEllipsize(TextUtils.TruncateAt.END);
        barView.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int bottom = barHeight > 0 ? barHeight + Ui.dp(activity, 12) : Ui.dp(activity, 20);
        if (content instanceof FrameLayout) {
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM);
            params.setMargins(Ui.dp(activity, 14), 0, Ui.dp(activity, 14), bottom);
            content.addView(barView, params);
        } else {
            content.addView(barView, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        bar = barView;
        barView.setAlpha(0f);
        barView.setTranslationY(Ui.dp(activity, 20));
        long enter = Motion.duration(activity, Motion.STD);
        if (enter <= 0) {
            barView.setAlpha(1f);
            barView.setTranslationY(0f);
        } else {
            barView.animate().alpha(1f).translationY(0f).setDuration(enter)
                    .setInterpolator(Motion.enter()).start();
        }
        HANDLER.removeCallbacks(DISMISS);
        HANDLER.postDelayed(DISMISS, DURATION);
    }

    public static void hide() {
        HANDLER.removeCallbacks(DISMISS);
        final View view = bar;
        bar = null;
        if (view == null) {
            return;
        }
        long out = Motion.duration(view.getContext(), Motion.OUT);
        if (out <= 0) {
            remove(view);
            return;
        }
        view.animate().alpha(0f)
                .translationY(Ui.dp(view.getContext(), 20))
                .setDuration(out).setInterpolator(Motion.exit())
                .withEndAction(() -> remove(view)).start();
    }

    private static void remove(View view) {
        if (view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
    }
}
