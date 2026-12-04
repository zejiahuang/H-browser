package com.h.browser.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.h.browser.R;

public final class Ui {

    public interface Saver {
        void save(String value);
    }

    // ---- 视觉规范 token：字号 / 圆角 / 行高 / 内边距 ----
    /** 页面标题。 */
    public static final float TITLE = 20f;
    /** 分组标题。 */
    public static final float SECTION = 13f;
    /** 列表主标题。 */
    public static final float ROW_TITLE = 15f;
    /** 列表说明。 */
    public static final float ROW_SUB = 12f;
    /** 正文与按钮。 */
    public static final float BODY = 14f;
    /** 小控件圆角（dp）。 */
    public static final int R_SM = 14;
    /** 卡片圆角（dp）。 */
    public static final int R_MD = 20;
    /** 弹层与面板圆角（dp）。 */
    public static final int R_LG = 24;
    /** 悬浮底栏外圆角（dp）。 */
    public static final int R_XL = 40;
    /** 列表行最小高度（dp）。 */
    public static final int ROW_H = 60;
    /** 列表行左右内边距（dp）。 */
    public static final int ROW_PAD_H = 18;
    /** 列表行上下内边距（dp）。 */
    public static final int ROW_PAD_V = 13;

    private Ui() {
    }

    public static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int color(Context context, int res) {
        // 高对比度：次要文字与描边升到主文字色，弱化层级不再依赖浅色
        if (com.h.browser.data.Prefs.highContrast()) {
            if (res == R.color.on_surface_variant) {
                res = R.color.on_surface;
            } else if (res == R.color.outline_variant) {
                res = R.color.outline;
            }
        }
        return ContextCompat.getColor(context, res);
    }

    /** 莫奈取色：Android 12+ 且开关开启时使用系统强调色。 */
    public static int primary(Context context) {
        if (Build.VERSION.SDK_INT >= 31 && com.h.browser.data.Prefs.monet()) {
            try {
                return context.getColor(android.R.color.system_accent1_500);
            } catch (Throwable ignored) {
            }
        }
        return color(context, R.color.primary);
    }

    /** 在 setContentView 之前调用，让 Material 组件套用系统动态色。 */
    public static void applyMonet(Activity activity) {
        if (Build.VERSION.SDK_INT < 31 || !com.h.browser.data.Prefs.monet()) {
            return;
        }
        try {
            com.google.android.material.color.DynamicColors.applyToActivityIfAvailable(activity);
        } catch (Throwable ignored) {
        }
    }

    public static Drawable ripple(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return ContextCompat.getDrawable(context, value.resourceId);
    }

