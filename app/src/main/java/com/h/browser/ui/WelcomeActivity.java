package com.h.browser.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.h.browser.R;
import com.h.browser.data.Prefs;
import com.h.browser.i18n.L;

import java.util.ArrayList;
import java.util.List;

/**
 * 首次启动引导：三页横向滑动，选择会即时写入偏好，返回浏览器后生效。
 * 只出现一次，之后可在设置 → 关于里重新打开。
 */
public class WelcomeActivity extends AppCompatActivity {

    private static final String[][] ENGINES = {
            {"Bing", "https://www.bing.com/search?q=%s"},
            {"百度", "https://www.baidu.com/s?wd=%s"},
            {"Google", "https://www.google.com/search?q=%s"},
            {"DuckDuckGo", "https://duckduckgo.com/?q=%s"}
    };

    private static final int PAGES = 3;

    private Pager pager;
    private LinearLayout dots;
    private TextView primary;
    private int page;
    private boolean addressTopAtStart;
    private final List<Choice> engineChoices = new ArrayList<>();
    private final List<Choice> positionChoices = new ArrayList<>();
    private final List<Choice> skinChoices = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyMonet(this);
        addressTopAtStart = Prefs.addressTop();
        LinearLayout root = Ui.screen(this);
        root.setBackgroundColor(Ui.color(this, R.color.surface));

        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 8), 0);
        HMarkView mark = new HMarkView(this);
        mark.setScale(0.32f);
        header.addView(mark);
        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView skip = new TextView(this);
        skip.setText("跳过");
        skip.setTextSize(14);
        skip.setTextColor(Ui.color(this, R.color.on_surface_variant));
        skip.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        skip.setBackground(Ui.ripple(this));
        skip.setOnClickListener(v -> finishWelcome());
        header.addView(skip);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        pager = new Pager(this);
        pager.addPage(pagePrivacy());
        pager.addPage(pageEngine());
        pager.addPage(pageLook());
        pager.setOnPageChanged(index -> {
            if (index == page) {
                return;
            }
            page = index;
            updateControls();
        });
        root.addView(pager, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dots = Ui.row(this);
        dots.setGravity(Gravity.CENTER);
        root.addView(dots, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        primary = new TextView(this);
        primary.setTextSize(16);
        primary.setTypeface(primary.getTypeface(), android.graphics.Typeface.BOLD);
        primary.setGravity(Gravity.CENTER);
        primary.setTextColor(Ui.color(this, R.color.on_primary));
        GradientDrawable primaryBg = new GradientDrawable();
        primaryBg.setColor(Ui.primary(this));
        primaryBg.setCornerRadius(Ui.dp(this, 26));
        primary.setBackground(primaryBg);
        primary.setOnClickListener(v -> {
            if (page < PAGES - 1) {
                pager.goTo(page + 1);
            } else {
                finishWelcome();
            }
        });
        LinearLayout.LayoutParams primaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        primaryParams.setMargins(Ui.dp(this, 24), Ui.dp(this, 12), Ui.dp(this, 24),
                Ui.dp(this, 24));
        root.addView(primary, primaryParams);

        L.localize(root);
        updateControls();
    }

    /** 第一页：默认浏览器与隐私说明。 */
    private View pagePrivacy() {
        LinearLayout content = pageContent();
        content.addView(pageIcon(R.drawable.ic_shield_check));

        TextView title = Ui.text(this, "欢迎使用氢浏览器", 25, R.color.on_surface);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        content.addView(title, wrap());

        TextView body = Ui.text(this,
                "轻量、无广告、无遥测。浏览记录、书签与密码只保存在本机，密码库由系统密钥加密。",
                15, R.color.on_surface_variant);
        body.setGravity(Gravity.CENTER);
        content.addView(body, marginWrap(0, 12, 0, 18));

        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        card.addView(Ui.text(this, "设为默认浏览器", 15, R.color.on_surface));
        TextView cardBody = Ui.text(this,
                "在其他应用里点开链接时，氢浏览器会直接接手。随时可以在系统设置里改回。",
                13, R.color.on_surface_variant);
        card.addView(cardBody, marginWrap(0, 6, 0, 12));
        TextView open = outlineButton("去系统设置");
        open.setOnClickListener(v -> openDefaultSettings());
        card.addView(open, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 38)));
        content.addView(card, wrap());
        return wrapScroll(content);
    }

    /** 第二页：搜索引擎。 */
    private View pageEngine() {
        LinearLayout content = pageContent();
        content.addView(pageIcon(R.drawable.ic_search));

        TextView title = Ui.text(this, "选择搜索引擎", 25, R.color.on_surface);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        content.addView(title, wrap());
        TextView body = Ui.text(this,
                "地址栏里输入的不是网址时，会用这里的选择去搜索；输入时还会显示 Bing 联想词，可随时在设置里关闭。",
                15, R.color.on_surface_variant);
        body.setGravity(Gravity.CENTER);
        content.addView(body, marginWrap(0, 10, 0, 18));

        LinearLayout list = Ui.column(this);
        String current = Prefs.searchEngine();
        for (String[] engine : ENGINES) {
            Choice choice = choiceRow(engine[0], null, engine[1].equals(current));
            choice.row.setOnClickListener(v -> {
                Prefs.setSearchEngine(engine[1]);
                selectOnly(engineChoices, choice);
            });
            engineChoices.add(choice);
            list.addView(choice.row);
        }
        content.addView(list, wrap());
        return wrapScroll(content);
    }

    /** 第三页：地址栏位置与皮肤。 */
    private View pageLook() {
        LinearLayout content = pageContent();
        content.addView(pageIcon(R.drawable.ic_tune));

        TextView title = Ui.text(this, "地址栏与外观", 25, R.color.on_surface);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        content.addView(title, wrap());
        TextView body = Ui.text(this,
                "地址栏在底部更好按，置顶更接近桌面习惯；皮肤决定主页的配色，之后都能在设置里改。",
                15, R.color.on_surface_variant);
        body.setGravity(Gravity.CENTER);
        content.addView(body, marginWrap(0, 10, 0, 16));

        content.addView(Ui.section(this, "地址栏位置"));
        LinearLayout positionList = Ui.column(this);
        boolean top = Prefs.addressTop();
        Choice bottom = choiceRow("底部", null, !top);
        Choice topRow = choiceRow("顶部", null, top);
        bottom.row.setOnClickListener(v -> {
            Prefs.setAddressTop(false);
            selectOnly(positionChoices, bottom);
        });
        topRow.row.setOnClickListener(v -> {
            Prefs.setAddressTop(true);
            selectOnly(positionChoices, topRow);
        });
        positionChoices.add(bottom);
        positionChoices.add(topRow);
        positionList.addView(bottom.row);
        positionList.addView(topRow.row);
        content.addView(positionList, wrap());

        content.addView(Ui.section(this, "皮肤"));
        LinearLayout skinList = Ui.column(this);
        String skin = Prefs.skinId();
        for (Skins.Skin item : Skins.ALL) {
            Choice choice = choiceRow(item.name, item.accent(this), item.id.equals(skin));
            choice.row.setOnClickListener(v -> {
                Prefs.setSkinId(item.id);
                selectOnly(skinChoices, choice);
            });
            skinChoices.add(choice);
            skinList.addView(choice.row);
        }
        content.addView(skinList, wrap());
        return wrapScroll(content);
    }

    private LinearLayout pageContent() {
        LinearLayout content = Ui.column(this);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(Ui.dp(this, 26), Ui.dp(this, 20), Ui.dp(this, 26), Ui.dp(this, 20));
        return content;
    }

    private View wrapScroll(View content) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private View pageIcon(int res) {
        android.widget.FrameLayout host = new android.widget.FrameLayout(this);
        host.setBackground(circle(Ui.dp(this, 76), 0x1F00A7B5));
        ImageView icon = new ImageView(this);
        icon.setImageResource(res);
        icon.setColorFilter(Ui.primary(this));
        host.addView(icon, new android.widget.FrameLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                Ui.dp(this, 76), Ui.dp(this, 76));
        params.bottomMargin = Ui.dp(this, 18);
        host.setLayoutParams(params);
        return host;
    }

    private Choice choiceRow(String label, Integer dotColor, boolean checked) {
        Choice choice = new Choice();
        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.ripple(this));
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 12), Ui.dp(this, 15), Ui.dp(this, 12));
        row.setMinimumHeight(Ui.dp(this, 50));
        if (dotColor != null) {
            View dot = new View(this);
            dot.setBackground(circle(Ui.dp(this, 18), dotColor | 0xFF000000));
            LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(
                    Ui.dp(this, 18), Ui.dp(this, 18));
            dotParams.rightMargin = Ui.dp(this, 12);
            row.addView(dot, dotParams);
        }
        TextView name = Ui.text(this, label, 15, R.color.on_surface);
        row.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView check = Ui.text(this, "✓", 17, R.color.primary);
        check.setVisibility(checked ? View.VISIBLE : View.GONE);
        row.addView(check);
        choice.row = row;
        choice.check = check;
        return choice;
    }

    private void selectOnly(List<Choice> choices, Choice selected) {
        for (Choice choice : choices) {
            choice.check.setVisibility(choice == selected ? View.VISIBLE : View.GONE);
        }
    }

    private TextView outlineButton(String label) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextSize(14);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(Ui.primary(this));
        button.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        bg.setCornerRadius(Ui.dp(this, 19));
        bg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x5500A7B5);
        button.setBackground(bg);
        return button;
    }

    private void updateControls() {
        dots.removeAllViews();
        for (int i = 0; i < PAGES; i++) {
            View dot = new View(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Ui.dp(this, 4));
            bg.setColor(i == page ? Ui.primary(this) : 0x33000000);
            dot.setBackground(bg);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    Ui.dp(this, i == page ? 18 : 8), Ui.dp(this, 8));
            params.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            dots.addView(dot, params);
        }
        primary.setText(page < PAGES - 1 ? "下一步" : "开始使用");
    }

    private void openDefaultSettings() {
        try {
            Intent intent = new Intent(Build.VERSION.SDK_INT >= 24
                    ? Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
                    : Settings.ACTION_SETTINGS);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开系统设置，请手动设置默认浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    private void finishWelcome() {
        Intent data = new Intent();
        data.putExtra("address_top_changed", Prefs.addressTop() != addressTopAtStart);
        data.putExtra("skin_changed", true);
        setResult(RESULT_OK, data);
        finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override
    public void onBackPressed() {
        if (page > 0) {
            pager.goTo(page - 1);
            return;
        }
        finishWelcome();
    }

    private static GradientDrawable circle(int size, int color) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        bg.setSize(size, size);
        return bg;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams marginWrap(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = wrap();
        params.setMargins(Ui.dp(this, left), Ui.dp(this, top),
                Ui.dp(this, right), Ui.dp(this, bottom));
        return params;
    }

    private static final class Choice {
        LinearLayout row;
        TextView check;
    }

    /** 横向分页容器：手指松开后吸附到最近一页。 */
    private static final class Pager extends HorizontalScrollView {
        interface Listener {
            void onPageChanged(int index);
        }

        private final LinearLayout strip;
        private Listener listener;

        Pager(Context context) {
            super(context);
            setFillViewport(true);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(View.OVER_SCROLL_NEVER);
            strip = new LinearLayout(context);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            addView(strip, new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        void setOnPageChanged(Listener value) {
            listener = value;
        }

        void addPage(View page) {
            int width = getWidth() > 0 ? getWidth()
                    : getResources().getDisplayMetrics().widthPixels;
            strip.addView(page, new LinearLayout.LayoutParams(
                    width, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        void goTo(int index) {
            if (getWidth() <= 0) {
                post(() -> goTo(index));
                return;
            }
            int count = strip.getChildCount();
            int target = Math.max(0, Math.min(count - 1, index));
            smoothScrollTo(target * getWidth(), 0);
            if (listener != null) {
                listener.onPageChanged(target);
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0) {
                return;
            }
            for (int i = 0; i < strip.getChildCount(); i++) {
                View child = strip.getChildAt(i);
                ViewGroup.LayoutParams params = child.getLayoutParams();
                if (params.width != w) {
                    params.width = w;
                    child.setLayoutParams(params);
                }
            }
            int index = oldw > 0
                    ? Math.max(0, Math.min(strip.getChildCount() - 1,
                    Math.round(getScrollX() / (float) oldw)))
                    : 0;
            scrollTo(index * w, 0);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean handled = super.onTouchEvent(event);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                post(this::snap);
            }
            return handled;
        }

        private void snap() {
            if (getWidth() <= 0) {
                return;
            }
            int target = page();
            smoothScrollTo(target * getWidth(), 0);
            if (listener != null) {
                listener.onPageChanged(target);
            }
        }

        private int page() {
            if (getWidth() <= 0) {
                return 0;
            }
            int index = Math.round(getScrollX() / (float) getWidth());
            return Math.max(0, Math.min(strip.getChildCount() - 1, index));
        }

        @Override
        protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);
            if (listener != null && getWidth() > 0) {
                listener.onPageChanged(page());
            }
        }
    }
}
