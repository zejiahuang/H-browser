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
 * 底部撤销条：3 秒内可撤销关闭标签等操作。
 * 直接挂在 Activity 内容层，不打断页面布局，同一时间只保留一条。
 */
public final class UndoBar {

    private static final long DURATION = 3000L;
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable DISMISS = UndoBar::hide;

    private static View bar;

    private UndoBar() {
    }

    public static void show(Activity activity, String message, String action, Runnable onAction) {
        show(activity, message, action, onAction, -1);
    }

    /**
     * @param barHeightPx 当前底栏高度；-1 表示按旧固定值，0 表示底栏隐藏（只留安全间距）。
     */
    public static void show(Activity activity, String message, String action, Runnable onAction,
                            int barHeightPx) {
        if (activity == null || activity.isFinishing() || message == null) {
            return;
        }
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        ToastBar.hide();
        hide();

        LinearLayout barView = new LinearLayout(activity);
        barView.setOrientation(LinearLayout.HORIZONTAL);
        barView.setGravity(Gravity.CENTER_VERTICAL);
        barView.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 10),
                Ui.dp(activity, 6), Ui.dp(activity, 10));
        // 撤销条压在网页之上，用近不透明面板保证文字可读
        barView.setBackground(Glass.panelFallback(activity, Ui.R_MD));

        TextView text = new TextView(activity);
        text.setText(message);
        text.setTextSize(Ui.BODY);
        text.setTextColor(Ui.color(activity, R.color.on_surface));
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        barView.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (action != null && onAction != null) {
            TextView act = new TextView(activity);
            act.setText(action);
            act.setTextSize(Ui.BODY);
            act.setTextColor(Ui.primary(activity));
            act.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6),
                    Ui.dp(activity, 12), Ui.dp(activity, 6));
            act.setBackground(Ui.ripple(activity));
            act.setOnClickListener(v -> {
                hide();
                onAction.run();
            });
            barView.addView(act, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        int bottom = barHeightPx < 0 ? Ui.dp(activity, 92)
                : barHeightPx > 0 ? barHeightPx + Ui.dp(activity, 12) : Ui.dp(activity, 20);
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
        long enter = Motion.duration(activity, Motion.OUT);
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
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            return;
        }
        view.animate().alpha(0f).translationY(Ui.dp(view.getContext(), 20)).setDuration(out)
                .setInterpolator(Motion.exit())
                .withEndAction(() -> {
                    if (view.getParent() instanceof ViewGroup) {
                        ((ViewGroup) view.getParent()).removeView(view);
                    }
                }).start();
    }
}
