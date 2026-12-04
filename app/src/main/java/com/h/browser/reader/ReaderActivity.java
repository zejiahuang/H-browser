package com.h.browser.reader;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.h.browser.R;
import com.h.browser.core.BrowserActivity;
import com.h.browser.ui.GlassSheet;
import com.h.browser.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 阅读模式：目录跳转、底部阅读进度、字号面板。
 * 正文由 extractor.js 提取（已清掉内联事件），因此这里可以安全地开启 JS
 * 用于滚动定位与进度回传。
 */
public class ReaderActivity extends AppCompatActivity {

    private static final class Heading {
        final String text;
        final int level;

        Heading(String text, int level) {
            this.text = text;
            this.level = level;
        }
    }

    private WebView web;
    private ProgressBar progressBar;
    private String html;
    private String title;
    private int fontSize = 18;
    private String theme = "auto";
    private boolean dark;
    private final List<Heading> headings = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        theme = com.h.browser.data.Prefs.readerTheme();
        dark = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if (com.h.browser.data.Prefs.readerRemember()) {
            fontSize = com.h.browser.data.Prefs.readerFont();
        }
        title = getIntent().getStringExtra("title");
        html = getIntent().getStringExtra("html");
        if (html == null) {
            html = "";
        }
        if (title == null || title.trim().isEmpty()) {
            title = "阅读模式";
        }
        parseHeadings(getIntent().getStringExtra("headings"));

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, title, tocButton()));

        LinearLayout controls = Ui.row(this);
        controls.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 6));
        controls.addView(control("字号", this::showFontSheet));
        controls.addView(control("切换背景", () -> {
            theme = "light".equals(theme) ? "dark" : "dark".equals(theme) ? "paper" : "light";
            persist();
            render();
        }));
        root.addView(controls);

        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        web.setBackgroundColor(Ui.color(this, R.color.surface));
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                openExternal(url);
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                openExternal(request.getUrl().toString());
                return true;
            }
        });
        web.addJavascriptInterface(new ReaderBridge(), "HReader");
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(1000);
        progressBar.setProgress(0);
        progressBar.setProgressTintList(ColorStateList.valueOf(Ui.color(this, R.color.primary)));
        root.addView(progressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));
        render();
    }

    /** 正文脚本回传的阅读进度（0–1000）。 */
    private final class ReaderBridge {
        @JavascriptInterface
        public void scroll(final int value) {
            runOnUiThread(() -> {
                if (progressBar != null) {
                    progressBar.setProgress(Math.max(0, Math.min(1000, value)));
                }
            });
        }
    }

    private void parseHeadings(String raw) {
        if (raw == null || raw.isEmpty()) {
            return;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                String text = object.optString("t", "").trim();
                if (text.isEmpty()) {
                    continue;
                }
                headings.add(new Heading(text, object.optInt("l", 2)));
            }
        } catch (Throwable ignored) {
        }
    }

    private TextView tocButton() {
        TextView view = new TextView(this);
        view.setText("目录");
        view.setTextSize(15);
        view.setTextColor(Ui.color(this, R.color.on_surface));
        view.setGravity(Gravity.CENTER);
        view.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        view.setBackground(Ui.ripple(this));
        view.setOnClickListener(v -> showToc());
        return view;
    }

    private void showToc() {
        if (headings.isEmpty()) {
            android.widget.Toast.makeText(this, "该文章没有提取到小标题",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final GlassSheet sheet = new GlassSheet(this).setPaneTitle("目录");
        LinearLayout list = sheet.content();
        TextView titleView = Ui.text(this, "目录", 17, R.color.on_surface);
        titleView.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 4));
        list.addView(titleView);
        for (int i = 0; i < headings.size(); i++) {
            final Heading heading = headings.get(i);
            final int index = i;
            TextView item = Ui.text(this, heading.text, heading.level <= 1 ? 15 : 14,
                    R.color.on_surface);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setPadding(Ui.dp(this, 14 + Math.max(0, heading.level - 1) * 16),
                    Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            item.setBackground(Ui.ripple(this));
            item.setOnClickListener(v -> {
                scrollToHeading(index);
                sheet.dismiss();
            });
            list.addView(item, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sheet.show();
    }

    private void scrollToHeading(int index) {
        if (web == null) {
            return;
        }
        web.evaluateJavascript("(function(){var e=document.querySelector('[data-h=\""
                + index + "\"]');if(e){e.scrollIntoView({behavior:'smooth',block:'start'});}})()", null);
    }

    private void showFontSheet() {
        final GlassSheet sheet = new GlassSheet(this).setPaneTitle("字号");
        LinearLayout list = sheet.content();
        TextView titleView = Ui.text(this, "字号", 17, R.color.on_surface);
        titleView.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 2));
        list.addView(titleView);
        final TextView value = Ui.text(this, fontSize + " px", 17, R.color.on_surface_variant);
        value.setGravity(Gravity.CENTER);
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 14));
        row.addView(sheetButton("A-", () -> changeFont(-2, value)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(value, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        row.addView(sheetButton("A+", () -> changeFont(2, value)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        list.addView(row);
        sheet.show();
    }

    private TextView sheetButton(String label, Runnable action) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(17);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(Ui.dp(this, 48));
        view.setTextColor(Ui.color(this, R.color.primary));
        view.setBackground(Ui.ripple(this));
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private void changeFont(int delta, TextView value) {
        fontSize = Math.max(12, Math.min(34, fontSize + delta));
        value.setText(fontSize + " px");
        persist();
        applyFontSize();
    }

    /** 直接在页面里改字号，避免重载丢滚动位置。 */
    private void applyFontSize() {
        if (web == null) {
            return;
        }
        web.evaluateJavascript("document.body.style.fontSize='" + fontSize + "px';", null);
    }

    private void openExternal(String url) {
        try {
            Intent intent = new Intent(this, BrowserActivity.class);
            intent.putExtra("url", url);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    private TextView control(String label, Runnable action) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(15);
        view.setGravity(Gravity.CENTER);
        view.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        view.setBackground(Ui.ripple(this));
        view.setTextColor(Ui.color(this, R.color.on_surface));
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private void persist() {
        if (!com.h.browser.data.Prefs.readerRemember()) {
            return;
        }
        com.h.browser.data.Prefs.setReaderFont(fontSize);
        com.h.browser.data.Prefs.setReaderTheme(theme);
    }

    private void render() {
        boolean isDark = "dark".equals(theme) || ("auto".equals(theme) && dark);
        boolean paper = "paper".equals(theme);
        String bg = isDark ? "#0E1415" : paper ? "#F4EEE3" : "#F6FAFA";
        String fg = isDark ? "#DEE4E4" : paper ? "#2B2620" : "#171D1E";
        String muted = isDark ? "#BEC8C9" : paper ? "#6B5F4E" : "#3F4849";
        String link = isDark ? "#4FD8E4" : paper ? "#8A5A2B" : "#006A71";
        String page = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>"
                + "body{margin:0;padding:22px 18px 64px;background:" + bg + ";color:" + fg + ";"
                + "font-family:system-ui,-apple-system,'Noto Sans SC',sans-serif;"
                + "font-size:" + fontSize + "px;line-height:1.75;max-width:720px;margin:0 auto;"
                + "word-wrap:break-word;overflow-wrap:anywhere}"
                + "h1{font-size:1.7em;line-height:1.3;margin:.2em 0 .8em;scroll-margin-top:12px}"
                + "h2,h3{line-height:1.35;margin:1.4em 0 .5em;scroll-margin-top:12px}"
                + "p{margin:0 0 1em}"
                + "img,video,figure{max-width:100%;height:auto}"
                + "a{color:" + link + "}"
                + "blockquote{border-left:3px solid " + link + ";margin:1em 0;padding:.2em 0 .2em 1em;color:" + muted + "}"
                + "pre,code{background:" + (isDark ? "#1A2122" : "#EAF0F1") + ";border-radius:8px;"
                + "padding:2px 6px;font-size:.9em;overflow-x:auto}"
                + "table{width:100%;border-collapse:collapse}td,th{border:1px solid " + muted + ";padding:6px}"
                + "</style></head><body>" + html
                + "<script>(function(){function post(){var d=document.documentElement;"
                + "var h=d.scrollHeight-window.innerHeight;"
                + "var p=h>0?Math.min(1,Math.max(0,(window.pageYOffset||d.scrollTop||0)/h)):0;"
                + "try{HReader.scroll(Math.round(p*1000));}catch(e){}}"
                + "window.addEventListener('scroll',post,{passive:true});"
                + "window.addEventListener('resize',post,{passive:true});post();})();</script>"
                + "</body></html>";
        if (progressBar != null) {
            progressBar.setProgress(0);
        }
        web.loadDataWithBaseURL(getIntent().getStringExtra("url"), page, "text/html", "utf-8", null);
    }
}