    public static void applySystemBars(Activity activity) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        if (Build.VERSION.SDK_INT >= 23) {
            boolean night = (activity.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                    activity.getWindow(), activity.getWindow().getDecorView());
            controller.setAppearanceLightStatusBars(!night);
            controller.setAppearanceLightNavigationBars(!night);
        }
    }

    public static LinearLayout screen(Activity activity) {
        applySystemBars(activity);
        LinearLayout root = column(activity);
        root.setBackgroundColor(color(activity, R.color.surface));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            int type = WindowInsetsCompat.Type.systemBars();
            v.setPadding(0, insets.getInsets(type).top, 0, insets.getInsets(type).bottom);
            return insets;
        });
        activity.setContentView(root);
        return root;
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static LinearLayout topBar(Activity activity, String title) {
        return topBar(activity, title, (View[]) null);
    }

    public static LinearLayout topBar(Activity activity, String title, View... right) {
        LinearLayout bar = row(activity);
        bar.setMinimumHeight(dp(activity, 56));
        bar.setPadding(dp(activity, 4), dp(activity, 4), dp(activity, 12), dp(activity, 4));
        AppCompatImageButton back = new AppCompatImageButton(activity);
        back.setImageResource(R.drawable.ic_back_thin);
        back.setBackground(ripple(activity));
        back.setContentDescription("返回");
        back.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
        back.setOnClickListener(v -> activity.finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(activity, 48), dp(activity, 48)));
        TextView text = new TextView(activity);
        text.setText(title);
        text.setTextSize(TITLE);
        text.setTextColor(color(activity, R.color.on_surface));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(dp(activity, 8));
        bar.addView(text, params);
        if (right != null) {
            for (View view : right) {
                bar.addView(view);
            }
        }
        LinearLayout outer = column(activity);
        outer.addView(bar);
        View line = new View(activity);
        line.setBackgroundColor(color(activity, R.color.outline_variant));
        outer.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(activity, 1) / 2)));
        return outer;
    }

    public static TextView text(Context context, String value, float sizeSp, int colorRes) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color(context, colorRes));
        view.setLineSpacing(0f, 1.25f);
        return view;
    }

    public static LinearLayout card(Context context) {
        LinearLayout card = column(context);
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(color(context, R.color.surface_container));
        bg.setCornerRadius(dp(context, R_MD));
        card.setBackground(bg);
        if (Build.VERSION.SDK_INT >= 21) {
            card.setClipToOutline(true);
        }
        return card;
    }

    public static TextView section(Context context, String label) {
        TextView view = text(context, label, 13, R.color.primary);
        view.setLetterSpacing(0.02f);
        view.setPadding(dp(context, 26), dp(context, 20), dp(context, 26), dp(context, 8));
        return view;
    }

    /** 内页分组标题：与 Via 一致的弱化小字（灰色、12sp、16dp 左缩进）。 */
    public static TextView sectionMuted(Context context, String label) {
        TextView view = text(context, label, 12, R.color.on_surface_variant);
        view.setPadding(dp(context, 16), dp(context, 18), dp(context, 16), dp(context, 6));
        return view;
    }

    /** 内页空状态：与 Via 相同的居中小字，不再左对齐。 */
    public static TextView empty(Context context, String message) {
        TextView view = text(context, message, 14, R.color.on_surface_variant);
        view.setGravity(android.view.Gravity.CENTER);
        view.setPadding(dp(context, 32), dp(context, 48), dp(context, 32), dp(context, 24));
        return view;
    }

    public static LinearLayout item(Context context, String title, String summary, Runnable action) {
        LinearLayout row = row(context);
        row.setBackground(ripple(context));
        row.setPadding(dp(context, ROW_PAD_H), dp(context, ROW_PAD_V),
                dp(context, 14), dp(context, ROW_PAD_V));
        row.setMinimumHeight(dp(context, ROW_H));
        LinearLayout texts = column(context);
        TextView name = text(context, title, ROW_TITLE, R.color.on_surface);
        texts.addView(name);
        if (summary != null) {
            TextView sub = text(context, summary, ROW_SUB, R.color.on_surface_variant);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            texts.addView(sub);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            ImageView chevron = new ImageView(context);
            chevron.setImageResource(R.drawable.ic_chevron);
            chevron.setColorFilter(color(context, R.color.on_surface_variant));
            row.addView(chevron, new LinearLayout.LayoutParams(
                    dp(context, 18), dp(context, 18)));
            row.setOnClickListener(v -> action.run());
        }
        return row;
    }

    /** 列表行下方的细分隔线；关闭「列表分隔线」时返回 0 高度的透明线。 */
    public static View divider(Context context) {
        View line = new View(context);
        if (com.h.browser.data.Prefs.listDivider()) {
            line.setBackgroundColor(color(context, R.color.outline_variant));
        }
        return line;
    }

    /** 把列表行与分隔线一起放进容器，供设置页各分组使用。 */
    public static void addRow(ViewGroup container, View row) {
        container.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (com.h.browser.data.Prefs.listDivider()) {
            int inset = dp(container.getContext(), ROW_PAD_H);
            View line = divider(container.getContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, dp(container.getContext(), 1) / 2));
            params.setMargins(inset, 0, inset, 0);
            container.addView(line, params);
        }
    }

    /** 页面淡入式启动（与二级页面统一的转场）。 */
    public static void start(Activity activity, android.content.Intent intent) {
        activity.startActivity(intent);
        activity.overridePendingTransition(R.anim.h_fade_in, R.anim.h_fade_hold);
    }

    /** 关闭当前页面并播放统一退场。 */
    public static void finish(Activity activity) {
        activity.finish();
        activity.overridePendingTransition(R.anim.h_fade_hold, R.anim.h_fade_out);
    }

    /** 二级页面在 onCreate 末尾调用，保证进入时也是淡入。 */
    public static void enterTransition(Activity activity) {
        activity.overridePendingTransition(R.anim.h_fade_in, R.anim.h_fade_hold);
    }

    /** 输入框：与表单页同一套圆角填充样式，并加一层描边，避免和弹窗底色糊在一起。 */
    public static EditText input(Context context, String hint) {
        EditText input = field(context, hint);
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(color(context, R.color.surface_container));
        bg.setCornerRadius(dp(context, R_MD));
        bg.setStroke(Math.max(1, dp(context, 1) / 2), color(context, R.color.outline_variant));
        input.setBackground(bg);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(context, 10);
        input.setLayoutParams(params);
        return input;
    }

    /** 统一开关：强调色轨道 + 同款滑块，各处列表开关共用同一套切换动画。 */
    public static SwitchCompat toggle(Context context, boolean checked) {
        SwitchCompat toggle = new SwitchCompat(context);
        toggle.setChecked(checked);
        toggle.setShowText(false);
        int primary = primary(context);
        toggle.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, new int[]{}},
                new int[]{primary, color(context, R.color.on_surface_variant)}));
        toggle.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, new int[]{}},
                new int[]{(primary & 0x00FFFFFF) | 0x59000000,
                        color(context, R.color.surface_container)}));
        return toggle;
    }

    /** 圆角输入框：与设置页搜索框同一视觉规范，用于各二级表单页面。 */
    public static EditText field(Context context, String hint) {
        EditText input = new EditText(context);
        input.setHint(hint);
        input.setTextSize(BODY);
        input.setTextColor(color(context, R.color.on_surface));
        input.setHintTextColor(color(context, R.color.on_surface_variant));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color(context, R.color.surface_container));
        bg.setCornerRadius(dp(context, R_MD));
        input.setBackground(bg);
        input.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));
        return input;
    }

    /** 下划线输入行：与 Via 表单一致的无底色 15sp 输入框，下方一条细线。 */
    public static EditText fieldLine(LinearLayout container, String hint) {
        Context context = container.getContext();
        EditText input = new EditText(context);
        input.setHint(hint);
        input.setTextSize(ROW_TITLE);
        input.setTextColor(color(context, R.color.on_surface));
        input.setHintTextColor(color(context, R.color.on_surface_variant));
        input.setBackground(null);
        input.setPadding(0, dp(context, 14), 0, dp(context, 14));
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View line = new View(context);
        line.setBackgroundColor(color(context, R.color.outline_variant));
        container.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(context, 1) / 2)));
        return input;
    }

    public static String readAsset(Context context, String name) {
        try {
            java.io.InputStream in = context.getAssets().open(name);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }
}
