package com.h.browser.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 底栏顶部的网页加载进度线（Safari 风格）：
 * 起转时自动缓慢推进到 90%，收到真实进度时取较大值，加载完成后走满并淡出。
 */
public final class LoadingLineView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress;
    private ValueAnimator creep;
    private boolean finishing;

    public LoadingLineView(Context context) {
        super(context);
        paint.setColor(Ui.primary(context));
        setAlpha(0f);
        setVisibility(GONE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void start() {
        if (getVisibility() == VISIBLE && !finishing) {
            return;
        }
        cancelCreep();
        animate().cancel();
        finishing = false;
        progress = 0f;
        setAlpha(1f);
        setVisibility(VISIBLE);
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 0.9f);
        animator.setDuration(6000);
        animator.setInterpolator(new DecelerateInterpolator(1.4f));
        animator.addUpdateListener(a -> setProgress((float) a.getAnimatedValue()));
        animator.start();
        creep = animator;
    }

    public void setProgress(float value) {
        float next = Math.max(progress, Math.min(1f, Math.max(0f, value)));
        if (next == progress) {
            return;
        }
        progress = next;
        invalidate();
    }

    /** 外部驱动进度（整页翻译等）：不做自动爬升，只按真实比例推进。 */
    public void showProgress(float value) {
        if (getVisibility() != VISIBLE) {
            animate().cancel();
            cancelCreep();
            finishing = false;
            progress = 0f;
            setVisibility(VISIBLE);
        }
        setAlpha(1f);
        setProgress(value);
    }

    public void finish() {
        if (getVisibility() != VISIBLE || finishing) {
            return;
        }
        finishing = true;
        cancelCreep();
        final float from = progress;
        ValueAnimator animator = ValueAnimator.ofFloat(from, 1f);
        animator.setDuration(180);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
        animate().alpha(0f).setStartDelay(180).setDuration(200).withEndAction(this::reset).start();
    }

    public void cancel() {
        cancelCreep();
        animate().cancel();
        reset();
    }

    private void reset() {
        finishing = false;
        setVisibility(GONE);
        setAlpha(0f);
        progress = 0f;
        invalidate();
    }

    private void cancelCreep() {
        if (creep != null) {
            creep.cancel();
            creep = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (progress <= 0f) {
            return;
        }
        float h = getHeight();
        float w = Math.max(h, getWidth() * progress);
        canvas.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, paint);
    }

    @Override
    protected void onDetachedFromWindow() {
        cancel();
        super.onDetachedFromWindow();
    }
}
