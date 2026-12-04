package com.h.browser.ui;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.app.WallpaperManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.adblock.AdBlock;
import com.h.browser.adblock.Subscriptions;
import com.h.browser.ai.AiChatActivity;
import com.h.browser.core.BrowserActivity;
import com.h.browser.data.Backup;
import com.h.browser.data.BackupArchive;
import com.h.browser.data.Prefs;
import com.h.browser.download.DownloadActivity;
import com.h.browser.sniffer.MediaListActivity;
import com.h.browser.sync.SyncActivity;
import com.h.browser.theme.ThemePack;
import com.h.browser.theme.ThemeStore;
import com.h.browser.userscript.CustomTheme;
import com.h.browser.userscript.UserScriptInstaller;
import com.h.browser.userscript.UserScripts;
import com.h.browser.vault.VaultActivity;
import com.h.browser.widget.BaseSearchWidget;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SettingsActivity extends AppCompatActivity {

    private static final int REQ_IMPORT_BM = 3001;
    private static final int REQ_EXPORT_BM = 3002;
    private static final int REQ_EXPORT_HISTORY = 3003;
    private static final int REQ_IMPORT_RULES = 3004;
    private static final int REQ_HOME_BG = 3005;
    private static final int REQ_EXPORT_ARCHIVE = 3006;
    private static final int REQ_IMPORT_ARCHIVE = 3007;
    private static final int REQ_SCRIPT_EDIT = 3008;
    private static final int REQ_THEME_ZIP = 3009;
    private static final int REQ_THEME_EDIT = 3010;

    /**
     * 九类设置：同一功能只出现一次。
     * 旧入口 personal / toolbar / custom 由 buildCategory() 做别名映射，不会失效。
     */
    private static final String[][] CATEGORIES = {
            {"general", "通用", "同步 浏览器标识 清除数据 密码 语言 屏幕方向 下载 AI 备份 退出清理 广告拦截 阅读",
                    "同步、下载目录、语言与数据管理"},
            {"appearance", "外观", "夜间 深色 动效 圆角 分隔线 启动画面 高对比度 工具栏 材质 模糊 菜单 莫奈",
                    "深色模式、动效、工具栏与材质"},
            {"home", "主页", "皮肤 网页主页 外观设计 快捷站点 最近访问 宫格 列数 Logo 联想 背景模糊",
                    "皮肤、快捷站点与主页布局"},
            {"search", "搜索", "搜索引擎 搜索建议 联想条数 新标签 地址栏 长按菜单",
                    "搜索引擎、搜索建议与地址栏"},
            {"privacy", "隐私", "无痕 密码 清除 跟踪 WebRTC 截图 代理",
                    "跟踪保护、指纹噪声与代理"},
            {"advanced", "高级", "翻译 嗅探 朗读 字号 边缘滑动 标签焦点 新标签位置 下拉刷新 触感",
                    "阅读、手势与标签页"},
            {"scripts", "脚本", "脚本 用户脚本 导入",
                    "安装与管理用户脚本"},
            {"experimental", "实验", "背景 调试 壁纸",
                    "背景与调试选项"},
            {"about", "关于", "版本 许可 反馈 协议 隐私政策",
                    "版本、反馈与开源许可"}
    };

    private static final String[][] SEARCH_ENGINES = Prefs.SEARCH_ENGINES;

    private interface Saver {
        void save(String value);
    }

    private interface BooleanSaver {
        void save(boolean value);
    }

    private String cat;
    private LinearLayout root;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyMonet(this);
        // 设置页可能直接从外部入口打开，先让拦截规则在后台开始解析
        AdBlock.init(this);
        cat = getIntent().getStringExtra("cat");
        root = Ui.screen(this);
        if (pref("settings_wallpaper")) {
            Bitmap blurred = GlassPage.blurred(this);
            if (blurred != null) {
                getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.BitmapDrawable(getResources(), blurred));
            } else {
                getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
                getWindow().setBackgroundDrawable(
                        new android.graphics.drawable.ColorDrawable(0x00000000));
            }
            root.setBackgroundColor(Glass.night(this) ? 0xA6000000 : 0xAAF7F7F7);
        }
        LinearLayout top;
        if ("scripts".equals(cat)) {
            android.widget.ImageButton add = new android.widget.ImageButton(this);
            add.setImageResource(R.drawable.ic_add);
            add.setBackground(Ui.ripple(this));
            add.setContentDescription("添加脚本");
            int pad = Ui.dp(this, 10);
            add.setPadding(pad, pad, pad, pad);
            add.setOnClickListener(v -> importFromClipboard());
            add.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            // 没有真正的在线更新源，去掉只会提示「已是最新」的假按钮
            top = Ui.topBar(this, labelOf(cat), add);
        } else {
            top = Ui.topBar(this, cat == null ? "设置" : labelOf(cat));
        }
        root.addView(top);

        ScrollView scroll = new ScrollView(this);
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (cat == null) {
            buildMain();
        } else {
            buildCategory(cat);
        }
        if ("custom".equals(cat) || "designer".equals(cat)) {
            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
            tabParams.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 6));
            root.addView(buildDesignerTabs(), tabParams);
        }
        Ui.enterTransition(this);
        com.h.browser.i18n.L.localize(root);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        recreate();
    }

    private static String labelOf(String key) {
        // 旧入口别名：personal / toolbar 归入外观，custom 即「外观设计」
        if ("toolbar".equals(key) || "personal".equals(key)) {
            return "外观";
        }
        if ("custom".equals(key) || "designer".equals(key)) {
            return "外观设计";
        }
        for (String[] item : CATEGORIES) {
            if (item[0].equals(key)) {
                return item[1];
            }
        }
        return "设置";
    }

    /** 分类说明文案：只认 9 个正式分类，旧别名不额外显示。 */
    private String categoryDesc(String key) {
        for (String[] item : CATEGORIES) {
            if (item[0].equals(key)) {
                return item[3];
            }
        }
        return null;
    }

    /** 设置首页每个分类的入口图标。 */
    private int catIcon(String key) {
        switch (key) {
            case "general":
                return R.drawable.ic_settings;
            case "appearance":
                return R.drawable.ic_moon;
            case "home":
                return R.drawable.ic_home;
            case "search":
                return R.drawable.ic_search;
            case "privacy":
                return R.drawable.ic_shield_check;
            case "advanced":
                return R.drawable.ic_toolbox;
            case "scripts":
                return R.drawable.ic_scripts;
            case "experimental":
                return R.drawable.ic_experimental;
            default:
                return R.drawable.ic_info;
        }
    }

    private void buildMain() {
        content.removeAllViews();

        EditText search = new EditText(this);
        search.setHint("搜索设置");
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setTextColor(Ui.color(this, R.color.on_surface));
        search.setHintTextColor(Ui.color(this, R.color.on_surface_variant));
        search.setBackground(pill());
        int hpad = Ui.dp(this, 16);
        search.setPadding(hpad, 0, hpad, 0);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        searchParams.setMargins(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        content.addView(search, searchParams);

        // 分类入口与搜索结果分开放，搜索时只切换可见性
        final LinearLayout cats = Ui.column(this);
        content.addView(cats, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final LinearLayout results = Ui.column(this);
        results.setVisibility(View.GONE);
        content.addView(results, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final List<View> rows = new ArrayList<>();
        for (String[] item : CATEGORIES) {
            final String key = item[0];
            LinearLayout row = Ui.row(this);
            row.setBackground(Ui.ripple(this));
            row.setMinimumHeight(Ui.dp(this, 68));
            row.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));

            ImageView icon = new ImageView(this);
            icon.setImageResource(catIcon(key));
            icon.setColorFilter(Ui.color(this, R.color.on_surface_variant));
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));

            LinearLayout texts = Ui.column(this);
            texts.addView(Ui.text(this, item[1], 15, R.color.on_surface));
            TextView summary = Ui.text(this, item[3], Ui.ROW_SUB, R.color.on_surface_variant);
            summary.setSingleLine(true);
            summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(summary);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            textParams.setMarginStart(Ui.dp(this, 14));
            row.addView(texts, textParams);

            ImageView chevron = new ImageView(this);
            chevron.setImageResource(R.drawable.ic_chevron);
            chevron.setColorFilter(Ui.color(this, R.color.on_surface_variant));
            row.addView(chevron, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));

            row.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)
                    .putExtra("cat", key)));
            cats.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rows.add(row);
        }

        final List<SettingEntry> entries = new ArrayList<>();
        final boolean[] indexed = {false};
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim().toLowerCase(Locale.ROOT);
                boolean empty = query.isEmpty();
                results.setVisibility(empty ? View.GONE : View.VISIBLE);
                results.removeAllViews();
                int catHits = 0;
                for (int i = 0; i < rows.size(); i++) {
                    String[] item = CATEGORIES[i];
                    boolean match = empty
                            || item[1].toLowerCase(Locale.ROOT).contains(query)
                            || item[2].toLowerCase(Locale.ROOT).contains(query)
                            || item[3].toLowerCase(Locale.ROOT).contains(query);
                    rows.get(i).setVisibility(match ? View.VISIBLE : View.GONE);
                    if (match && !empty) {
                        catHits++;
                    }
                }
                if (empty) {
                    return;
                }
                if (!indexed[0]) {
                    indexed[0] = true;
                    indexSettingEntries(entries);
                }
                if (catHits > 0) {
                    TextView head = Ui.text(SettingsActivity.this, "分类", Ui.SECTION, R.color.primary);
                    head.setPadding(Ui.dp(SettingsActivity.this, 26), Ui.dp(SettingsActivity.this, 14),
                            Ui.dp(SettingsActivity.this, 26), Ui.dp(SettingsActivity.this, 4));
                    results.addView(head);
                }
                int hits = 0;
                for (SettingEntry entry : entries) {
                    boolean match = entry.titleText.toLowerCase(Locale.ROOT).contains(query)
                            || entry.summaryText.toLowerCase(Locale.ROOT).contains(query);
                    if (!match) {
                        continue;
                    }
                    hits++;
                    detach(entry.row);
                    highlight(entry, query);
                    results.addView(entry.row, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                    if (Prefs.listDivider()) {
                        View line = Ui.divider(SettingsActivity.this);
                        int inset = Ui.dp(SettingsActivity.this, Ui.ROW_PAD_H);
                        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(SettingsActivity.this, 1) / 2));
                        params.setMargins(inset, 0, inset, 0);
                        results.addView(line, params);
                    }
                }
                if (hits == 0 && catHits == 0) {
                    TextView none = Ui.text(SettingsActivity.this, "没有匹配的设置项",
                            Ui.ROW_SUB, R.color.on_surface_variant);
                    none.setPadding(Ui.dp(SettingsActivity.this, 26), Ui.dp(SettingsActivity.this, 24),
                            Ui.dp(SettingsActivity.this, 26), Ui.dp(SettingsActivity.this, 8));
                    results.addView(none);
                }
            }
        });
    }

    /** 设置项索引：把九类页面离线构建一次，收集每一行的标题/说明，供搜索过滤与高亮。 */
    private void indexSettingEntries(List<SettingEntry> out) {
        LinearLayout scratch = Ui.column(this);
        LinearLayout backup = content;
        content = scratch;
        try {
            buildGeneral();
            buildAppearance();
            buildHomeSettings();
            buildSearchSettings();
            buildPrivacy();
            buildAdvanced();
            buildScripts();
            buildExperimental();
            buildAbout();
        } finally {
            content = backup;
        }
        for (int i = 0; i < scratch.getChildCount(); i++) {
            View child = scratch.getChildAt(i);
            if (!(child instanceof LinearLayout) || child instanceof TextView) {
                continue;
            }
            List<TextView> texts = new ArrayList<>();
            collectTexts(child, texts);
            if (texts.isEmpty()) {
                continue;
            }
            TextView title = texts.get(0);
            TextView summary = texts.size() > 1 ? texts.get(1) : null;
            String titleText = title.getText().toString().trim();
            if (titleText.isEmpty()) {
                continue;
            }
            out.add(new SettingEntry(child, title, summary, titleText,
                    summary == null ? "" : summary.getText().toString()));
        }
    }

    private void collectTexts(View view, List<TextView> out) {
        if (view instanceof TextView) {
            out.add((TextView) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectTexts(group.getChildAt(i), out);
            }
        }
    }

    private void detach(View view) {
        ViewParent parent = view.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(view);
        }
    }

    /** 搜索结果行高亮命中的标题片段。 */
    private void highlight(SettingEntry entry, String query) {
        entry.title.setText(entry.titleText);
        int index = entry.titleText.toLowerCase(Locale.ROOT).indexOf(query);
        if (index < 0) {
            return;
        }
        SpannableString text = new SpannableString(entry.titleText);
        int color = (Ui.primary(this) & 0x00FFFFFF) | 0x33000000;
        text.setSpan(new BackgroundColorSpan(color), index, index + query.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        entry.title.setText(text);
    }

    private static final class SettingEntry {
        final View row;
        final TextView title;
        final TextView summary;
        final String titleText;
        final String summaryText;

        SettingEntry(View row, TextView title, TextView summary,
                     String titleText, String summaryText) {
            this.row = row;
            this.title = title;
            this.summary = summary;
            this.titleText = titleText;
            this.summaryText = summaryText;
        }
    }

    private GradientDrawable pill() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Glass.night(this) ? 0xFF202020 : 0xFFE9E9E9);
        bg.setCornerRadius(Ui.dp(this, 20));
        return bg;
    }

    private void buildCategory(String key) {
        content.removeAllViews();
        // 分类页顶部一行说明，说明这一类里能改什么
        String desc = categoryDesc(key);
        if (desc != null) {
            TextView hint = Ui.text(this, desc, Ui.ROW_SUB, R.color.on_surface_variant);
            hint.setLineSpacing(0f, 1.35f);
            hint.setPadding(Ui.dp(this, 26), Ui.dp(this, 12),
                    Ui.dp(this, 26), Ui.dp(this, 2));
            content.addView(hint);
        }
        switch (key) {
            case "general":
                buildGeneral();
                break;
            case "appearance":
            case "personal":
            case "toolbar":
                buildAppearance();
                break;
            case "home":
                buildHomeSettings();
                break;
            case "search":
                buildSearchSettings();
                break;
            case "custom":
            case "designer":
                buildDesigner();
                break;
            case "privacy":
                buildPrivacy();
                break;
            case "advanced":
                buildAdvanced();
                break;
            case "scripts":
                buildScripts();
                break;
            case "experimental":
                buildExperimental();
                break;
            case "about":
                buildAbout();
                break;
            default:
                buildMain();
                break;
        }
        // 页面会在开关变化后反复重建，重建出来的新行也要走一遍词典
        com.h.browser.i18n.L.localize(content);
    }

    private void buildGeneral() {
        section(getString(R.string.sec_common));
        flat("同步", null, null, () -> Ui.start(this, new Intent(this, SyncActivity.class)));
        flat("浏览器标识", uaName(), null, this::uaDialog);
        flat("清除数据", null, null, this::clearData);
        // 规则在后台线程解析，先显示「正在载入规则…」，解析完再回填真实条数
        refreshAdSummaryLater(flat("广告拦截", adSummary(), null, this::adblockDialog));
        flat("网站设定", null, null, this::siteSettingsOverview);
        flat("密码管理器", null, null,
                () -> Ui.start(this, new Intent(this, VaultActivity.class)));
        flat("阅读模式", readerSummary(), null, this::readerDialog);
        flat("定制菜单", null, null, () -> MenuDefs.showEditor(this, null));
        flat("语言", languageName(), null, this::languageDialog);
        flat("AI 设置", aiSummary(), null, this::aiDialog);
        flat("屏幕方向", orientationName(), null, this::orientationDialog);
        flat("下载目录", downloadDir(), null,
                () -> info("下载目录", "下载文件保存在系统下载目录：\n" + downloadDir()
                        + "\n\n该路径由系统管理，不能在应用内修改。"));
        switchFlat("外置视频播放器", "长按媒体链接时显示「用系统播放器打开」",
                Prefs.externalPlayer(), Prefs::setExternalPlayer);
        switchFlat("启动时恢复标签", "重新打开时恢复上次的标签页与滚动位置",
                Prefs.stateRestore(), Prefs::setStateRestore);
        flat("备份与恢复", "书签/历史/设置/脚本 · 可选口令", null, this::backupDialog);

        section(getString(R.string.sec_clear_exit));
        switchFlat("清除 Cookie", "退出时清空所有站点登录状态",
                Prefs.clearCookiesOnExit(), Prefs::setClearCookiesOnExit);
        switchFlat("清除缓存", "退出时删除网页缓存与临时文件",
                Prefs.clearCacheOnExit(), Prefs::setClearCacheOnExit);
        switchFlat("清除历史", "退出时清空浏览历史记录",
                Prefs.clearHistoryOnExit(), Prefs::setClearHistoryOnExit);
    }

    private static String downloadDir() {
        return Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS).getAbsolutePath();
    }

    /** 广告拦截摘要：规则尚未解析完时不要显示「0 条规则」这种误导性文案。 */
    private String adSummary() {
        if (!AdBlock.isEnabled()) {
            return "已关闭";
        }
        int count = AdBlock.ruleCount();
        return count > 0 ? count + " 条规则" : "正在载入规则…";
    }

    /** 直接进入设置页时规则可能还没加载完，轮询几次后把条数回填到摘要行。 */
    private void refreshAdSummaryLater(final LinearLayout row) {
        if (row == null || !AdBlock.isEnabled() || AdBlock.ruleCount() > 0) {
            return;
        }
        AdBlock.init(this);
        final int[] tries = {0};
        final Runnable[] task = new Runnable[1];
        task[0] = () -> {
            int count = AdBlock.ruleCount();
            if (count > 0) {
                ViewGroup texts = row.getChildAt(0) instanceof ViewGroup
                        ? (ViewGroup) row.getChildAt(0) : null;
                if (texts != null && texts.getChildCount() > 1
                        && texts.getChildAt(1) instanceof TextView) {
                    ((TextView) texts.getChildAt(1)).setText(count + " 条规则");
                }
                return;
            }
            if (tries[0]++ < 10) {
                row.postDelayed(task[0], 400);
            }
        };
        row.postDelayed(task[0], 400);
    }

    private String skinSummary() {
        String name = com.h.browser.i18n.L.t(Skins.current().name);
        if (new File(getFilesDir(), "home_bg.jpg").exists()) {
            return name + " · " + com.h.browser.i18n.L.t("自定义图片背景");
        }
        return Prefs.get().getInt("home_bg", 0) != 0
                ? name + " · " + com.h.browser.i18n.L.t("自定义背景色") : name;
    }

    private String searchSummary() {
        String current = Prefs.searchEngine();
        for (String[] engine : SEARCH_ENGINES) {
            if (engine[1].equals(current)) {
                return engine[0];
            }
        }
        return com.h.browser.i18n.L.t("自定义模板");
    }

    private String readerSummary() {
        String theme = Prefs.readerTheme();
        String label = "auto".equals(theme) ? "跟随系统"
                : "light".equals(theme) ? "浅色" : "dark".equals(theme) ? "深色" : "纸白";
        return Prefs.readerFont() + "px · " + com.h.browser.i18n.L.t(label);
    }

    private void readerDialog() {
        final int[] sizes = {16, 18, 20, 22, 24};
        int checked = 1;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == Prefs.readerFont()) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("默认字号")
                .setSingleChoiceItems(new String[]{"16", "18", "20", "22", "24"}, checked,
                        (dialog, which) -> {
                            dialog.dismiss();
                            Prefs.setReaderFont(sizes[which]);
                            readerThemeDialog();
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void readerThemeDialog() {
        final String[] tags = {"auto", "light", "dark", "paper"};
        final String[] labels = {"跟随系统", "浅色", "深色", "纸白"};
        int checked = Arrays.asList(tags).indexOf(Prefs.readerTheme());
        new MaterialAlertDialogBuilder(this)
                .setTitle("阅读背景")
                .setSingleChoiceItems(labels, Math.max(checked, 0), (dialog, which) -> {
                    dialog.dismiss();
                    Prefs.setReaderTheme(tags[which]);
                    toast("阅读模式设置已更新");
                })
                .setPositiveButton("记住上次", (d, w) -> {
                    Prefs.setReaderRemember(!Prefs.readerRemember());
                    toast(Prefs.readerRemember() ? "已开启记住上次" : "已关闭记住上次");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void section(String label) {
        content.addView(Ui.section(this, label));
    }

    /** 重建设置页：先预涂目标底色再淡出，消除重建白闪。 */
    private void recreateSmooth() {
        ThemeSwap.prepare(this);
        // 预涂底色后直接重建；decor 淡出会让重建后的窗口停留在旧帧
        recreate();
    }

    /** 主页布局类设置变更计数，浏览器 onResume 据此重渲染网页主页。 */
    private void bumpHomeLayout() {
        int version = Prefs.get().getInt("home_layout_version", 0) + 1;
        Prefs.get().edit().putInt("home_layout_version", version).apply();
    }

    /** 主页预览卡：抽象展示当前皮肤、材质与工具栏形态。 */
    private void addHomePreview() {
        FrameLayout preview = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFBFE3E3, 0xFFE6F1F0, 0xFFF5EEE5});
        bg.setCornerRadius(Ui.dp(this, Ui.R_LG));
        bg.setStroke(Math.max(1, Ui.dp(this, 1)),
                Glass.night(this) ? 0x22FFFFFF : 0x33000000);
        preview.setBackground(bg);
        if (pref("settings_wallpaper")) {
            try {
                android.graphics.drawable.Drawable wp =
                        android.app.WallpaperManager.getInstance(this).getDrawable();
                if (wp != null) {
                    android.widget.ImageView wallpaper = new android.widget.ImageView(this);
                    wallpaper.setImageDrawable(wp);
                    wallpaper.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    wallpaper.setClipToOutline(true);
                    G2Path.applyOutline(wallpaper, Ui.dp(this, Ui.R_LG), 0f);
                    preview.addView(wallpaper, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                }
            } catch (Throwable ignored) {
            }
        }

        LinearLayout mini = new LinearLayout(this);
        mini.setOrientation(LinearLayout.VERTICAL);
        mini.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        if (Glass.enabled() && android.os.Build.VERSION.SDK_INT >= 26) {
            GlassDrawable miniGlass = new GlassDrawable(getWindow(), true, Ui.R_MD, Glass.curve());
            miniGlass.setDrawShadow(false);
            mini.setBackground(miniGlass);
        } else {
            mini.setBackground(Glass.panel(this, Ui.R_MD));
        }
        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(Glass.night(this) ? 0xCC2A3031 : 0xCCEFEFEF);
        pillBg.setCornerRadius(Ui.dp(this, Ui.R_SM));
        pill.setBackground(pillBg);
        pill.addView(Ui.text(this, "主页", Ui.ROW_SUB, R.color.on_surface));
        mini.addView(pill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 28)));
        LinearLayout nav = Ui.row(this);
        nav.setGravity(Gravity.CENTER);
        int[] icons = {R.drawable.ic_back, R.drawable.ic_forward, R.drawable.ic_home,
                R.drawable.ic_tabs_count, R.drawable.ic_menu};
        for (int i = 0; i < icons.length; i++) {
            android.widget.ImageView icon = new android.widget.ImageView(this);
            icon.setImageResource(icons[i]);
            icon.setColorFilter(androidx.core.content.ContextCompat.getColor(
                    this, R.color.on_surface));
            LinearLayout holder = new LinearLayout(this);
            holder.setGravity(Gravity.CENTER);
            holder.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
            nav.addView(holder, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        LinearLayout.LayoutParams navParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 32));
        navParams.topMargin = Ui.dp(this, 6);
        mini.addView(nav, navParams);

        FrameLayout.LayoutParams miniParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        miniParams.setMargins(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 18));
        preview.addView(mini, miniParams);

        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 190));
        previewParams.setMargins(Ui.dp(this, 14), Ui.dp(this, 12),
                Ui.dp(this, 14), Ui.dp(this, 10));
        content.addView(preview, previewParams);
    }

    /** 主页：皮肤、网页主页、布局与主页级行为；「外观设计」以二级入口保留原定制页。 */
    private void buildHomeSettings() {
        addHomePreview();
        section(getString(R.string.sec_home_look));
        flat("主页皮肤", skinSummary(), null, this::skinDialog);
        flat("外观设计", "Logo、搜索框、背景、主题包与自定义 CSS / JS", null,
                () -> Ui.start(this, new Intent(this, SettingsActivity.class)
                        .putExtra("cat", "designer")));
        switchFlat("使用网页主页", "用网页渲染主页，关闭后回到原生 Logo + 胶囊",
                Prefs.homeWebView(), value -> {
                    Prefs.setHomeWebView(value);
                    recreateSmooth();
                });
        switchFlat("首页快捷站点", "按历史生成常用站点宫格，长按宫格可编辑",
                Prefs.homeQuick(), value -> {
                    Prefs.setHomeQuick(value);
                    bumpHomeLayout();
                    buildCategory("home");
                });
        switchFlat("最近访问", "在宫格下方显示最近访问的站点胶囊",
                Prefs.homeRecent(), value -> {
                    Prefs.setHomeRecent(value);
                    bumpHomeLayout();
                    buildCategory("home");
                });

        section(getString(R.string.sec_layout));
        flat("宫格列数", Prefs.homeColumns() + " 列", null,
                () -> homeLayoutChoice("宫格列数", new String[]{"4 列", "5 列", "6 列"},
                        new int[]{4, 5, 6}, Prefs.homeColumns(), Prefs::setHomeColumns));
        flat("最近访问条数", Prefs.homeRecentCount() + " 个", null,
                () -> homeLayoutChoice("最近访问条数", new String[]{"4 个", "6 个", "8 个"},
                        new int[]{4, 6, 8}, Prefs.homeRecentCount(),
                        Prefs::setHomeRecentCount));
        flat("Logo 样式", logoStyleName(), null, this::logoStyleDialog);
        slider("背景模糊", 0, 24, Prefs.homeBgBlur(), "dp", "home_bg_blur");

        section(getString(R.string.sec_home_behavior));
        switchFlat("主页搜索联想", "主页搜索框展开 Bing 联想词（与地址栏搜索建议相互独立）",
                Prefs.homeSuggest(), value -> {
                    Prefs.setHomeSuggest(value);
                    bumpHomeLayout();
                });
        switchFlat("标签页网格", "以缩略图预览所有标签", Prefs.tabsGrid(), Prefs::setTabsGrid);
    }

    /** 外观：深色模式、动效与视觉规范、工具栏、材质。 */
    private void buildAppearance() {
        section(getString(R.string.sec_dark_mode));
        flat("界面主题", themeName(), null, this::themeDialog);
        flat("网页深色", webDarkName(), null, this::webDarkDialog);
        final LinearLayout[] timeRows = new LinearLayout[2];
        switchFlat("定时切换", "按起止时间自动进入深色（仅在启动时判定）",
                Prefs.darkSchedule(), value -> {
                    Prefs.setDarkSchedule(value);
                    Prefs.get().edit().putInt("theme_mode", 0).apply();
                    boolean night = Prefs.inDarkWindow();
                    ThemeSwap.prepare(this, night);
                    AppCompatDelegate.setDefaultNightMode(
                            value ? (night ? AppCompatDelegate.MODE_NIGHT_YES
                                    : AppCompatDelegate.MODE_NIGHT_NO)
                                    : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                    // 定时关闭时起止时间不该还能点
                    dimTimeRows(value, timeRows);
                });
        timeRows[0] = flat("深色开始", timeLabel(Prefs.darkStart()), null, () -> {
            if (Prefs.darkSchedule()) {
                timeDialog(true);
            }
        });
        timeRows[1] = flat("深色结束", timeLabel(Prefs.darkEnd()), null, () -> {
            if (Prefs.darkSchedule()) {
                timeDialog(false);
            }
        });
        dimTimeRows(Prefs.darkSchedule(), timeRows);

        section(getString(R.string.sec_motion));
        flat("动效强度", motionName(), null, this::motionDialog);
        flat("界面圆角", Prefs.uiRadius() + "dp", null, this::radiusDialog);
        flat("工具栏图标大小", Prefs.toolbarIconScale() + "%", null, this::iconScaleDialog);
        switchFlat("列表分隔线", "设置与列表行之间显示细分隔线",
                Prefs.listDivider(), value -> {
                    Prefs.setListDivider(value);
                    recreateSmooth();
                });
        flat("启动画面", Prefs.splashStyle() == 1 ? "纯色" : "Logo", null, this::splashDialog);
        switchFlat("高对比度", "加深描边与次要文字，提升可读性",
                Prefs.highContrast(), value -> {
                    Prefs.setHighContrast(value);
                    recreateSmooth();
                });
        if (Build.VERSION.SDK_INT >= 31) {
            switchFlat("莫奈取色", "跟随系统壁纸生成强调色（Android 12+）",
                    Prefs.monet(), value -> {
                        Prefs.setMonet(value);
                        recreateSmooth();
                    });
        } else {
            flat("莫奈取色", "需要 Android 12 及以上", null, null);
        }

        section(getString(R.string.sec_toolbar));
        flat("按钮顺序", "选择底部工具栏显示的按钮", null, this::toolbarDialog);
        flat("工具栏边距", Glass.toolbarMargin() + "dp", null,
                () -> choiceDialog("工具栏边距",
                        new String[]{"0dp", "8dp", "12dp", "16dp", "20dp"},
                        new int[]{0, 8, 12, 16, 20}, "toolbar_margin", 16));
        switchFlat("底栏自动隐藏", "向下滚动页面时收起底栏",
                Prefs.barAutoHide(), value -> setPref("bar_autohide", value));
        switchFlat("沉浸悬浮工具栏", "底栏以玻璃面板悬浮在页面之上",
                pref("floating_toolbar", true), value -> {
                    setPref("floating_toolbar", value);
                    recreateSmooth();
                });

        section(getString(R.string.sec_material));
        switchFlat("模糊效果", "为菜单、悬浮工具栏与页面顶部启用玻璃模糊",
                Glass.enabled(), value -> {
                    setPref("glass", value);
                    recreateSmooth();
                });
        flat("模糊半径", Glass.radius() + "dp", null, () -> choiceDialog("模糊半径",
                new String[]{"12dp", "18dp", "24dp", "32dp", "40dp"},
                new int[]{12, 18, 24, 32, 40}, "glass_radius", 24));
        switchFlat("底栏模糊垫层", "底栏外溢的柔和模糊过渡",
                pref("progressive_blur", true),
                value -> setPref("progressive_blur", value));
        flat("菜单样式", Glass.menuSimple() ? "简约" : "完整", null,
                () -> choiceDialog("菜单样式", new String[]{"完整", "简约"},
                        new int[]{0, 1}, "menu_style", 0));
        flat("材质样式", Glass.materialLabel(), null,
                () -> choiceDialog("材质样式",
                        new String[]{"柔光玻璃", "磨砂", "液态玻璃", "纯色"},
                        new int[]{0, 1, 2, 3}, "glass_style", 0));
        slider("外层圆角", 24, 48, Glass.outerRadius(), "dp", "glass_outer_radius");
        slider("G2 曲线", 0, 100, Glass.curve(), "%", "glass_curve");
        slider("地址框上方间距", 0, 20, Glass.addressGap(), "dp", "glass_gap");
    }

    /** 搜索：搜索引擎、联想条数与地址栏行为。 */
    private void buildSearchSettings() {
        section("搜索行为");
        flat("默认搜索引擎", searchSummary(), null, this::searchEngineDialog);
        switchFlat("搜索建议", "输入网址或关键词时显示联想词", Prefs.searchSuggest(),
                Prefs::setSearchSuggest);
        flat("联想条数", Prefs.searchSuggestCount() + " 条", null,
                () -> choiceDialog("联想条数", new String[]{"4 条", "6 条", "8 条"},
                        new int[]{4, 6, 8}, "search_suggest_count", 8));
        switchFlat("新标签打开搜索结果", "提交搜索时在新标签打开结果页",
                Prefs.searchNewTab(), Prefs::setSearchNewTab);

        section(getString(R.string.sec_address_bar));
        switchFlat("地址栏置顶", "地址栏显示在页面顶部，工具栏仍在底部",
                Prefs.addressTop(), value -> {
                    Prefs.setAddressTop(value);
                    recreateSmooth();
                });
        flat("长按菜单项", addressMenuSummary(), null, this::addressMenuDialog);
    }

    private String logoStyleName() {
        return Prefs.homeLogoStyle() == 1 ? "纯色" : Prefs.homeLogoStyle() == 2
                ? "文字（" + Prefs.homeLogoText() + "）" : "渐变";
    }

    /** 主页布局类单选：选中后递增布局版本，浏览器回到前台即重载主页。 */
    private void homeLayoutChoice(String title, String[] labels, int[] values, int current,
            final IntSaver saver) {
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                checked = i;
            }
        }
        sheetChoice(title, labels, checked, which -> {
            saver.save(values[which]);
            bumpHomeLayout();
            buildCategory("home");
        });
    }

    /** 整数设置写入器。 */
    private interface IntSaver {
        void save(int value);
    }

    private void logoStyleDialog() {
        sheetChoice("Logo 样式", new String[]{"渐变", "纯色", "文字"},
                Prefs.homeLogoStyle(), which -> {
                    Prefs.setHomeLogoStyle(which);
                    bumpHomeLayout();
                    if (which == 2) {
                        inputDialog("Logo 文字", Prefs.homeLogoText(), value -> {
                            Prefs.setHomeLogoText(value);
                            bumpHomeLayout();
                            buildCategory("home");
                        });
                    } else {
                        buildCategory("home");
                    }
                });
    }

    private String webDarkName() {
        int mode = Prefs.webDarkMode();
        return mode == 2 ? "强制开启" : mode == 1 ? "跟随界面" : "关闭";
    }

    private void webDarkDialog() {
        sheetChoice("网页深色", new String[]{"关闭", "跟随界面", "强制开启"},
                Prefs.webDarkMode(), which -> {
                    Prefs.setWebDarkMode(which);
                    buildCategory("appearance");
                });
    }

    private String motionName() {
        int scale = Prefs.motionScale();
        return scale <= 0 ? "关闭" : scale < 90 ? "精简" : scale > 110 ? "舒缓" : "标准";
    }

    private void motionDialog() {
        final int[] values = {0, 70, 100, 130};
        final String[] labels = {"关闭", "精简 0.7×", "标准 1.0×", "舒缓 1.3×"};
        int checked = 2;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == Prefs.motionScale()) {
                checked = i;
            }
        }
        sheetChoice("动效强度", labels, checked, which -> {
            Prefs.setMotionScale(values[which]);
            buildCategory("appearance");
        });
    }

    private void radiusDialog() {
        final int[] values = {16, 24, 32};
        int checked = Prefs.uiRadius() == 16 ? 0 : Prefs.uiRadius() == 32 ? 2 : 1;
        sheetChoice("界面圆角", new String[]{"小 16dp", "中 24dp", "大 32dp"}, checked, which -> {
            Prefs.setUiRadius(values[which]);
            recreateSmooth();
        });
    }

    private void iconScaleDialog() {
        final int[] values = {90, 100, 110};
        int checked = Prefs.toolbarIconScale() == 90 ? 0
                : Prefs.toolbarIconScale() == 110 ? 2 : 1;
        sheetChoice("工具栏图标大小", new String[]{"小 90%", "标准 100%", "大 110%"},
                checked, which -> {
                    Prefs.setToolbarIconScale(values[which]);
                    recreateSmooth();
                });
    }

    private void splashDialog() {
        sheetChoice("启动画面", new String[]{"Logo", "纯色"}, Prefs.splashStyle(), which -> {
            Prefs.setSplashStyle(which);
            buildCategory("appearance");
            toast("下次启动生效");
        });
    }

    private static String timeLabel(int minutes) {
        return String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private void timeDialog(final boolean start) {
        int minutes = start ? Prefs.darkStart() : Prefs.darkEnd();
        new android.app.TimePickerDialog(this, (view, hour, minute) -> {
            if (start) {
                Prefs.setDarkStart(hour * 60 + minute);
            } else {
                Prefs.setDarkEnd(hour * 60 + minute);
            }
            buildCategory("appearance");
        }, minutes / 60, minutes % 60, true).show();
    }

    private String addressMenuSummary() {
        Set<String> ids = new HashSet<>(Arrays.asList(Prefs.addressMenuItems().split(",")));
        String[] names = {"粘贴并前往", "复制网址", "扫二维码", "刷新页面", "切换搜索引擎"};
        String[] keys = {"paste", "copy", "qr", "refresh", "engine"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < keys.length; i++) {
            if (ids.contains(keys[i])) {
                if (sb.length() > 0) {
                    sb.append("、");
                }
                sb.append(names[i]);
            }
        }
        return sb.length() == 0 ? "未选择任何项" : sb.toString();
    }

    private void addressMenuDialog() {
        final String[] keys = {"paste", "copy", "qr", "refresh", "engine"};
        final String[] names = {"粘贴并前往", "复制网址", "扫二维码", "刷新页面", "切换搜索引擎"};
        Set<String> saved = new HashSet<>(Arrays.asList(Prefs.addressMenuItems().split(",")));
        final boolean[] checked = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) {
            checked[i] = saved.contains(keys[i]);
        }
        new MaterialAlertDialogBuilder(this).setTitle("地址栏长按菜单项")
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) ->
                        checked[which] = isChecked)
                .setPositiveButton("保存", (dialog, which) -> {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < keys.length; i++) {
                        if (!checked[i]) {
                            continue;
                        }
                        if (sb.length() > 0) {
                            sb.append(',');
                        }
                        sb.append(keys[i]);
                    }
                    Prefs.setAddressMenuItems(sb.toString());
                    buildCategory("search");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void slider(String title, final int min, final int max, int value,
                        final String suffix, final String key) {
        LinearLayout block = Ui.column(this);
        block.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 4));
        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, title, 14, R.color.on_surface),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView current = Ui.text(this, value + suffix, 14, R.color.primary);
        head.addView(current);
        block.addView(head);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                current.setText((min + progress) + suffix);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                Prefs.get().edit().putInt(key, min + seekBar.getProgress()).apply();
            }
        });
        block.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(block, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void siteSettingsOverview() {
        java.util.TreeSet<String> hosts = new java.util.TreeSet<>();
        for (String key : Prefs.get().getAll().keySet()) {
            if (!key.startsWith("site_") || key.length() <= 5) {
                continue;
            }
            String rest = key.substring(5);
            int underscore = rest.indexOf('_');
            if (underscore > 0) {
                hosts.add(rest.substring(underscore + 1));
            }
        }
        if (hosts.isEmpty()) {
            info("网站设定", "还没有站点自定义。\n\n浏览网页时打开菜单 →「网站设定」，"
                    + "可对当前站点单独设置 JavaScript、加载图片、桌面版网页与广告拦截。");
            return;
        }
        final String[] items = hosts.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("网站设定")
                .setItems(items, (d, which) -> new MaterialAlertDialogBuilder(this)
                        .setTitle(items[which])
                        .setMessage("清除该站点的全部自定义设定？")
                        .setPositiveButton("清除", (d2, w2) -> {
                            String host = items[which];
                            Prefs.get().edit()
                                    .remove("site_js_" + host)
                                    .remove("site_img_" + host)
                                    .remove("site_ua_" + host)
                                    .remove("site_ad_" + host).apply();
                            toast("已清除");
                            buildCategory("general");
                        })
                        .setNegativeButton("取消", null)
                        .show())
                .setNegativeButton("关闭", null)
                .show();
    }

    private void buildPrivacy() {
        flat("隐私报告", "拦截、指纹读取、权限请求与保护状态", null, () ->
                startActivity(new Intent(this, BrowserActivity.class)
                        .setAction(Intent.ACTION_VIEW).setData(Uri.parse("v://privacy"))));
        switchFlat("不跟踪", "发送 DNT / GPC 隐私信号",
                com.h.browser.privacy.PrivacyPrefs.dnt(),
                value -> com.h.browser.privacy.PrivacyPrefs.setDnt(value));
        switchFlat("禁用 WebRTC", "阻止网页通过 WebRTC 获取真实 IP",
                com.h.browser.privacy.PrivacyPrefs.blockWebRtc(),
                value -> com.h.browser.privacy.PrivacyPrefs.setBlockWebRtc(value));
        switchFlat("清理跟踪参数", "剥离 utm、fbclid 等参数，保留登录回调",
                com.h.browser.privacy.PrivacyPrefs.stripTracking(),
                value -> com.h.browser.privacy.PrivacyPrefs.setStripTracking(value));
        switchFlat("仅 HTTPS", "HTTP 页面自动升级，失败可手动继续",
                com.h.browser.privacy.PrivacyPrefs.httpsOnly(),
                value -> com.h.browser.privacy.PrivacyPrefs.setHttpsOnly(value));
        switchFlat("阻止第三方 Cookie", "可能影响部分站点的登录与嵌入内容",
                com.h.browser.privacy.PrivacyPrefs.blockThirdPartyCookies(),
                value -> com.h.browser.privacy.PrivacyPrefs.setBlockThirdPartyCookies(value));
        final boolean fp = com.h.browser.privacy.PrivacyPrefs.fingerprintMaster();
        switchFlat("指纹保护",
                fp ? "Canvas/WebGL/Audio/字体加入噪声（实验）"
                        : "总开关已关闭，下列细分项暂不生效",
                fp, value -> {
                    setPref("privacy_fp", value);
                    buildCategory("privacy");
                });
        LinearLayout fpCanvas = switchFlat("Canvas 指纹噪声", "对绘图读取加入每站点微噪声",
                pref("privacy_fp_canvas", true),
                value -> setPref("privacy_fp_canvas", value));
        LinearLayout fpWebgl = switchFlat("WebGL 指纹噪声", "泛化显卡厂商与渲染器信息",
                pref("privacy_fp_webgl", true),
                value -> setPref("privacy_fp_webgl", value));
        LinearLayout fpAudio = switchFlat("Audio 指纹噪声", "对音频处理输出加入听不见的噪声",
                pref("privacy_fp_audio", true),
                value -> setPref("privacy_fp_audio", value));
        LinearLayout fpFonts = switchFlat("字体指纹干扰", "降低通过文字测量枚举本机字体的准确性",
                pref("privacy_fp_fonts", true),
                value -> setPref("privacy_fp_fonts", value));
        if (!fp) {
            for (LinearLayout row : new LinearLayout[]{fpCanvas, fpWebgl, fpAudio, fpFonts}) {
                row.setAlpha(0.45f);
                row.setOnClickListener(null);
                row.setClickable(false);
            }
        }
        flat("指纹豁免站点", fingerprintExemptSummary(), null, this::fingerprintExemptionsDialog);
        flat("证书例外", sslSummary(), null, this::sslExceptionsDialog);
        flat("无痕独立存储", BrowserActivity.incognitoProfileSupported()
                        ? "系统 WebView 支持独立 Cookie 与存储" : "当前系统 WebView 不支持独立存储",
                null, () -> info("无痕独立存储", BrowserActivity.incognitoProfileSupported()
                        ? "无痕标签使用独立 Profile，与普通标签的 Cookie、缓存完全隔离；"
                        + "关闭最后一个无痕标签后会清空这些数据。"
                        : "当前系统 WebView 不支持多 Profile，无痕标签与普通标签共享 Cookie。"
                        + "升级系统 WebView 后可获得独立存储。"));
        flat("代理服务器", proxySummary(), null, this::proxyDialog);
        switchFlat("禁止无痕截图", "无痕模式激活时阻止截屏与最近任务预览",
                Prefs.incognitoSecure(), Prefs::setIncognitoSecure);
    }

    private String sslSummary() {
        int count = com.h.browser.privacy.SslExceptionStore.hosts().size();
        return count == 0 ? "没有已接受的证书例外" : count + " 个站点";
    }

    private void sslExceptionsDialog() {
        final java.util.List<String> hosts = com.h.browser.privacy.SslExceptionStore.hosts();
        if (hosts.isEmpty()) {
            toast("没有已接受的证书例外");
            return;
        }
        final String[] items = hosts.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle("证书例外")
                .setItems(items, (dialog, which) -> {
                    final String host = items[which];
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(host)
                            .setMessage("移除后再次访问会重新询问证书。")
                            .setPositiveButton("移除", (d, w) -> {
                                com.h.browser.privacy.SslExceptionStore.remove(host);
                                buildCategory("privacy");
                            })
                            .setNegativeButton("取消", null)
                            .show();
                })
                .setPositiveButton("全部清除", (d, w) -> {
                    com.h.browser.privacy.SslExceptionStore.clearAll();
                    buildCategory("privacy");
                    toast("已清除证书例外");
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private String fingerprintExemptSummary() {
        java.util.Set<String> hosts = com.h.browser.privacy.PrivacyPrefs.fingerprintExemptions();
        if (hosts.isEmpty()) {
            return "未豁免任何站点";
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (String host : hosts) {
            if (i++ > 0) {
                sb.append("、");
            }
            sb.append(host);
            if (i >= 3) {
                sb.append(" 等 ").append(hosts.size()).append(" 个");
                break;
            }
        }
        return sb.toString();
    }

    private String proxySummary() {
        if (!com.h.browser.privacy.PrivacyPrefs.proxyEnabled()) {
            String err = com.h.browser.net.WebViewProxy.lastError();
            return err == null ? "未启用（HTTP/HTTPS）" : "未启用 · " + err;
        }
        String type = com.h.browser.privacy.PrivacyPrefs.proxyType();
        String summary = "已启用 · " + ("socks5".equals(type) ? "SOCKS5 · " : "HTTP · ")
                + com.h.browser.privacy.PrivacyPrefs.proxyHost()
                + ":" + com.h.browser.privacy.PrivacyPrefs.proxyPort();
        int relay = com.h.browser.net.Socks5Relay.port();
        if ("socks5".equals(type) && relay > 0) {
            summary = summary + " · 中转 " + relay;
        }
        String err = com.h.browser.net.WebViewProxy.lastError();
        return err == null ? summary : summary + " · " + err;
    }

    private void fingerprintExemptionsDialog() {
        final java.util.List<String> items = new ArrayList<>(
                com.h.browser.privacy.PrivacyPrefs.fingerprintExemptions());
        items.add("＋ 添加豁免站点");
        new MaterialAlertDialogBuilder(this)
                .setTitle("指纹豁免站点")
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    if (which == items.size() - 1) {
                        addFingerprintExemption();
                        return;
                    }
                    String host = items.get(which);
                    new MaterialAlertDialogBuilder(this).setTitle(host)
                            .setMessage("移除该站点的指纹豁免？")
                            .setPositiveButton("移除", (d2, w2) -> {
                                java.util.Set<String> hosts =
                                        com.h.browser.privacy.PrivacyPrefs.fingerprintExemptions();
                                hosts.remove(host);
                                com.h.browser.privacy.PrivacyPrefs.setFingerprintExemptions(hosts);
                                buildCategory("privacy");
                            })
                            .setNegativeButton("取消", null)
                            .show();
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void addFingerprintExemption() {
        EditText input = new EditText(this);
        input.setHint("example.com");
        input.setSingleLine(true);
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        wrapper.addView(input);
        new MaterialAlertDialogBuilder(this).setTitle("添加豁免站点")
                .setView(wrapper)
                .setPositiveButton("添加", (d, w) -> {
                    String host = input.getText().toString().trim()
                            .toLowerCase(java.util.Locale.US);
                    if (host.isEmpty()) {
                        return;
                    }
                    java.util.Set<String> hosts =
                            com.h.browser.privacy.PrivacyPrefs.fingerprintExemptions();
                    hosts.add(host);
                    com.h.browser.privacy.PrivacyPrefs.setFingerprintExemptions(hosts);
                    buildCategory("privacy");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void proxyDialog() {
        LinearLayout form = Ui.column(this);
        int pad = Ui.dp(this, 20);
        form.setPadding(pad, Ui.dp(this, 8), pad, 0);
        EditText host = new EditText(this);
        host.setHint("代理主机，如 127.0.0.1");
        host.setSingleLine(true);
        host.setText(com.h.browser.privacy.PrivacyPrefs.proxyHost());
        EditText port = new EditText(this);
        port.setHint("端口，如 7890");
        port.setInputType(InputType.TYPE_CLASS_NUMBER);
        port.setSingleLine(true);
        int currentPort = com.h.browser.privacy.PrivacyPrefs.proxyPort();
        if (currentPort > 0) {
            port.setText(String.valueOf(currentPort));
        }
        EditText user = new EditText(this);
        user.setHint("用户名（可选）");
        user.setSingleLine(true);
        user.setText(com.h.browser.privacy.PrivacyPrefs.proxyUser());
        EditText pass = new EditText(this);
        pass.setHint("密码（可选，加密保存）");
        pass.setSingleLine(true);
        pass.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setText(com.h.browser.privacy.PrivacyPrefs.proxyPass());
        SwitchCompat socks5 = Ui.toggle(this,
                "socks5".equals(com.h.browser.privacy.PrivacyPrefs.proxyType()));
        socks5.setText("类型：SOCKS5（关闭则为 HTTP 代理）");
        socks5.setTextSize(15);
        socks5.setTextColor(Ui.color(this, R.color.on_surface));
        form.addView(host);
        form.addView(port);
        form.addView(socks5);
        form.addView(user);
        form.addView(pass);
        int relayPort = com.h.browser.net.Socks5Relay.port();
        String status = relayPort > 0 ? "中转运行中 · 127.0.0.1:" + relayPort : "中转未运行";
        final TextView testRow = Ui.text(this, "HTTP 代理：认证只在挑战主机等于代理主机时提交。"
                + "SOCKS5：经本地 127.0.0.1 中转转发到上游，认证由中转完成。"
                + "\n" + status + "\n点此测试代理端口连通性", 12, R.color.primary);
        testRow.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        testRow.setOnClickListener(v -> {
            String h = host.getText().toString().trim();
            int portValue = 0;
            try {
                portValue = Integer.parseInt(port.getText().toString().trim());
            } catch (Throwable ignored) {
            }
            if (h.isEmpty() || portValue <= 0 || portValue > 65535) {
                toast("请先填写有效的主机与端口");
                return;
            }
            testRow.setText("正在连接 " + h + ":" + portValue + " …");
            testProxy(h, portValue, testRow);
        });
        form.addView(testRow);
        new MaterialAlertDialogBuilder(this).setTitle("代理服务器")
                .setView(form)
                .setPositiveButton("保存并应用", (d, w) -> {
                    String h = host.getText().toString().trim();
                    int portValue = 0;
                    try {
                        portValue = Integer.parseInt(port.getText().toString().trim());
                    } catch (Throwable ignored) {
                    }
                    boolean enabled = !h.isEmpty() && portValue > 0 && portValue <= 65535;
                    com.h.browser.privacy.PrivacyPrefs.setProxy(enabled,
                            socks5.isChecked() ? "socks5" : "http", h, portValue,
                            user.getText().toString().trim(), pass.getText().toString());
                    com.h.browser.net.WebViewProxy.apply();
                    String err = com.h.browser.net.WebViewProxy.lastError();
                    toast(err != null ? err : enabled ? "代理已启用" : "代理未启用：主机或端口无效");
                    buildCategory("privacy");
                })
                .setNeutralButton("停用", (d, w) -> {
                    com.h.browser.privacy.PrivacyPrefs.setProxy(false,
                            com.h.browser.privacy.PrivacyPrefs.proxyHost(),
                            com.h.browser.privacy.PrivacyPrefs.proxyPort(),
                            com.h.browser.privacy.PrivacyPrefs.proxyUser(),
                            com.h.browser.privacy.PrivacyPrefs.proxyPass());
                    com.h.browser.net.WebViewProxy.apply();
                    toast("代理已停用");
                    buildCategory("privacy");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void testProxy(final String host, final int port, final TextView output) {
        new Thread(() -> {
            String result;
            long start = System.currentTimeMillis();
            try (java.net.Socket socket = new java.net.Socket()) {
                socket.connect(new java.net.InetSocketAddress(host, port), 5000);
                result = "连接成功 · " + (System.currentTimeMillis() - start) + "ms";
            } catch (Throwable t) {
                String message = t.getMessage();
                result = "连接失败：" + (message == null || message.isEmpty() ? t.toString() : message);
            }
            final String text = result;
            runOnUiThread(() -> {
                output.setText(text);
                toast(text);
            });
        }, "proxy-test").start();
    }

    private void buildAdvanced() {
        section(getString(R.string.sec_reading_media));
        String trans = Prefs.transUrl().isEmpty()
                ? "未设置（LibreTranslate / OpenAI 兼容）" : Prefs.transUrl();
        flat("翻译接口", trans, null, this::transDialog);
        switchFlat("自动展示嗅探按钮", "页面出现可播放媒体时提示",
                pref("auto_sniff", true), value -> setPref("auto_sniff", value));
        flat("字号", Prefs.fontZoom() + "%", null, this::zoomDialog);
        flat("朗读语速", Prefs.ttsSpeed() + "×", null, () -> {
            final String[] labels = {"0.75×", "1×", "1.25×", "1.5×", "2×"};
            final float[] values = {0.75f, 1f, 1.25f, 1.5f, 2f};
            int checked = 1;
            for (int i = 0; i < values.length; i++) {
                if (Math.abs(values[i] - Prefs.ttsSpeed()) < 0.01f) {
                    checked = i;
                }
            }
            new MaterialAlertDialogBuilder(this)
                    .setTitle("朗读语速")
                    .setSingleChoiceItems(labels, checked, (d, which) -> {
                        Prefs.setTtsSpeed(values[which]);
                        d.dismiss();
                        buildCategory("advanced");
                    })
                    .show();
        });

        section(getString(R.string.sec_gesture));
        switchFlat("下拉刷新", "在页面顶部下拉时刷新网页",
                Prefs.pullRefresh(), Prefs::setPullRefresh);
        flat("边缘滑动", edgeModeName(), null, this::edgeModeDialog);
        switchFlat("触感反馈", "菜单、标签切换与长按操作时轻微振动",
                Prefs.haptics(), Prefs::setHaptics);
        switchFlat("双击返回退出", "没有可返回页面时，连按两次返回才退出",
                Prefs.backTwiceExit(), Prefs::setBackTwiceExit);

        section(getString(R.string.sec_tabs));
        flat("关闭标签后聚焦", closeFocusName(), null, () -> choiceDialog("关闭标签后聚焦",
                new String[]{"上一个标签", "右侧标签", "左侧标签"},
                new int[]{0, 1, 2}, "close_tab_focus", 0));
        flat("新标签位置", Prefs.newTabPosition() == 1 ? "当前右侧" : "列表末尾", null,
                () -> choiceDialog("新标签位置", new String[]{"列表末尾", "当前右侧"},
                        new int[]{0, 1}, "new_tab_position", 0));
    }

    private String closeFocusName() {
        int value = Prefs.closeTabFocus();
        return value == 1 ? "右侧标签" : value == 2 ? "左侧标签" : "上一个标签";
    }

    private void buildScripts() {
        switchFlat("安装前询问", "打开 .user.js 链接时先确认再安装",
                Prefs.userscriptPrompt(), value -> Prefs.setUserscriptPrompt(value));
        flat("从链接安装脚本", "输入 .user.js 地址，安装后自动尝试更新", null,
                this::installFromUrl);
        flat("从剪贴板导入脚本", "读取剪贴板中的完整脚本源码", null,
                this::importFromClipboard);
        List<UserScripts.Script> scripts = UserScripts.list();
        if (scripts.isEmpty()) {
            TextView empty = Ui.text(this, "还没有用户脚本，点上方从链接安装或从剪贴板导入",
                    14, R.color.on_surface_variant);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 20), Ui.dp(this, 36), Ui.dp(this, 20), 0);
            content.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        TextView hint = Ui.text(this, "点按开关启用，长按脚本可编辑源码或删除",
                12, R.color.on_surface_variant);
        hint.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 4));
        content.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (UserScripts.Script script : scripts) {
            String summary = "v" + (script.version.isEmpty() ? "?" : script.version)
                    + " · " + ("document-start".equals(script.runAt) ? "页面加载前" : "页面加载后")
                    + " · " + (UserScripts.isEnabled(script.id) ? "已启用" : "已停用");
            LinearLayout row = switchFlat(script.name, summary,
                    UserScripts.isEnabled(script.id), value -> {
                        UserScripts.setEnabled(script.id, value);
                        buildCategory("scripts");
                    });
            row.setOnLongClickListener(v -> {
                scriptMenu(script);
                return true;
            });
        }
    }

    private void scriptMenu(final UserScripts.Script script) {
        String[] items = {"编辑源码", "查看详情", "复制源码", "复制安装地址", "删除"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(script.name)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            openScriptEditor(script);
                            break;
                        case 1:
                            scriptDetail(script);
                            break;
                        case 2:
                            copyText(UserScripts.readSource(script.id));
                            toast("已复制源码");
                            break;
                        case 3:
                            if (script.installUrl.isEmpty()) {
                                toast("这个脚本没有记录安装地址");
                            } else {
                                copyText(script.installUrl);
                                toast("已复制安装地址");
                            }
                            break;
                        default:
                            deleteScript(script);
                            break;
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void scriptDetail(UserScripts.Script script) {
        StringBuilder sb = new StringBuilder();
        sb.append("版本：").append(script.version.isEmpty() ? "未知" : script.version).append('\n');
        if (!script.description.isEmpty()) {
            sb.append("说明：").append(script.description).append('\n');
        }
        if (!script.namespace.isEmpty()) {
            sb.append("命名空间：").append(script.namespace).append('\n');
        }
        if (!script.matches.isEmpty()) {
            sb.append("匹配：").append(android.text.TextUtils.join("、", script.matches)).append('\n');
        }
        if (!script.requires.isEmpty()) {
            sb.append("依赖：").append(android.text.TextUtils.join("、", script.requires)).append('\n');
        }
        if (!script.installUrl.isEmpty()) {
            sb.append("来源：").append(script.installUrl);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(script.name)
                .setMessage(sb.toString().trim())
                .setPositiveButton("好", null)
                .show();
    }

    private void deleteScript(final UserScripts.Script script) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(script.name)
                .setMessage("要删除这个脚本吗？删除后无法恢复。")
                .setPositiveButton("删除", (d, w) -> {
                    UserScripts.delete(script.id);
                    toast("已删除");
                    buildCategory("scripts");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openScriptEditor(UserScripts.Script script) {
        Intent intent = new Intent(this, ScriptEditorActivity.class);
        intent.putExtra("id", script.id);
        startActivityForResult(intent, REQ_SCRIPT_EDIT);
    }

    private void copyText(String text) {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) {
            return;
        }
        manager.setPrimaryClip(android.content.ClipData.newPlainText("text", text));
    }

    private void installFromUrl() {
        final EditText input = Ui.input(this, "https://example.com/script.user.js");
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(this)
                .setTitle("从链接安装")
                .setView(wrapper)
                .setPositiveButton("安装", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        toast("请输入完整 http(s) 地址");
                        return;
                    }
                    toast("正在下载脚本…");
                    new Thread(() -> {
                        UserScriptInstaller.Fetched fetched = UserScriptInstaller.fetch(url);
                        runOnUiThread(() -> {
                            if (fetched.error != UserScriptInstaller.ERROR_NONE
                                    || !UserScriptInstaller.looksLikeUserScript(fetched.source)) {
                                toast("下载失败或不是用户脚本");
                                return;
                            }
                            try {
                                UserScripts.Script script = UserScriptInstaller.install(
                                        SettingsActivity.this, url, fetched.source);
                                toast("已安装：" + script.name);
                                buildCategory("scripts");
                            } catch (Throwable t) {
                                toast("安装失败");
                            }
                        });
                    }, "us-install").start();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void buildAbout() {
        LinearLayout head = Ui.column(this);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(0, Ui.dp(this, 36), 0, Ui.dp(this, 28));
        HMarkView logo = new HMarkView(this);
        logo.setScale(0.67f);
        head.addView(logo);
        TextView name = Ui.text(this, "氢", 17, R.color.on_surface);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = Ui.dp(this, 18);
        head.addView(name, nameParams);
        head.addView(Ui.text(this, version(), 13, R.color.on_surface_variant),
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        flat("检查更新", "当前版本 " + version(), null,
                () -> com.h.browser.update.Updater.check(this, true));
        switchFlat("自动检查更新", "启动时每天检查一次，有新版会弹窗提示",
                Prefs.updateAuto(), Prefs::setUpdateAuto);
        flat("意见反馈", "GitHub Issue 或邮件", null, this::feedback);
        flat("重新查看新手引导", "默认浏览器、搜索引擎与外观", null,
                () -> startActivity(new Intent(this, WelcomeActivity.class)));
        flat("协助翻译", null, null, () ->
                info("协助翻译", "欢迎通过 GitHub 提交界面与文档翻译。"));
        flat("使用协议", null, null, () ->
                info("使用协议", "本应用按现状提供，不附带任何明示或暗示担保。"
                        + "你需自行承担使用风险并遵守当地法律法规。"));
        flat("隐私政策", null, null, () ->
                info("隐私政策", "本应用没有遥测、统计或账号系统，"
                        + "书签、历史、密码与设置均保存在本机。\n\n"
                        + "仅当你主动使用 AI、翻译或 WebDAV 时，"
                        + "相关数据才会发送到你自行配置的服务器。"));
        flat("开源许可协议", null, null, () ->
                info("开源许可协议", "本应用源代码采用 Apache License 2.0。\n\n"
                        + "广告拦截种子规则参考 EasyList 格式，"
                        + "EasyList 由社区维护，采用 CC BY-SA 3.0 许可。"));
    }

    /** 定制页预览画布：模拟主页的三处固定色，与设计稿保持一致。 */
    private static final int DESIGNER_SEARCH_STROKE = 0xFF343434;
    private static final int DESIGNER_SEARCH_HINT = 0xFFDDDDDD;

    private void buildDesigner() {
        content.setPadding(0, 0, 0, Ui.dp(this, 24));
        FrameLayout preview = new FrameLayout(this);
        int homeBg = Prefs.get().getInt("home_bg", 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(homeBg != 0 ? homeBg : 0xFF000000);
        bg.setCornerRadius(Ui.dp(this, 24));
        bg.setStroke(Math.max(1, Ui.dp(this, 1)), 0x33FFFFFF);
        preview.setBackground(bg);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            preview.setClipToOutline(true);
        }
        File bgFile = new File(getFilesDir(), "home_bg.jpg");
        if (bgFile.exists()) {
            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bitmap = decodeBounded(bgFile, 900);
            if (bitmap != null) {
                image.setImageBitmap(bitmap);
            }
            preview.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            View scrim = new View(this);
            scrim.setBackgroundColor(0xFF000000);
            scrim.setAlpha(Prefs.homeBgDim() / 100f);
            preview.addView(scrim, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        LinearLayout group = Ui.column(this);
        group.setGravity(Gravity.CENTER_HORIZONTAL);
        group.setPadding(0, Ui.dp(this, 190), 0, 0);
        HMarkView logo = new HMarkView(this);
        logo.setScale(0.94f * Prefs.homeLogoScale() / 100f);
        logo.setVisibility(Prefs.homeLogo() ? View.VISIBLE : View.GONE);
        group.addView(logo, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout searchPill = new LinearLayout(this);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        searchPill.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        searchPill.setVisibility(Prefs.homeSearch() ? View.VISIBLE : View.GONE);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(Color.TRANSPARENT);
        outline.setStroke(Math.max(1, Ui.dp(this, 1)), DESIGNER_SEARCH_STROKE);
        outline.setCornerRadius(Ui.dp(this, 23));
        searchPill.setBackground(outline);
        TextView pillHint = Ui.text(this, Prefs.homeSearchHint(), 13, R.color.on_surface_variant);
        pillHint.setTextColor(DESIGNER_SEARCH_HINT);
        searchPill.addView(pillHint);
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        pillParams.setMargins(Ui.dp(this, 16), Ui.dp(this, 27), Ui.dp(this, 16), 0);
        group.addView(searchPill, pillParams);
        preview.addView(group, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 600));
        previewParams.setMargins(Ui.dp(this, 11), Ui.dp(this, 15),
                Ui.dp(this, 11), Ui.dp(this, 17));
        content.addView(preview, previewParams);
    }

    private Bitmap decodeBounded(File file, int max) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / sample > max) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        } catch (Throwable t) {
            return null;
        }
    }

    private LinearLayout buildDesignerTabs() {
        LinearLayout tabs = Ui.row(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.color(this, R.color.surface_container));
        bg.setCornerRadius(Ui.dp(this, Ui.R_SM));
        tabs.setBackground(bg);
        String[] labels = {"Logo", "搜索", "背景", "更多"};
        Runnable[] actions = {
                this::designerLogo,
                this::designerSearch,
                this::backgroundDialog,
                this::designerMore
        };
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView tab = Ui.text(this, labels[i], 14, R.color.on_surface);
            tab.setGravity(Gravity.CENTER);
            tab.setBackground(Ui.ripple(this));
            tab.setOnClickListener(v -> actions[index].run());
            tabs.addView(tab, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        return tabs;
    }

    private void designerLogo() {
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        LinearLayout switchRow = Ui.row(this);
        switchRow.addView(Ui.text(this, "显示 H 标识", 16, R.color.on_surface),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final SwitchCompat show = Ui.toggle(this, Prefs.homeLogo());
        switchRow.addView(show);
        wrapper.addView(switchRow);
        final TextView value = Ui.text(this, Prefs.homeLogoScale() + "%", 14,
                R.color.on_surface_variant);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueParams.topMargin = Ui.dp(this, 14);
        wrapper.addView(value, valueParams);
        final SeekBar seek = new SeekBar(this);
        seek.setMax(80);
        seek.setProgress(Math.max(0, Math.min(80, Prefs.homeLogoScale() - 60)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                value.setText((progress + 60) + "%");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        wrapper.addView(seek);
        new MaterialAlertDialogBuilder(this)
                .setTitle("主页 Logo")
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    Prefs.setHomeLogo(show.isChecked());
                    Prefs.setHomeLogoScale(seek.getProgress() + 60);
                    buildDesignerRefresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void designerSearch() {
        final String[] items = {
                "搜索框提示语",
                Prefs.homeSearch() ? "隐藏搜索框" : "显示搜索框",
                "搜索引擎"
        };
        new MaterialAlertDialogBuilder(this).setTitle("搜索框")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            homeHintDialog();
                            break;
                        case 1:
                            Prefs.setHomeSearch(!Prefs.homeSearch());
                            buildDesignerRefresh();
                            break;
                        default:
                            searchEngineDialog();
                            break;
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void homeHintDialog() {
        final EditText input = Ui.input(this, "搜索框提示语");
        input.setText(Prefs.homeSearchHint());
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        int pad = Ui.dp(this, 20);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        wrapper.addView(input);
        new MaterialAlertDialogBuilder(this).setTitle("搜索框提示语")
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    Prefs.setHomeSearchHint(input.getText().toString());
                    buildDesignerRefresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void searchEngineDialog() {
        String[][] engines = SEARCH_ENGINES;
        String[] labels = new String[engines.length + 1];
        int checked = -1;
        for (int i = 0; i < engines.length; i++) {
            labels[i] = engines[i][0];
            if (engines[i][1].equals(Prefs.searchEngine())) {
                checked = i;
            }
        }
        labels[engines.length] = "自定义模板…";
        new MaterialAlertDialogBuilder(this).setTitle("默认搜索引擎")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == engines.length) {
                        inputDialog("搜索引擎（用 %s 代表关键词）",
                                Prefs.searchEngine(), Prefs::setSearchEngine);
                    } else {
                        Prefs.setSearchEngine(engines[which][1]);
                        toast("已切换为" + engines[which][0]);
                        // 通用页与定制页都有切换入口，刷新当前所在页面而不是固定跳回定制页
                        if (cat == null) {
                            buildMain();
                        } else {
                            buildCategory(cat);
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void customThemeDialog() {
        LinearLayout content = Ui.column(this);
        int padH = Ui.dp(this, 20);
        content.setPadding(padH, Ui.dp(this, 4), padH, 0);

        final SwitchCompat cssSwitch = Ui.toggle(this, CustomTheme.cssEnabled());
        content.addView(themeSwitchRow("启用自定义 CSS", cssSwitch));
        final SwitchCompat jsSwitch = Ui.toggle(this, CustomTheme.jsEnabled());
        content.addView(themeSwitchRow("启用自定义 JS", jsSwitch));

        content.addView(Ui.text(this, "正文编辑、导入导出在「自定义 CSS / JS」中完成；保存后刷新网页生效。", 12,
                R.color.on_surface_variant));

        new MaterialAlertDialogBuilder(this).setTitle("CSS / JS 快速设置")
                .setView(content)
                .setPositiveButton("保存", (d, w) -> {
                    CustomTheme.setCssEnabled(cssSwitch.isChecked());
                    CustomTheme.setJsEnabled(jsSwitch.isChecked());
                    toast("已保存，刷新网页后生效");
                    buildDesignerRefresh();
                })
                .setNeutralButton("清空", (d, w) -> {
                    CustomTheme.setCss("");
                    CustomTheme.setJs("");
                    toast("自定义主题已清空");
                    buildDesignerRefresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private LinearLayout themeSwitchRow(String label, SwitchCompat toggle) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 44));
        row.addView(Ui.text(this, label, 15, R.color.on_surface),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(toggle);
        return row;
    }

    private void buildDesignerRefresh() {
        buildCategory("custom");
    }

    private void designerMore() {
        // 只保留主页/网页专属项；深色、底栏、模糊等已在「外观」页统一设置
        final String[] items = {
                "地址栏显示：" + addressStyleName(Prefs.addressStyle()),
                "自定义 CSS / JS" + (CustomTheme.hasContent() ? "（已配置）" : ""),
                "主题包（" + ThemeStore.list().size() + " 个）",
                "CSS / JS 快速设置"
        };
        new MaterialAlertDialogBuilder(this).setTitle("更多外观")
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0:
                            addressStyleDialog();
                            break;
                        case 1:
                            openThemeEditor("local");
                            break;
                        case 2:
                            themePacksDialog();
                            break;
                        default:
                            customThemeDialog();
                            break;
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void openThemeEditor(String id) {
        startActivityForResult(new Intent(this, ThemeEditorActivity.class)
                .putExtra("id", id), REQ_THEME_EDIT);
    }

    /** 主题包管理：列表、开关、编辑、长按删除、导入。 */
    private void themePacksDialog() {
        LinearLayout wrapper = Ui.column(this);
        wrapper.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), 0);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = Ui.column(this);
        scroll.addView(list);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.58f);
        wrapper.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, maxH));

        list.addView(themeRow("本机自定义 CSS / JS",
                CustomTheme.hasContent() ? "全部站点 · 已配置" : "全部站点 · 未配置",
                null, v -> openThemeEditor("local"), null));

        List<ThemePack> packs = ThemeStore.list();
        if (packs.isEmpty()) {
            TextView empty = Ui.text(this, "还没有主题包。点下方「导入主题包」选择 .zip / .css / .js。",
                    13, R.color.on_surface_variant);
            empty.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            list.addView(empty);
        } else {
            for (ThemePack pack : packs) {
                list.addView(themePackRow(pack));
            }
        }

        LinearLayout footer = Ui.row(this);
        footer.setPadding(Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6), 0);
        TextView importRow = Ui.text(this, "导入主题包（.zip / .css / .js）", 14, R.color.primary);
        importRow.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        importRow.setBackground(Ui.ripple(this));
        importRow.setOnClickListener(v -> pickThemePack());
        footer.addView(importRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrapper.addView(footer);

        new MaterialAlertDialogBuilder(this).setTitle("主题包")
                .setView(wrapper)
                .setNegativeButton("关闭", null)
                .show();
    }

    private LinearLayout themePackRow(final ThemePack pack) {
        SwitchCompat toggle = Ui.toggle(this, pack.enabled);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            ThemeStore.setEnabled(pack.id, checked);
            toast(checked ? "已启用：" + pack.name : "已停用：" + pack.name);
        });
        LinearLayout row = themeRow(pack.name,
                pack.versionLabel() + " · " + pack.authorLabel() + " · " + pack.scopeLabel(),
                toggle, v -> openThemeEditor(pack.id), v -> {
                    confirmDeletePack(pack);
                    return true;
                });
        return row;
    }

    private LinearLayout themeRow(String title, String summary, View right,
                                  View.OnClickListener click, View.OnLongClickListener longClick) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        row.setMinimumHeight(Ui.dp(this, 60));
        row.setBackground(Ui.ripple(this));
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, title, 15, R.color.on_surface));
        if (summary != null && !summary.isEmpty()) {
            TextView sub = Ui.text(this, summary, 12, R.color.on_surface_variant);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(sub);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) {
            row.addView(right);
        }
        row.setOnClickListener(click);
        if (longClick != null) {
            row.setOnLongClickListener(v -> {
                Haptics.longPress(row);
                return longClick.onLongClick(v);
            });
        }
        return row;
    }

    private void confirmDeletePack(final ThemePack pack) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("删除主题包")
                .setMessage("「" + pack.name + "」及其 CSS / JS 文件会被删除，无法恢复。")
                .setPositiveButton("删除", (d, w) -> {
                    ThemeStore.delete(pack.id);
                    toast("已删除：" + pack.name);
                    buildDesignerRefresh();
                    themePacksDialog();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void pickThemePack() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/zip", "application/x-zip-compressed", "text/css",
                "text/javascript", "application/javascript", "text/plain",
                "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQ_THEME_ZIP);
        } catch (Throwable t) {
            toast("无法打开文件选择器");
        }
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String value = cursor.getString(index);
                    if (value != null && !value.trim().isEmpty()) {
                        return value;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        String fallback = uri.getLastPathSegment();
        return fallback == null ? "theme" : fallback;
    }

    private String addressStyleName(int style) {
        if (style == 0) {
            return "网页标题";
        }
        return style == 2 ? "完整地址" : "主域名";
    }

    private void addressStyleDialog() {
        new MaterialAlertDialogBuilder(this).setTitle("地址栏显示")
                .setSingleChoiceItems(new String[]{"网页标题", "主域名", "完整地址"},
                        Prefs.addressStyle(), (dialog, which) -> {
                            dialog.dismiss();
                            Prefs.get().edit().putInt("address_style", which).apply();
                            toast("地址栏已更新");
                            buildDesignerRefresh();
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void backgroundDialog() {
        final String[] labels = {"跟随主题", "深色", "纯黑", "氢青", "暖白"};
        final int[] colors = {0, 0xFF101415, 0xFF000000, 0xFF00343A, 0xFFF2F7F7};
        int current = Prefs.get().getInt("home_bg", 0);
        int checked = 0;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == current) {
                checked = i;
            }
        }
        File bgFile = new File(getFilesDir(), "home_bg.jpg");
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(bgFile.exists() ? "主页背景 · 图片使用中" : "主页背景")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    Prefs.get().edit().putInt("home_bg", colors[which]).apply();
                    buildDesignerRefresh();
                    toast("主页背景已更新");
                })
                .setPositiveButton("选择图片", (d, w) -> pickHomeBackground())
                .setNegativeButton("取消", null);
        if (bgFile.exists()) {
            builder.setNeutralButton("清除图片", (d, w) -> {
                if (bgFile.delete()) {
                    bumpHomeBgVersion();
                    buildDesignerRefresh();
                    toast("已清除图片背景");
                } else {
                    toast("清除失败");
                }
            });
        }
        builder.show();
    }

    private void pickHomeBackground() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQ_HOME_BG);
        } catch (Throwable t) {
            toast("无法打开图片选择器");
        }
    }

    private void bumpHomeBgVersion() {
        int version = Prefs.get().getInt("home_bg_version", 0) + 1;
        Prefs.get().edit().putInt("home_bg_version", version).apply();
    }

    private void saveHomeBackground(final Uri uri) {
        new Thread(() -> {
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1440) {
                    sample *= 2;
                }
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                Bitmap bitmap;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    bitmap = BitmapFactory.decodeStream(in, null, options);
                }
                if (bitmap == null) {
                    throw new IllegalStateException("无法读取图片");
                }
                int max = Math.max(bitmap.getWidth(), bitmap.getHeight());
                if (max > 1440) {
                    float scale = 1440f / max;
                    Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                            Math.max(1, Math.round(bitmap.getWidth() * scale)),
                            Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
                    if (scaled != bitmap) {
                        bitmap.recycle();
                        bitmap = scaled;
                    }
                }
                File target = new File(getFilesDir(), "home_bg.jpg");
                File tmp = new File(getFilesDir(), "home_bg.tmp");
                try (FileOutputStream out = new FileOutputStream(tmp)) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out);
                }
                bitmap.recycle();
                if (!tmp.renameTo(target)) {
                    if (target.exists() && !target.delete()) {
                        throw new IllegalStateException("无法覆盖背景");
                    }
                    if (!tmp.renameTo(target)) {
                        throw new IllegalStateException("无法保存背景");
                    }
                }
                bumpHomeBgVersion();
                runOnUiThread(() -> {
                    buildDesignerRefresh();
                    toast("主页背景已更新");
                });
            } catch (Throwable t) {
                runOnUiThread(() -> toast("设置背景失败"));
            }
        }, "home-bg-save").start();
    }

    private LinearLayout flat(String title, String summary, View right, Runnable action) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, Ui.ROW_PAD_H), Ui.dp(this, Ui.ROW_PAD_V),
                Ui.dp(this, Ui.ROW_PAD_H), Ui.dp(this, Ui.ROW_PAD_V));
        row.setMinimumHeight(Ui.dp(this, Ui.ROW_H));
        if (action != null) {
            row.setBackground(Ui.ripple(this));
            row.setOnClickListener(v -> action.run());
        }
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, title, Ui.ROW_TITLE, R.color.on_surface));
        if (summary != null && !summary.isEmpty()) {
            texts.addView(Ui.text(this, summary, Ui.ROW_SUB, R.color.on_surface_variant));
        }
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) {
            row.addView(right);
        }
        Ui.addRow(content, row);
        return row;
    }

    /** 定时深色未开启时，起止时间行置灰且不可点。 */
    private void dimTimeRows(boolean enabled, LinearLayout[] rows) {
        for (LinearLayout row : rows) {
            if (row == null) {
                continue;
            }
            row.setAlpha(enabled ? 1f : 0.45f);
            row.setClickable(enabled);
        }
    }

    private LinearLayout switchFlat(String title, String summary, boolean checked,
                            final BooleanSaver saver) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, Ui.ROW_PAD_H), Ui.dp(this, Ui.ROW_PAD_V),
                Ui.dp(this, 14), Ui.dp(this, Ui.ROW_PAD_V));
        row.setMinimumHeight(Ui.dp(this, Ui.ROW_H));
        row.setBackground(Ui.ripple(this));
        LinearLayout texts = Ui.column(this);
        texts.addView(Ui.text(this, title, Ui.ROW_TITLE, R.color.on_surface));
        if (summary != null && !summary.isEmpty()) {
            texts.addView(Ui.text(this, summary, Ui.ROW_SUB, R.color.on_surface_variant));
        }
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final SwitchCompat toggle = Ui.toggle(this, checked);
        toggle.setClickable(false);
        toggle.setFocusable(false);
        row.addView(toggle);
        row.setOnClickListener(v -> {
            toggle.setChecked(!toggle.isChecked());
            saver.save(toggle.isChecked());
        });
        Ui.addRow(content, row);
        return row;
    }

    private boolean pref(String key) {
        return pref(key, false);
    }

    private boolean pref(String key, boolean fallback) {
        return Prefs.get().getBoolean(key, fallback);
    }

    private void setPref(String key, boolean value) {
        Prefs.get().edit().putBoolean(key, value).apply();
    }

    private void info(String title, String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(com.h.browser.i18n.L.t(title))
                .setMessage(com.h.browser.i18n.L.t(message))
                .setPositiveButton(com.h.browser.i18n.L.t("好"), null).show();
    }

    private void toast(String message) {
        Toast.makeText(this, com.h.browser.i18n.L.t(message), Toast.LENGTH_SHORT).show();
    }

    private void themeDialog() {
        // 定时深色优先：选中「定时」时保留起止时间，按当前时刻决定首帧深浅
        int checked = Prefs.darkSchedule() ? 3 : Prefs.get().getInt("theme_mode", 0);
        new MaterialAlertDialogBuilder(this).setTitle("界面主题")
                .setSingleChoiceItems(new String[]{"跟随系统", "浅色", "深色", "定时（按起止时间）"},
                        checked, (dialog, which) -> {
                            dialog.dismiss();
                            Prefs.setDarkSchedule(which == 3);
                            int target = which == 3 ? 0 : which;
                            Prefs.get().edit().putInt("theme_mode", target).apply();
                            boolean night = which == 2 || (which == 3 && Prefs.inDarkWindow());
                            ThemeSwap.prepare(this, night);
                            // 预涂目标底色后直接切换，避免重建后停留在旧帧
                            AppCompatDelegate.setDefaultNightMode(
                                    which == 2 ? AppCompatDelegate.MODE_NIGHT_YES
                                            : which == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                                            : night ? AppCompatDelegate.MODE_NIGHT_YES
                                            : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void listSheet(String title, String summary, String[] items,
            android.content.DialogInterface.OnClickListener pick,
            String positive, Runnable onPositive,
            String neutral, Runnable onNeutral) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        if (summary != null && !summary.isEmpty()) {
            TextView head = Ui.text(this, summary, 13, R.color.on_surface_variant);
            head.setPadding(pad, 0, pad, Ui.dp(this, 6));
            box.addView(head);
        }
        final AlertDialog[] ref = new AlertDialog[1];
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(Ui.dp(this, 380), Ui.dp(this, 58 * items.length + 12))));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            list.addView(Ui.item(this, items[i], null, () -> {
                if (ref[0] != null) ref[0].dismiss();
                pick.onClick(ref[0], idx);
            }));
        }
        scroll.addView(list);
        box.addView(scroll);
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this)
                .setTitle(title).setView(box).setNegativeButton("关闭", null);
        if (positive != null) {
            b.setPositiveButton(positive, (d, w) -> onPositive.run());
        }
        if (neutral != null) {
            b.setNeutralButton(neutral, (d, w) -> onNeutral.run());
        }
        ref[0] = b.show();
    }

    private void adblockDialog() {
        boolean enabled = Prefs.adblockEnabled();
        String[] items = {
                enabled ? "关闭广告拦截" : "开启广告拦截",
                "更新全部订阅",
                "订阅规则",
                "我的规则",
                "站点例外",
                "查看拦截日志"
        };
        String summary = (enabled ? "已启用" : "已关闭") + " · 规则 "
                + AdBlock.ruleCount() + " 条 · 已拦截 "
                + AdBlock.blockedCount() + " 次\n"
                + AdBlock.statsSummary();
        listSheet("广告拦截", summary, items, (d, which) -> {
            switch (which) {
                case 0:
                    Prefs.setAdblockEnabled(!enabled);
                    AdBlock.init(this);
                    buildCategory("general");
                    break;
                case 1:
                    toast("开始更新全部订阅…");
                    AdBlock.updateAll(this, (ok, message) -> runOnUiThread(() -> {
                        toast(message);
                        buildCategory("general");
                    }));
                    break;
                case 2:
                    subscriptionsDialog();
                    break;
                case 3:
                    userRulesDialog();
                    break;
                case 4:
                    siteExceptionsDialog();
                    break;
                default:
                    startActivity(new Intent(this, BrowserActivity.class)
                            .setAction(Intent.ACTION_VIEW)
                            .setData(Uri.parse("v://log")));
                    break;
            }
        }, null, null, null, null);
    }

    private void subscriptionsDialog() {
        List<Subscriptions.Sub> subs = Subscriptions.list(this);
        String[] labels = new String[subs.size()];
        for (int i = 0; i < subs.size(); i++) {
            Subscriptions.Sub sub = subs.get(i);
            labels[i] = (sub.enabled ? "✓ " : "· ") + sub.name
                    + (sub.rules > 0 ? "  " + sub.rules + " 条" : "");
        }
        listSheet("订阅规则", "内置基础规则始终启用。点击订阅可启停、更新或删除。",
                labels, (d, which) -> subscriptionOptions(subs.get(which)),
                "添加订阅", this::addSubscriptionDialog,
                "全部更新", () -> {
                    toast("开始更新全部订阅…");
                    AdBlock.updateAll(this, (ok, message) ->
                            runOnUiThread(() -> toast(message)));
                });
    }

    private void subscriptionOptions(Subscriptions.Sub sub) {
        List<String> actions = new ArrayList<>();
        actions.add(sub.enabled ? "停用" : "启用");
        actions.add("立即更新");
        if (!sub.builtin) {
            actions.add("删除");
        }
        String summary = sub.url + (sub.error == null || sub.error.isEmpty()
                ? "" : "\n错误：" + sub.error);
        listSheet(sub.name, summary, actions.toArray(new String[0]), (d, which) -> {
                    if (which == 0) {
                        final boolean enable = !sub.enabled;
                        new Thread(() -> {
                            Subscriptions.setEnabled(SettingsActivity.this, sub.id, enable);
                            Subscriptions.refresh(SettingsActivity.this);
                            runOnUiThread(() -> {
                                toast(enable ? "已启用" : "已停用");
                                subscriptionsDialog();
                            });
                        }).start();
                    } else if (which == 1) {
                        toast("开始更新…");
                        Subscriptions.updateOne(this, sub.id, (ok, message) ->
                                runOnUiThread(() -> {
                                    toast(message);
                                    subscriptionsDialog();
                                }));
                    } else {
                        new MaterialAlertDialogBuilder(this).setTitle("删除订阅")
                                .setMessage("删除 " + sub.name + " 的已下载规则？")
                                .setPositiveButton("删除", (d2, w2) -> {
                                    new Thread(() -> {
                                        Subscriptions.remove(SettingsActivity.this, sub.id);
                                        runOnUiThread(() -> {
                                            toast("已删除");
                                            subscriptionsDialog();
                                        });
                                    }).start();
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    }
                }, null, null, null, null);
    }

    private void addSubscriptionDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        EditText name = new EditText(this);
        name.setHint("名称（可留空）");
        name.setSingleLine(true);
        EditText url = new EditText(this);
        url.setHint("规则地址（http/https）");
        url.setSingleLine(true);
        url.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(name);
        box.addView(url);
        new MaterialAlertDialogBuilder(this).setTitle("添加订阅")
                .setView(box)
                .setPositiveButton("添加", (d, w) -> {
                    Subscriptions.Sub sub = Subscriptions.addCustom(this,
                            name.getText().toString(), url.getText().toString());
                    if (sub == null) {
                        toast("地址无效");
                        return;
                    }
                    toast("已添加，开始下载…");
                    Subscriptions.updateOne(this, sub.id, (ok, message) ->
                            runOnUiThread(() -> toast(message)));
                })
                .setNeutralButton("从文件导入", (d, w) -> {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("text/*");
                    try {
                        startActivityForResult(intent, REQ_IMPORT_RULES);
                    } catch (Throwable t) {
                        toast("没有可用的文件选择器");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void userRulesDialog() {
        List<String> rules = AdBlock.userRules(this);
        if (rules.isEmpty()) {
            toast("还没有自定义规则，可在网页菜单中“标记广告”");
            return;
        }
        listSheet("我的规则", "点击规则可删除。共 " + rules.size() + " 条。",
                rules.toArray(new String[0]), (d, which) -> {
                    String line = rules.get(which);
                    new MaterialAlertDialogBuilder(this).setTitle("删除规则")
                            .setMessage(line)
                            .setPositiveButton("删除", (d2, w2) -> {
                                AdBlock.removeUserRule(this, line);
                                toast("已删除");
                                userRulesDialog();
                            })
                            .setNegativeButton("取消", null)
                            .show();
                }, null, null, null, null);
    }

    private void siteExceptionsDialog() {
        List<String> hosts = new ArrayList<>();
        Map<String, ?> all = getSharedPreferences("h_prefs", MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            if (entry.getKey().startsWith("site_ad_")
                    && Boolean.FALSE.equals(entry.getValue())) {
                hosts.add(entry.getKey().substring("site_ad_".length()));
            }
        }
        if (hosts.isEmpty()) {
            toast("没有站点例外");
            return;
        }
        listSheet("站点例外", "这些站点已关闭广告拦截，点击可恢复。",
                hosts.toArray(new String[0]), (d, which) -> {
                    Prefs.get().edit().remove("site_ad_" + hosts.get(which)).apply();
                    toast("已恢复 " + hosts.get(which));
                    siteExceptionsDialog();
                }, null, null, null, null);
    }

    private String orientationName() {
        return Prefs.get().getString("screen_orientation", "跟随系统");
    }

    private void orientationDialog() {
        String[] labels = {"跟随系统", "自动", "竖屏", "横屏"};
        int checked = Arrays.asList(labels).indexOf(orientationName());
        sheetChoice("屏幕方向", labels, Math.max(checked, 0), which -> {
            Prefs.get().edit().putString("screen_orientation", labels[which]).apply();
            buildCategory("general");
        });
    }

    private String languageName() {
        switch (Prefs.language()) {
            case "zh":
                return "简体中文";
            case "en":
                return "English";
            default:
                return "跟随系统";
        }
    }

    private String edgeModeName() {
        switch (Prefs.edgeMode()) {
            case 0:
                return "关闭";
            case 2:
                return "切换标签";
            default:
                return "前进后退";
        }
    }

    private void edgeModeDialog() {
        new MaterialAlertDialogBuilder(this).setTitle("边缘滑动")
                .setSingleChoiceItems(new String[]{"关闭", "前进后退", "切换标签"},
                        Prefs.edgeMode(), (dialog, which) -> {
                            dialog.dismiss();
                            Prefs.setEdgeMode(which);
                            recreate();
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void skinDialog() {        String[] labels = new String[Skins.ALL.length];
        int checked = 0;
        for (int i = 0; i < Skins.ALL.length; i++) {
            labels[i] = Skins.ALL[i].name;
            if (Skins.ALL[i].id.equals(Skins.current().id)) {
                checked = i;
            }
        }
        sheetChoice("主页皮肤", labels, checked, which -> {
            Prefs.setSkinId(Skins.ALL[which].id);
            toast("已切换到「" + Skins.ALL[which].name + "」");
            recreate();
        });
    }

    private void languageDialog() {
        final String[] tags = {"system", "zh", "en"};
        String[] labels = {"跟随系统", "简体中文", "English"};
        int checked = Arrays.asList(tags).indexOf(Prefs.language());
        sheetChoice("语言", labels, Math.max(checked, 0), which -> {
            Prefs.setLanguage(tags[which]);
            com.h.browser.HApp.applyLocale();
            com.h.browser.i18n.L.refresh(this);
            recreate();
        });
    }

    private void backupDialog() {
        final GlassSheet sheet = new GlassSheet(this);
        sheet.setPaneTitle("备份与恢复");
        LinearLayout list = sheet.content();
        int edge = Ui.dp(this, 18);
        TextView head = Ui.text(this, "备份与恢复", 18, R.color.on_surface);
        head.setPadding(edge, Ui.dp(this, 16), edge, Ui.dp(this, 8));
        list.addView(head);
        sheetAction(list, sheet, "导入 HTML 书签", this::importBookmarks);
        sheetAction(list, sheet, "导出 HTML 书签", this::exportBookmarks);
        sheetAction(list, sheet, "导出历史记录", this::exportHistory);
        sheetAction(list, sheet, "导出完整备份（可选择分类和口令）", this::exportArchiveSheet);
        sheetAction(list, sheet, "从完整备份恢复", this::importArchive);
        sheet.show();
    }

    private void sheetAction(LinearLayout list, final GlassSheet sheet, String text,
                             final Runnable action) {
        TextView row = Ui.text(this, text, 16, R.color.on_surface);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinHeight(Ui.dp(this, 52));
        row.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        row.setBackground(Ui.ripple(this));
        row.setOnClickListener(v -> {
            sheet.dismiss();
            action.run();
        });
        list.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private boolean[] archiveCategories = null;
    private String archivePassword = "";
    private String pendingRestoreText = null;

    private void exportArchiveSheet() {
        if (archiveCategories == null) {
            archiveCategories = new boolean[BackupArchive.CATEGORY_KEYS.length];
            for (int i = 0; i < archiveCategories.length; i++) {
                archiveCategories[i] = true;
            }
        }
        final boolean[] pick = archiveCategories.clone();
        final GlassSheet sheet = new GlassSheet(this);
        sheet.setPaneTitle("导出完整备份");
        LinearLayout list = sheet.content();
        final int edge = Ui.dp(this, 18);
        TextView head = Ui.text(this, "选择要备份的内容", 18, R.color.on_surface);
        head.setPadding(edge, Ui.dp(this, 16), edge, Ui.dp(this, 8));
        list.addView(head);
        final TextView[] labels = new TextView[pick.length];
        for (int i = 0; i < pick.length; i++) {
            final int index = i;
            final String name = BackupArchive.CATEGORY_NAMES[i];
            LinearLayout row = Ui.row(this);
            row.setMinimumHeight(Ui.dp(this, 52));
            row.setPadding(edge, Ui.dp(this, 8), edge, Ui.dp(this, 8));
            row.setBackground(Ui.ripple(this));
            TextView label = Ui.text(this, name, 16,
                    pick[i] ? R.color.primary : R.color.on_surface);
            row.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView check = Ui.text(this, "✓", 16, R.color.primary);
            check.setVisibility(pick[i] ? View.VISIBLE : View.INVISIBLE);
            row.addView(check);
            labels[i] = label;
            View[] checkRef = {check};
            row.setOnClickListener(v -> {
                pick[index] = !pick[index];
                labels[index].setTextColor(Ui.color(this,
                        pick[index] ? R.color.primary : R.color.on_surface));
                checkRef[0].setVisibility(pick[index] ? View.VISIBLE : View.INVISIBLE);
            });
            list.addView(row);
        }
        TextView next = Ui.text(this, "继续", 16, R.color.primary);
        next.setGravity(Gravity.CENTER);
        next.setMinHeight(Ui.dp(this, 52));
        next.setPadding(edge, Ui.dp(this, 12), edge, Ui.dp(this, 12));
        next.setBackground(Ui.ripple(this));
        next.setOnClickListener(v -> {
            sheet.dismiss();
            int mask = 0;
            for (int i = 0; i < pick.length; i++) {
                if (pick[i]) {
                    mask |= 1 << i;
                }
                archiveCategories[i] = pick[i];
            }
            if (mask == 0) {
                toast("请至少选择一项");
                return;
            }
            final int categories = mask;
            inputDialog("备份口令（留空则不加密）", archivePassword, value -> {
                archivePassword = value.trim();
                exportArchive(categories);
            });
        });
        list.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheet.show();
    }

    private void exportArchive(int categories) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, "h-backup.hbk");
        try {
            startActivityForResult(intent, REQ_EXPORT_ARCHIVE);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器");
        }
    }

    private void importArchive() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/octet-stream", "application/json", "text/plain"});
        try {
            startActivityForResult(intent, REQ_IMPORT_ARCHIVE);
        } catch (Throwable t) {
            toast("无法打开文件选择器");
        }
    }

    private void runArchiveRestore(String text, String password) {
        new Thread(() -> {
            try {
                if (BackupArchive.isEncrypted(text)
                        && (password == null || password.isEmpty())) {
                    runOnUiThread(() -> askRestorePassword(text));
                    return;
                }
                BackupArchive.Summary summary = BackupArchive.importFrom(this,
                        new java.io.ByteArrayInputStream(
                                text.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                        password);
                runOnUiThread(() -> toast("恢复完成（" + summary.message() + "）"));
            } catch (IllegalArgumentException e) {
                final String message = e.getMessage() == null ? "恢复失败" : e.getMessage();
                runOnUiThread(() -> toast(message));
            } catch (Throwable t) {
                runOnUiThread(() -> toast("恢复失败：文件无法解析"));
            }
        }).start();
    }

    private void askRestorePassword(final String text) {
        inputDialog("该备份已加密，请输入口令", "", value -> {
            if (value.isEmpty()) {
                toast("未输入口令");
                return;
            }
            runArchiveRestore(text, value.trim());
        });
    }

    private void clearData() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("清除数据")
                .setMessage("清除缓存、Cookie 与表单数据？书签、历史和密码不受影响。")
                .setPositiveButton("清除", (d, w) -> {
                    try {
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        WebView probe = new WebView(this);
                        probe.clearCache(true);
                        probe.clearFormData();
                        probe.clearHistory();
                        probe.destroy();
                        toast("已清除");
                    } catch (Throwable t) {
                        toast("清除失败");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void feedback() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("意见反馈")
                .setItems(new String[]{"在 GitHub 提交 Issue", "发送邮件"}, (d, which) -> {
                    try {
                        if (which == 0) {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/zejiahuang/H-browser/issues/new")));
                        } else {
                            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")));
                        }
                    } catch (Throwable t) {
                        toast("没有可用的应用");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void uaDialog() {
        new MaterialAlertDialogBuilder(this).setTitle("浏览器标识")
                .setSingleChoiceItems(new String[]{"Android（默认）", "桌面版", "自定义"},
                        Prefs.uaMode(), (dialog, which) -> {
                            dialog.dismiss();
                            Prefs.setUaMode(which);
                            if (which == 2) {
                                inputDialog("自定义 UA", Prefs.customUa(), value -> {
                                    Prefs.setCustomUa(value);
                                    toastRefresh();
                                });
                            } else {
                                toastRefresh();
                            }
                            buildCategory("general");
                        })
                .setNegativeButton("取消", null)
                .show();
    }

    private void toastRefresh() {
        Toast.makeText(this, "已保存，重新加载页面后生效", Toast.LENGTH_SHORT).show();
    }

    private String themeName() {
        int mode = Prefs.get().getInt("theme_mode", 0);
        return mode == 1 ? "浅色" : mode == 2 ? "深色" : "跟随系统";
    }

    private String uaName() {
        int mode = Prefs.uaMode();
        return mode == 1 ? "桌面版" : mode == 2 ? "自定义" : "默认";
    }

    private String aiSummary() {
        String base = Prefs.aiBase();
        return base.isEmpty() ? "未配置（OpenAI 兼容）" : base + " · " + Prefs.aiModel();
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "0.2.0";
        }
    }

    private void inputDialog(String title, String value, final Saver saver) {
        final EditText input = Ui.input(this, title);
        input.setText(value);
        input.setSingleLine(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        int pad = Ui.dp(this, 20);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        wrapper.addView(input);
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    saver.save(input.getText().toString().trim());
                    if (cat == null) {
                        buildMain();
                    } else {
                        buildCategory(cat);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void aiDialog() {
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        final EditText base = Ui.input(this, "接口地址，如 https://api.openai.com/v1");
        base.setText(Prefs.aiBase());
        base.setSingleLine(false);
        final EditText key = Ui.input(this, "API Key");
        key.setText(Prefs.aiKey());
        final EditText model = Ui.input(this, "模型，如 gpt-4o-mini");
        model.setText(Prefs.aiModel());
        wrapper.addView(base);
        wrapper.addView(key);
        wrapper.addView(model);
        new MaterialAlertDialogBuilder(this)
                .setTitle("AI 设置（OpenAI 兼容）")
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    Prefs.setAi(base.getText().toString().trim(), key.getText().toString().trim(),
                            model.getText().toString().trim());
                    buildCategory("general");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void transDialog() {
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        final EditText url = Ui.input(this, "接口地址（可含 %s）");
        url.setText(Prefs.transUrl());
        url.setSingleLine(false);
        final EditText key = Ui.input(this, "API Key（可选）");
        key.setText(Prefs.transKey());
        final EditText target = Ui.input(this, "目标语言，如 zh / en / ja");
        target.setText(Prefs.transTarget());
        wrapper.addView(url);
        wrapper.addView(key);
        wrapper.addView(target);
        new MaterialAlertDialogBuilder(this)
                .setTitle("翻译接口（LibreTranslate / OpenAI 兼容）")
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    Prefs.setTrans(url.getText().toString().trim(), key.getText().toString().trim(),
                            target.getText().toString().trim());
                    buildCategory("advanced");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void manageScripts() {
        final List<UserScripts.Script> scripts = UserScripts.list();
        final String[] labels = new String[scripts.size() + 1];
        labels[0] = "从剪贴板导入脚本";
        for (int i = 0; i < scripts.size(); i++) {
            labels[i + 1] = "删除 · " + scripts.get(i).name;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("用户脚本")
                .setItems(labels, (d, which) -> {
                    if (which == 0) {
                        importFromClipboard();
                    } else {
                        UserScripts.delete(scripts.get(which - 1).id);
                        buildCategory("scripts");
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void importFromClipboard() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        String source = "";
        if (manager != null && manager.getPrimaryClip() != null
                && manager.getPrimaryClip().getItemCount() > 0) {
            CharSequence text = manager.getPrimaryClip().getItemAt(0).coerceToText(this);
            source = text == null ? "" : text.toString();
        }
        source = source.trim();
        if (source.contains("==UserScript==") && installScript(source)) {
            return;
        }
        final EditText input = Ui.input(this, "用户脚本源码，需包含 ==UserScript== 元数据");
        input.setText(source);
        input.setSingleLine(false);
        input.setMinLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        wrapper.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 260)));
        new MaterialAlertDialogBuilder(this)
                .setTitle("导入用户脚本")
                .setView(wrapper)
                .setPositiveButton("导入", (d, w) -> {
                    if (!installScript(input.getText().toString().trim())) {
                        toast("不是有效的用户脚本");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private boolean installScript(String source) {
        if (source == null || !source.contains("==UserScript==")) {
            return false;
        }
        try {
            UserScripts.Script script = UserScripts.install(this, source);
            new Thread(() -> UserScripts.downloadDependencies(getApplicationContext(), script),
                    "us-require").start();
            toast("已安装：" + script.name);
            buildCategory("scripts");
            return true;
        } catch (Throwable t) {
            toast("安装失败");
            return false;
        }
    }

    private void buildExperimental() {
        switchFlat("在设置中显示背景", "设置页以半透明玻璃浮在壁纸之上",
                pref("settings_wallpaper"), value -> {
                    setPref("settings_wallpaper", value);
                    recreate();
                });
        if (com.h.browser.BuildConfig.DEBUG) {
            switchFlat("允许调试网页", "启用 WebView 远程调试，仅调试版可见",
                    pref("debug_web"), value -> {
                        setPref("debug_web", value);
                        WebView.setWebContentsDebuggingEnabled(value);
                    });
        }
    }

    private void sheetChoice(String title, String[] labels, int checked,
                             java.util.function.IntConsumer onPick) {
        GlassSheet sheet = new GlassSheet(this);
        sheet.setPaneTitle(com.h.browser.i18n.L.t(title));
        LinearLayout list = sheet.content();
        int edge = Ui.dp(this, 18);
        TextView head = Ui.text(this, com.h.browser.i18n.L.t(title), 18, R.color.on_surface);
        head.setPadding(edge, Ui.dp(this, 16), edge, Ui.dp(this, 8));
        list.addView(head);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            LinearLayout row = Ui.row(this);
            row.setMinimumHeight(Ui.dp(this, 52));
            row.setPadding(edge, Ui.dp(this, 10), edge, Ui.dp(this, 10));
            row.setBackground(Ui.ripple(this));
            row.addView(Ui.text(this, com.h.browser.i18n.L.t(labels[i]), 16,
                    index == checked ? R.color.primary : R.color.on_surface),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (index == checked) {
                row.addView(Ui.text(this, "✓", 16, R.color.primary));
            }
            row.setOnClickListener(v -> {
                sheet.dismiss();
                onPick.accept(index);
            });
            list.addView(row);
        }
        sheet.show();
    }

    private void choiceDialog(String title, final String[] labels, final int[] values,
                              final String key, final int fallback) {
        int current = Prefs.get().getInt(key, fallback);
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) checked = i;
        }
        sheetChoice(title, labels, checked, which -> {
            Prefs.get().edit().putInt(key, values[which]).apply();
            if ("glass_material".equals(key) || "glass_style".equals(key)) {
                recreate();
            } else {
                buildCategory(cat == null ? "experimental" : cat);
            }
        });
    }

    /** 面板里的小图标操作（上移/下移），与工具栏按钮同一套水波纹与着色。 */
    private androidx.appcompat.widget.AppCompatImageButton iconAction(int icon, float rotation,
            String description, Runnable action) {
        androidx.appcompat.widget.AppCompatImageButton button =
                new androidx.appcompat.widget.AppCompatImageButton(this);
        button.setImageResource(icon);
        button.setRotation(rotation);
        button.setColorFilter(Ui.color(this, R.color.on_surface_variant));
        button.setBackground(Ui.ripple(this));
        button.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        button.setContentDescription(description);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void toolbarDialog() {
        final Map<String, String> names = ToolbarDefs.all();
        final List<String> order = new ArrayList<>();
        final List<String> saved = Arrays.asList(Prefs.toolbarItems().split(","));
        for (String id : saved) {
            if (names.containsKey(id) && !order.contains(id)) order.add(id);
        }
        for (String id : names.keySet()) {
            if (!order.contains(id)) order.add(id);
        }
        final Set<String> hidden = new HashSet<>();
        for (String id : names.keySet()) {
            if (!saved.contains(id)) hidden.add(id);
        }
        hidden.remove("menu");

        final GlassSheet sheet = new GlassSheet(this);
        sheet.setPaneTitle("工具栏设置");
        final LinearLayout list = sheet.content();
        final int edge = Ui.dp(this, 10);
        list.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            list.removeAllViews();
            TextView title = Ui.text(this, "工具栏设置", 18, R.color.on_surface);
            title.setPadding(edge, edge, edge, Ui.dp(this, 2));
            list.addView(title);
            TextView note = Ui.text(this, "已显示 " + (names.size() - hidden.size()) + " / "
                    + ToolbarDefs.MAX_VISIBLE + "，开关控制显示，箭头调整顺序。", Ui.ROW_SUB,
                    R.color.on_surface_variant);
            note.setPadding(edge, Ui.dp(this, 2), edge, Ui.dp(this, 8));
            list.addView(note);
            for (int i = 0; i < order.size(); i++) {
                final int index = i;
                final String id = order.get(i);
                final boolean fixed = id.equals("menu");
                LinearLayout row = Ui.row(this);
                row.setMinimumHeight(Ui.dp(this, 52));
                row.setPadding(edge, 0, Ui.dp(this, 4), 0);
                row.addView(Ui.text(this, names.get(id), Ui.ROW_TITLE, R.color.on_surface),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(iconAction(R.drawable.ic_chevron, -90, "上移", () -> {
                    if (index == 0) return;
                    order.add(index - 1, order.remove(index));
                    render[0].run();
                }), new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
                row.addView(iconAction(R.drawable.ic_chevron, 90, "下移", () -> {
                    if (index == order.size() - 1) return;
                    order.add(index + 1, order.remove(index));
                    render[0].run();
                }), new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
                final SwitchCompat toggle = Ui.toggle(this, !hidden.contains(id));
                toggle.setEnabled(!fixed);
                toggle.setClickable(false);
                toggle.setFocusable(false);
                row.addView(toggle);
                if (!fixed) {
                    row.setOnClickListener(v -> {
                        if (hidden.contains(id)
                                && names.size() - hidden.size() >= ToolbarDefs.MAX_VISIBLE) {
                            toast("最多显示 " + ToolbarDefs.MAX_VISIBLE + " 个按钮");
                            return;
                        }
                        if (hidden.contains(id)) {
                            hidden.remove(id);
                        } else {
                            hidden.add(id);
                        }
                        render[0].run();
                    });
                }
                list.addView(row);
            }
            TextView save = Ui.text(this, "保存", 15, R.color.primary);
            save.setGravity(Gravity.CENTER);
            save.setMinHeight(Ui.dp(this, 48));
            save.setPadding(edge, Ui.dp(this, 10), edge, Ui.dp(this, 10));
            save.setBackground(Ui.ripple(this));
            save.setOnClickListener(v -> {
                List<String> visible = new ArrayList<>();
                for (String id : order) {
                    if (!hidden.contains(id)) visible.add(id);
                }
                if (!visible.contains("menu")) visible.add("menu");
                Prefs.setToolbarItems(String.join(",", visible));
                sheet.dismiss();
                buildCategory(cat == null ? "general" : cat);
            });
            list.addView(save, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        };
        render[0].run();
        sheet.show();
    }

    private void zoomDialog() {
        final String[] labels = {"80%", "90%", "100%", "110%", "125%", "150%", "175%", "200%"};
        final int[] values = {80, 90, 100, 110, 125, 150, 175, 200};
        int checked = 2;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == Prefs.fontZoom()) checked = i;
        }
        sheetChoice("网页字体大小", labels, checked, which -> {
            Prefs.setFontZoom(values[which]);
            if (cat == null) {
                buildMain();
            } else {
                buildCategory(cat);
            }
            toast("重新加载页面后生效");
        });
    }

    private void importBookmarks() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"text/html", "text/plain", "application/octet-stream"});
        try {
            startActivityForResult(intent, REQ_IMPORT_BM);
        } catch (Throwable t) {
            toast("无法打开文件选择器");
        }
    }

    private void exportBookmarks() {
        createDocument("h-bookmarks.html", REQ_EXPORT_BM);
    }

    private void exportHistory() {
        createDocument("h-history.html", REQ_EXPORT_HISTORY);
    }

    private void createDocument(String name, int request) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/html");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(intent, request);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SCRIPT_EDIT) {
            if (resultCode == RESULT_OK) {
                buildCategory("scripts");
            }
            return;
        }
        if (requestCode == REQ_THEME_EDIT) {
            if (resultCode == RESULT_OK) {
                buildDesignerRefresh();
            }
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (requestCode == REQ_THEME_ZIP) {
            final String name = displayName(uri);
            new Thread(() -> {
                try {
                    ThemePack pack = name.toLowerCase(Locale.ROOT).endsWith(".zip")
                            ? ThemeStore.installZip(this, uri)
                            : ThemeStore.installFile(this, uri, name);
                    runOnUiThread(() -> {
                        toast("已导入：" + pack.name);
                        buildDesignerRefresh();
                        themePacksDialog();
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> toast(t.getMessage() == null
                            ? "导入主题包失败" : t.getMessage()));
                }
            }).start();
            return;
        }
        if (requestCode == REQ_IMPORT_BM) {
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    int count = Backup.importBookmarks(this, in);
                    runOnUiThread(() -> toast("已导入 " + count + " 条书签"));
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("导入失败"));
                }
            }).start();
        } else if (requestCode == REQ_EXPORT_BM || requestCode == REQ_EXPORT_HISTORY) {
            final boolean isHistory = requestCode == REQ_EXPORT_HISTORY;
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (isHistory) {
                        Backup.exportHistory(this, out);
                    } else {
                        Backup.exportBookmarks(this, out);
                    }
                    runOnUiThread(() -> toast("已导出到所选位置"));
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("导出失败"));
                }
            }).start();
        } else if (requestCode == REQ_IMPORT_RULES) {
            final String name = uri.getLastPathSegment() == null ? "导入规则"
                    : uri.getLastPathSegment();
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[16384];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        if (out.size() + n > 8 * 1024 * 1024) {
                            throw new IllegalStateException("文件超过 8MB");
                        }
                        out.write(buffer, 0, n);
                    }
                    String content = new String(out.toByteArray(), StandardCharsets.UTF_8);
                    Subscriptions.Sub sub = Subscriptions.importRules(this, name, content);
                    runOnUiThread(() -> {
                        if (sub == null) {
                            toast("规则文件为空");
                        } else {
                            toast("已导入 " + sub.rules + " 条规则");
                            subscriptionsDialog();
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("导入失败"));
                }
            }).start();
        } else if (requestCode == REQ_HOME_BG) {
            saveHomeBackground(uri);
        } else if (requestCode == REQ_EXPORT_ARCHIVE) {
            final int categories = archiveMask();
            final String password = archivePassword;
            final String name = uri.getLastPathSegment() == null ? "h-backup.hbk"
                    : uri.getLastPathSegment();
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    BackupArchive.exportTo(this, out, categories, password);
                    runOnUiThread(() -> toast("已导出 " + name
                            + (password.isEmpty() ? "" : "（已加密）")));
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("导出失败"));
                }
            }).start();
        } else if (requestCode == REQ_IMPORT_ARCHIVE) {
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buffer = new byte[16384];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        out.write(buffer, 0, n);
                        if (out.size() > 16 * 1024 * 1024) {
                            throw new IllegalStateException("文件超过 16MB");
                        }
                    }
                    String text = new String(out.toByteArray(),
                            java.nio.charset.StandardCharsets.UTF_8).trim();
                    runOnUiThread(() -> {
                        if (BackupArchive.isEncrypted(text)) {
                            askRestorePassword(text);
                        } else {
                            runArchiveRestore(text, "");
                        }
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("读取备份失败"));
                }
            }).start();
        }
    }

    private int archiveMask() {
        if (archiveCategories == null) {
            return BackupArchive.ALL;
        }
        int mask = 0;
        for (int i = 0; i < archiveCategories.length; i++) {
            if (archiveCategories[i]) {
                mask |= 1 << i;
            }
        }
        return mask == 0 ? BackupArchive.ALL : mask;
    }

}
