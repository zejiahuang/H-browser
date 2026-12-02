package com.h.browser.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.h.browser.i18n.L;

/**
 * 全屏视频手势层：左半屏上下滑调亮度，右半屏上下滑调媒体音量，顶部 HUD 1.2 秒淡出。
 * 由 Activity 在 dispatchTouchEvent 里旁听调用，不接管点按，视频自己的控件仍然可点。
 */
public final class VideoGestureOverlay {

    private static final int MODE_NONE = 0;
    private static final int MODE_BRIGHT = 1;
    private static final int MODE_VOLUME = 2;

    private final Activity activity;
    private final FrameLayout host;
    private final TextView hud;
    private final AudioManager audio;
    private final int maxVolume;
    private final Runnable hideHud;

    private float downX;
    private float downY;
    private float startValue;
    private int startVolume;
    private int mode = MODE_NONE;
    private boolean active;
    private float originalBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
    private boolean brightnessHeld;

    public VideoGestureOverlay(Activity activity, FrameLayout host) {
        this.activity = activity;
        this.host = host;
        this.audio = (AudioManager) activity.getSystemService(Activity.AUDIO_SERVICE);
        this.maxVolume = audio == null ? 0 : Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        this.hud = buildHud(activity);
        this.hideHud = () -> hud.animate().alpha(0f).setDuration(220).start();
    }

    private TextView buildHud(Activity activity) {
        TextView view = new TextView(activity);
        view.setTextSize(14);
        view.setTextColor(0xFFFFFFFF);
        view.setGravity(Gravity.CENTER);
        view.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 9),
                Ui.dp(activity, 16), Ui.dp(activity, 9));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xB3000000);
        bg.setCornerRadius(Ui.dp(activity, 18));
        view.setBackground(bg);
        view.setAlpha(0f);
        view.setVisibility(View.GONE);
        view.setClickable(false);
        view.setFocusable(false);
        return view;
    }

    /** 进入全屏视频时挂上 HUD，并记住进入前的亮度用于退出恢复。 */
    public void attach() {
        brightnessHeld = false;
        originalBrightness = activity.getWindow().getAttributes().screenBrightness;
        mode = MODE_NONE;
        active = false;
        if (hud.getParent() == null) {
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            params.topMargin = Ui.dp(activity, 58);
            host.addView(hud, params);
        }
        hud.setVisibility(View.GONE);
        hud.setAlpha(0f);
    }

    /** 退出全屏：移除 HUD 并恢复原亮度。 */
    public void detach() {
        hud.removeCallbacks(hideHud);
        hud.animate().cancel();
        hud.setAlpha(0f);
        hud.setVisibility(View.GONE);
        if (hud.getParent() != null) {
            host.removeView(hud);
        }
        restoreBrightness();
        mode = MODE_NONE;
        active = false;
    }

    /**
     * 旁听触摸：点按一律放行（返回 false），只有识别为竖向拖动后才接管。
     *
     * @return true 表示本次事件已被手势消费
     */
    public boolean onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                mode = MODE_NONE;
                active = false;
                return false;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (mode == MODE_NONE) {
                    if (Math.abs(dy) > Ui.dp(activity, 12) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                        mode = downX < screenWidth() / 2f ? MODE_BRIGHT : MODE_VOLUME;
                        begin();
                        active = true;
                    } else {
                        return false;
                    }
                }
                if (mode == MODE_BRIGHT) {
                    applyBrightness(dy);
                    return true;
                }
                if (mode == MODE_VOLUME) {
                    applyVolume(dy);
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (active) {
                    active = false;
                    mode = MODE_NONE;
                    hud.removeCallbacks(hideHud);
                    hud.postDelayed(hideHud, 1200);
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    private int screenWidth() {
        int width = activity.getWindow().getDecorView().getWidth();
        return width > 0 ? width : activity.getResources().getDisplayMetrics().widthPixels;
    }

    private int screenHeight() {
        int height = activity.getWindow().getDecorView().getHeight();
        return height > 0 ? height : activity.getResources().getDisplayMetrics().heightPixels;
    }

    private void begin() {
        if (mode == MODE_BRIGHT) {
            startValue = currentBrightness();
            WindowManager.LayoutParams params = activity.getWindow().getAttributes();
            if (!brightnessHeld) {
                originalBrightness = params.screenBrightness;
                brightnessHeld = true;
            }
        } else {
            startVolume = audio == null ? 0 : audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        }
        showHud(mode == MODE_BRIGHT
                ? brightnessLabel(Math.round(startValue * 100))
                : volumeLabel(percentVolume(startVolume)));
    }

    /** 系统亮度可能是自动（-1），此时读系统设置值作为手感基准。 */
    private float currentBrightness() {
        float value = activity.getWindow().getAttributes().screenBrightness;
        if (value >= 0f) {
            return Math.max(0.05f, Math.min(1f, value));
        }
        try {
            int raw = Settings.System.getInt(activity.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS, 128);
            return Math.max(0.05f, Math.min(1f, raw / 255f));
        } catch (Throwable t) {
            return 0.5f;
        }
    }

    private void applyBrightness(float dy) {
        float ratio = -dy / (screenHeight() * 0.62f);
        float value = Math.max(0.05f, Math.min(1f, startValue + ratio));
        WindowManager.LayoutParams params = activity.getWindow().getAttributes();
        params.screenBrightness = value;
        activity.getWindow().setAttributes(params);
        showHud(brightnessLabel(Math.round(value * 100)));
    }

    private String brightnessLabel(int percent) {
        return L.t("亮度") + " " + percent + "%";
    }

    private String volumeLabel(int percent) {
        return L.t("音量") + " " + percent + "%";
    }

    private int percentVolume(int volume) {
        return maxVolume <= 0 ? 0 : Math.round(volume * 100f / maxVolume);
    }

    private void applyVolume(float dy) {
        if (audio == null || maxVolume <= 0) {
            return;
        }
        float ratio = -dy / (screenHeight() * 0.62f);
        int target = Math.max(0, Math.min(maxVolume,
                startVolume + Math.round(ratio * maxVolume)));
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) != target) {
            try {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
            } catch (Throwable ignored) {
            }
        }
        showHud(volumeLabel(percentVolume(target)));
    }

    private void showHud(String text) {
        hud.removeCallbacks(hideHud);
        hud.setText(text);
        if (hud.getVisibility() != View.VISIBLE) {
            hud.setVisibility(View.VISIBLE);
        }
        hud.animate().cancel();
        hud.setAlpha(1f);
    }

    private void restoreBrightness() {
        if (!brightnessHeld) {
            return;
        }
        brightnessHeld = false;
        WindowManager.LayoutParams params = activity.getWindow().getAttributes();
        params.screenBrightness = originalBrightness;
        activity.getWindow().setAttributes(params);
    }
}
