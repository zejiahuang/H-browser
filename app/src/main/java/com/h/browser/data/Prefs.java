package com.h.browser.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {

    private static SharedPreferences sp;

    private Prefs() {
    }

    public static void init(Context context) {
        if (sp == null) {
            sp = context.getApplicationContext().getSharedPreferences("h_prefs", Context.MODE_PRIVATE);
        }
    }

    public static SharedPreferences get() {
        return sp;
    }

    /** 内置搜索引擎：{名称, 查询模板}；设置页与地址栏长按菜单共用同一份。 */
    public static final String[][] SEARCH_ENGINES = {
            {"Bing", "https://www.bing.com/search?q=%s"},
            {"百度", "https://www.baidu.com/s?wd=%s"},
            {"Google", "https://www.google.com/search?q=%s"},
            {"搜狗", "https://www.sogou.com/web?query=%s"},
            {"360", "https://www.so.com/s?q=%s"},
            {"DuckDuckGo", "https://duckduckgo.com/?q=%s"}
    };

    public static String searchEngine() {
        return sp.getString("search_engine", "https://www.bing.com/search?q=%s");
    }

    public static void setSearchEngine(String value) {
        sp.edit().putString("search_engine", value).apply();
    }

    /** 地址栏输入时是否请求 Bing 联想词；默认开启。 */
    public static boolean searchSuggest() {
        return sp.getBoolean("search_suggest", true);
    }

    public static void setSearchSuggest(boolean value) {
        sp.edit().putBoolean("search_suggest", value).apply();
    }

    public static String homepage() {
        return sp.getString("homepage", "v://home");
    }

    public static void setHomepage(String value) {
        sp.edit().putString("homepage", value).apply();
    }

    /** 首次启动引导是否还没看过。 */
    public static boolean firstRun() {
        return sp.getBoolean("first_run", true);
    }

    public static void setFirstRun(boolean value) {
        sp.edit().putBoolean("first_run", value).apply();
    }

    /** 地址栏置顶；默认 false 保持底部手感。 */
    public static boolean addressTop() {
        return sp.getBoolean("address_top", false);
    }

    public static void setAddressTop(boolean value) {
        sp.edit().putBoolean("address_top", value).apply();
    }

    /** 标签面板用网格缩略图；默认 false 与 Via 一致使用列表。 */
    public static boolean tabsGrid() {
        return sp.getBoolean("tabs_grid", false);
    }

    public static void setTabsGrid(boolean value) {
        sp.edit().putBoolean("tabs_grid", value).apply();
    }

    /** 全局触感反馈开关，默认开启。 */
    public static boolean haptics() {
        return sp.getBoolean("haptics", true);
    }

    public static void setHaptics(boolean value) {
        sp.edit().putBoolean("haptics", value).apply();
    }

    public static boolean adblockEnabled() {
        return sp.getBoolean("adblock", true);
    }

    public static void setAdblockEnabled(boolean value) {
        sp.edit().putBoolean("adblock", value).apply();
    }

    public static String adblockSubscription() {
        return sp.getString("adblock_sub", "https://easylist-downloads.adblockplus.org/easylistchina.txt");
    }

    public static void setAdblockSubscription(String value) {
        sp.edit().putString("adblock_sub", value).apply();
    }

    public static long adblockUpdated() {
        return sp.getLong("adblock_time", 0L);
    }

    public static void setAdblockUpdated(long value) {
        sp.edit().putLong("adblock_time", value).apply();
    }

    public static int uaMode() {
        return sp.getInt("ua_mode", 0);
    }

    public static void setUaMode(int value) {
        sp.edit().putInt("ua_mode", value).apply();
    }

    public static String customUa() {
        return sp.getString("ua_custom", "");
    }

    public static void setCustomUa(String value) {
        sp.edit().putString("ua_custom", value).apply();
    }

    public static int fontZoom() {
        return sp.getInt("font_zoom", 100);
    }

    public static void setFontZoom(int value) {
        sp.edit().putInt("font_zoom", value).apply();
    }

    public static boolean pullRefresh() {
        return sp.getBoolean("pull_refresh", true);
    }

    public static void setPullRefresh(boolean value) {
        sp.edit().putBoolean("pull_refresh", value).apply();
    }

    public static boolean stateRestore() {
        return sp.getBoolean("state_restore", true);
    }

    public static void setStateRestore(boolean value) {
        sp.edit().putBoolean("state_restore", value).apply();
    }

    /** system / zh / en */
    public static String language() {
        String value = sp.getString("language", "system");
        if (!"zh".equals(value) && !"en".equals(value)) {
            return "system";
        }
        return value;
    }

    public static void setLanguage(String value) {
        String language = "zh".equals(value) || "en".equals(value) ? value : "system";
        sp.edit().putString("language", language).apply();
    }

    public static boolean edgeGesture() {
        return sp.getBoolean("edge_gesture", true);
    }

    public static void setEdgeGesture(boolean value) {
        sp.edit().putBoolean("edge_gesture", value).apply();
    }

    /** 边缘滑动模式：0 关闭 / 1 前进后退 / 2 切换标签。 */
    public static int edgeMode() {
        if (!sp.contains("edge_mode")) {
            return sp.getBoolean("edge_gesture", true) ? 1 : 0;
        }
        return sp.getInt("edge_mode", 1);
    }

    public static void setEdgeMode(int value) {
        int mode = value < 0 || value > 2 ? 1 : value;
        sp.edit().putInt("edge_mode", mode).putBoolean("edge_gesture", mode != 0).apply();
    }

    /** 无标签可退时，连续按两次返回才退出。 */
    public static boolean backTwiceExit() {
        return sp.getBoolean("back_twice_exit", false);
    }

    public static void setBackTwiceExit(boolean value) {
        sp.edit().putBoolean("back_twice_exit", value).apply();
    }

    public static boolean webDark() {
        return sp.getBoolean("web_dark", false);
    }

    public static void setWebDark(boolean value) {
        sp.edit().putBoolean("web_dark", value).apply();
    }

    /** 打开 .user.js 链接时先弹窗确认再安装。 */
    public static boolean userscriptPrompt() {
        return sp.getBoolean("userscript_prompt", true);
    }

    public static void setUserscriptPrompt(boolean value) {
        sp.edit().putBoolean("userscript_prompt", value).apply();
    }

    public static String toolbarItems() {
        String raw = sp.getString("toolbar_items", "back,forward,home,tabs,menu");
        String clean = com.h.browser.ui.ToolbarDefs.sanitize(raw);
        if (!clean.equals(raw)) {
            sp.edit().putString("toolbar_items", clean).apply();
        }
        return clean;
    }

    public static void setToolbarItems(String value) {
        sp.edit().putString("toolbar_items",
                com.h.browser.ui.ToolbarDefs.sanitize(value)).apply();
    }

    public static boolean homeLogo() {
        return sp.getBoolean("home_logo", true);
    }

    public static void setHomeLogo(boolean value) {
        sp.edit().putBoolean("home_logo", value).apply();
    }

    public static int homeLogoScale() {
        return sp.getInt("home_logo_scale", 100);
    }

    public static void setHomeLogoScale(int value) {
        sp.edit().putInt("home_logo_scale", Math.max(60, Math.min(140, value))).apply();
    }

    public static boolean homeSearch() {
        return sp.getBoolean("home_search", true);
    }

    public static void setHomeSearch(boolean value) {
        sp.edit().putBoolean("home_search", value).apply();
    }

    public static String homeSearchHint() {
        String hint = sp.getString("home_search_hint", "搜索或输入网址");
        return hint == null || hint.trim().isEmpty() ? "搜索或输入网址" : hint;
    }

    public static void setHomeSearchHint(String value) {
        sp.edit().putString("home_search_hint",
                value == null || value.trim().isEmpty() ? "搜索或输入网址" : value.trim()).apply();
    }

    /** 主页由 WebView 渲染（关闭后回退原生 Logo + 胶囊）。 */
    public static boolean homeWebView() {
        return sp.getBoolean("home_webview", true);
    }

    public static void setHomeWebView(boolean value) {
        sp.edit().putBoolean("home_webview", value).apply();
    }

    /** 首页快捷站点宫格。 */
    public static boolean homeQuick() {
        return sp.getBoolean("home_quick", true);
    }

    public static void setHomeQuick(boolean value) {
        sp.edit().putBoolean("home_quick", value).apply();
    }

    /** 首页「最近访问」横向条。 */
    public static boolean homeRecent() {
        return sp.getBoolean("home_recent", false);
    }

    public static void setHomeRecent(boolean value) {
        sp.edit().putBoolean("home_recent", value).apply();
    }

    /** 首页固定站点，JSON 数组：[{"title":"","url":""}]，最多 8 条。 */
    public static String homePins() {
        String value = sp.getString("home_pins", "[]");
        return value == null || value.isEmpty() ? "[]" : value;
    }

    public static void setHomePins(String json) {
        sp.edit().putString("home_pins", json == null || json.isEmpty() ? "[]" : json).apply();
    }

    public static String skinId() {
        return sp.getString("skin_id", "h");
    }

    public static void setSkinId(String id) {
        sp.edit().putString("skin_id", id == null ? "h" : id).apply();
    }

    public static boolean monet() {
        return sp.getBoolean("monet", false);
    }

    public static void setMonet(boolean value) {
        sp.edit().putBoolean("monet", value).apply();
    }

    public static boolean externalPlayer() {
        return sp.getBoolean("external_player", true);
    }

    public static void setExternalPlayer(boolean value) {
        sp.edit().putBoolean("external_player", value).apply();
    }

    public static int readerFont() {
        return sp.getInt("reader_font", 18);
    }

    public static void setReaderFont(int value) {
        sp.edit().putInt("reader_font", Math.max(12, Math.min(32, value))).apply();
    }

    /** auto / light / dark / paper */
    public static String readerTheme() {
        String value = sp.getString("reader_theme", "auto");
        if (!"light".equals(value) && !"dark".equals(value) && !"paper".equals(value)) {
            return "auto";
        }
        return value;
    }

    public static void setReaderTheme(String value) {
        String theme = "light".equals(value) || "dark".equals(value) || "paper".equals(value)
                ? value : "auto";
        sp.edit().putString("reader_theme", theme).apply();
    }

    public static boolean readerRemember() {
        return sp.getBoolean("reader_remember", true);
    }

    public static void setReaderRemember(boolean value) {
        sp.edit().putBoolean("reader_remember", value).apply();
    }

    public static int homeBgDim() {
        return sp.getInt("home_bg_dim", 35);
    }

    public static void setHomeBgDim(int value) {
        sp.edit().putInt("home_bg_dim", Math.max(0, Math.min(80, value))).apply();
    }

    public static String menuOrder() {
        return sp.getString("menu_order", "");
    }

    public static int addressStyle() {
        return sp.getInt("address_style", 1);
    }

    public static boolean barAutoHide() {
        return sp.getBoolean("bar_autohide", true);
    }

    public static String orientationLabel() {
        String label = sp.getString("screen_orientation", "跟随系统");
        return label == null ? "跟随系统" : label;
    }

    public static int requestedOrientation() {
        switch (orientationLabel()) {
            case "自动":
                return android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR;
            case "竖屏":
                return android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            case "横屏":
                return android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
            default:
                return android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
        }
    }

    public static void setOrientation(int value) {
        String label;
        switch (value) {
            case android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR:
                label = "自动";
                break;
            case android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:
                label = "竖屏";
                break;
            case android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:
                label = "横屏";
                break;
            default:
                label = "跟随系统";
                break;
        }
        sp.edit().putString("screen_orientation", label).apply();
    }

    public static boolean incognitoDefault() {
        return sp.getBoolean("incognito", false);
    }

    public static void setIncognitoDefault(boolean value) {
        sp.edit().putBoolean("incognito", value).apply();
    }

    public static String aiBase() {
        return sp.getString("ai_base", "");
    }

    public static String aiKey() {
        return sp.getString("ai_key", "");
    }

    public static String aiModel() {
        return sp.getString("ai_model", "gpt-4o-mini");
    }

    public static void setAi(String base, String key, String model) {
        sp.edit().putString("ai_base", base).putString("ai_key", key).putString("ai_model", model).apply();
    }

    public static String transUrl() {
        return sp.getString("trans_url", "");
    }

    public static String transKey() {
        return sp.getString("trans_key", "");
    }

    public static String transTarget() {
        return sp.getString("trans_target", "zh");
    }

    public static void setTrans(String url, String key, String target) {
        sp.edit().putString("trans_url", url).putString("trans_key", key).putString("trans_target", target).apply();
    }

    public static float ttsSpeed() {
        return sp.getFloat("tts_speed", 1.0f);
    }

    public static void setTtsSpeed(float value) {
        sp.edit().putFloat("tts_speed", value).apply();
    }

    public static String davUrl() {
        return sp.getString("dav_url", "");
    }

    public static String davUser() {
        return secureValue("dav_user");
    }

    public static String davPass() {
        return secureValue("dav_pass");
    }

    public static String davBackupPass() {
        return secureValue("dav_backup_pass");
    }

    public static void setDavBackupPass(String pass) {
        String encrypted = SecurePrefs.encrypt(pass);
        sp.edit().putString("dav_backup_pass",
                encrypted.isEmpty() ? pass : encrypted).apply();
    }

    public static void setDav(String url, String user, String pass) {
        String encryptedUser = SecurePrefs.encrypt(user);
        String encryptedPass = SecurePrefs.encrypt(pass);
        sp.edit()
                .putString("dav_url", url)
                .putString("dav_user", encryptedUser.isEmpty() ? user : encryptedUser)
                .putString("dav_pass", encryptedPass.isEmpty() ? pass : encryptedPass)
                .apply();
    }

    // ---- 0.6.2 无撕裂体验计划（批次 11）新增项 ----

    /** 动效强度百分比：0 关闭 / 70 精简 / 100 标准 / 130 舒缓。 */
    public static int motionScale() {
        return sp.getInt("motion_scale", 100);
    }

    public static void setMotionScale(int value) {
        sp.edit().putInt("motion_scale", Math.max(0, Math.min(200, value))).apply();
    }

    /** 深色定时：开启后按起止时刻自动切换，覆盖「跟随系统」。 */
    public static boolean darkSchedule() {
        return sp.getBoolean("dark_schedule", false);
    }

    public static void setDarkSchedule(boolean value) {
        sp.edit().putBoolean("dark_schedule", value).apply();
    }

    /** 定时深色起点（分钟数，默认 22:00）。 */
    public static int darkStart() {
        return sp.getInt("dark_start", 22 * 60);
    }

    public static void setDarkStart(int minutes) {
        sp.edit().putInt("dark_start", Math.max(0, Math.min(24 * 60 - 1, minutes))).apply();
    }

    /** 定时深色终点（分钟数，默认 07:00）。 */
    public static int darkEnd() {
        return sp.getInt("dark_end", 7 * 60);
    }

    public static void setDarkEnd(int minutes) {
        sp.edit().putInt("dark_end", Math.max(0, Math.min(24 * 60 - 1, minutes))).apply();
    }

    /** 当前时刻是否落在定时深色区间内。 */
    public static boolean inDarkWindow() {
        if (!darkSchedule()) {
            return false;
        }
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        int now = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60
                + calendar.get(java.util.Calendar.MINUTE);
        int start = darkStart();
        int end = darkEnd();
        if (start == end) {
            return false;
        }
        return start < end ? (now >= start && now < end) : (now >= start || now < end);
    }

    /** 网页深色：0 关 / 1 跟随界面 / 2 强制。 */
    public static int webDarkMode() {
        if (!sp.contains("web_dark_mode")) {
            int migrated = sp.getBoolean("web_dark", false) ? 2 : 0;
            sp.edit().putInt("web_dark_mode", migrated).apply();
            return migrated;
        }
        int mode = sp.getInt("web_dark_mode", 0);
        return mode < 0 || mode > 2 ? 0 : mode;
    }

    public static void setWebDarkMode(int value) {
        sp.edit().putInt("web_dark_mode", Math.max(0, Math.min(2, value))).apply();
    }

    /** 结合界面深浅得到网页是否走深色：跟随界面时与界面一致。 */
    public static boolean webDarkFor(boolean nightUi) {
        int mode = webDarkMode();
        return mode == 2 || (mode == 1 && nightUi);
    }

    /** 界面圆角（自绘卡片/弹层），默认 24dp。 */
    public static int uiRadius() {
        return sp.getInt("ui_radius", 24);
    }

    public static void setUiRadius(int value) {
        sp.edit().putInt("ui_radius", Math.max(8, Math.min(40, value))).apply();
    }

    /** 工具栏图标大小百分比，默认 100。 */
    public static int toolbarIconScale() {
        return sp.getInt("toolbar_icon_scale", 100);
    }

    public static void setToolbarIconScale(int value) {
        sp.edit().putInt("toolbar_icon_scale", Math.max(80, Math.min(120, value))).apply();
    }

    /** 列表分隔线，默认开启。 */
    public static boolean listDivider() {
        return sp.getBoolean("list_divider", true);
    }

    public static void setListDivider(boolean value) {
        sp.edit().putBoolean("list_divider", value).apply();
    }

    /** 启动画面：0 Logo / 1 纯色。 */
    public static int splashStyle() {
        return sp.getInt("splash_style", 0);
    }

    public static void setSplashStyle(int value) {
        sp.edit().putInt("splash_style", value == 1 ? 1 : 0).apply();
    }

    /** 高对比度：描边与次要文字加深。 */
    public static boolean highContrast() {
        return sp.getBoolean("high_contrast", false);
    }

    public static void setHighContrast(boolean value) {
        sp.edit().putBoolean("high_contrast", value).apply();
    }

    /** 主页宫格列数，默认 4。 */
    public static int homeColumns() {
        int value = sp.getInt("home_columns", 4);
        return value < 4 || value > 6 ? 4 : value;
    }

    public static void setHomeColumns(int value) {
        sp.edit().putInt("home_columns", Math.max(4, Math.min(6, value))).apply();
    }

    /** 主页最近访问条数，默认 6。 */
    public static int homeRecentCount() {
        int value = sp.getInt("home_recent_count", 6);
        return value < 4 || value > 8 ? 6 : value;
    }

    public static void setHomeRecentCount(int value) {
        sp.edit().putInt("home_recent_count", Math.max(4, Math.min(8, value))).apply();
    }

    /** 主页 Logo 样式：0 渐变 / 1 纯色 / 2 文字。 */
    public static int homeLogoStyle() {
        int value = sp.getInt("home_logo_style", 0);
        return value < 0 || value > 2 ? 0 : value;
    }

    public static void setHomeLogoStyle(int value) {
        sp.edit().putInt("home_logo_style", Math.max(0, Math.min(2, value))).apply();
    }

    public static String homeLogoText() {
        String text = sp.getString("home_logo_text", "H");
        return text == null || text.trim().isEmpty() ? "H" : text.trim();
    }

    public static void setHomeLogoText(String value) {
        sp.edit().putString("home_logo_text",
                value == null || value.trim().isEmpty() ? "H" : value.trim()).apply();
    }

    /** 主页搜索框联想（与地址栏「搜索建议」相互独立），默认关闭。 */
    public static boolean homeSuggest() {
        return sp.getBoolean("home_suggest", false);
    }

    public static void setHomeSuggest(boolean value) {
        sp.edit().putBoolean("home_suggest", value).apply();
    }

    /** 主页背景模糊半径 0–24（0 表示不模糊）。 */
    public static int homeBgBlur() {
        return Math.max(0, Math.min(24, sp.getInt("home_bg_blur", 0)));
    }

    public static void setHomeBgBlur(int value) {
        sp.edit().putInt("home_bg_blur", Math.max(0, Math.min(24, value))).apply();
    }

    /** 地址栏联想条数，默认 8。 */
    public static int searchSuggestCount() {
        int value = sp.getInt("search_suggest_count", 8);
        return value < 4 || value > 8 ? 8 : value;
    }

    public static void setSearchSuggestCount(int value) {
        sp.edit().putInt("search_suggest_count", Math.max(4, Math.min(8, value))).apply();
    }

    /** 新标签打开搜索结果。 */
    public static boolean searchNewTab() {
        return sp.getBoolean("search_new_tab", false);
    }

    public static void setSearchNewTab(boolean value) {
        sp.edit().putBoolean("search_new_tab", value).apply();
    }

    /** 地址栏长按菜单项（逗号分隔的 id）。 */
    public static String addressMenuItems() {
        String raw = sp.getString("address_menu_items", "paste,copy,qr,refresh,engine");
        return raw == null || raw.trim().isEmpty() ? "paste,copy,qr,refresh,engine" : raw;
    }

    public static void setAddressMenuItems(String value) {
        sp.edit().putString("address_menu_items",
                value == null || value.trim().isEmpty() ? "paste,copy,qr,refresh,engine" : value)
                .apply();
    }

    /** 关闭标签后焦点：0 上一个 / 1 右侧 / 2 左侧。 */
    public static int closeTabFocus() {
        int value = sp.getInt("close_tab_focus", 1);
        return value < 0 || value > 2 ? 1 : value;
    }

    public static void setCloseTabFocus(int value) {
        sp.edit().putInt("close_tab_focus", Math.max(0, Math.min(2, value))).apply();
    }

    /** 新标签插入位置：0 末尾 / 1 当前右侧。 */
    public static int newTabPosition() {
        return sp.getInt("new_tab_position", 0) == 1 ? 1 : 0;
    }

    public static void setNewTabPosition(int value) {
        sp.edit().putInt("new_tab_position", value == 1 ? 1 : 0).apply();
    }

    /** 退出清理范围（三开关，迁移自旧 clear_on_exit）。 */
    public static boolean clearCookiesOnExit() {
        return sp.getBoolean("clear_cookies", sp.getBoolean("clear_on_exit", false));
    }

    public static void setClearCookiesOnExit(boolean value) {
        sp.edit().putBoolean("clear_cookies", value).apply();
    }

    public static boolean clearCacheOnExit() {
        return sp.getBoolean("clear_cache", sp.getBoolean("clear_on_exit", false));
    }

    public static void setClearCacheOnExit(boolean value) {
        sp.edit().putBoolean("clear_cache", value).apply();
    }

    public static boolean clearHistoryOnExit() {
        return sp.getBoolean("clear_history", sp.getBoolean("clear_on_exit", false));
    }

    public static void setClearHistoryOnExit(boolean value) {
        sp.edit().putBoolean("clear_history", value).apply();
    }

    /** 无痕模式禁止截图（FLAG_SECURE）。 */
    public static boolean incognitoSecure() {
        return sp.getBoolean("incognito_secure", false);
    }

    public static void setIncognitoSecure(boolean value) {
        sp.edit().putBoolean("incognito_secure", value).apply();
    }

    // ---- 应用内更新 ----

    /** 启动后自动检查新版本，默认开启。 */
    public static boolean updateAuto() {
        return sp.getBoolean("update_auto", true);
    }

    public static void setUpdateAuto(boolean value) {
        sp.edit().putBoolean("update_auto", value).apply();
    }

    /** 上次检查更新时间（毫秒），用于 24 小时节流。 */
    public static long updateLastCheck() {
        return sp.getLong("update_last_check", 0L);
    }

    public static void setUpdateLastCheck(long value) {
        sp.edit().putLong("update_last_check", value).apply();
    }

    /** 自动检查时选择「本次跳过」的版本号。 */
    public static String updateSkipVersion() {
        String value = sp.getString("update_skip_version", "");
        return value == null ? "" : value;
    }

    public static void setUpdateSkipVersion(String value) {
        sp.edit().putString("update_skip_version", value == null ? "" : value).apply();
    }

    /** 一次性迁移：把旧键补齐成新键，保证升级后观感不变。 */
    public static void migrateUi() {
        if (!sp.contains("motion_scale")) {
            sp.edit().putInt("motion_scale", 100).apply();
        }
        if (!sp.contains("ui_radius")) {
            sp.edit().putInt("ui_radius", 24).apply();
        }
        if (!sp.contains("toolbar_icon_scale")) {
            sp.edit().putInt("toolbar_icon_scale", 100).apply();
        }
        if (!sp.contains("home_columns")) {
            sp.edit().putInt("home_columns", 4).apply();
        }
        if (!sp.contains("home_recent_count")) {
            sp.edit().putInt("home_recent_count", 6).apply();
        }
        if (!sp.contains("search_suggest_count")) {
            sp.edit().putInt("search_suggest_count", 8).apply();
        }
        if (!sp.contains("web_dark_mode") && sp.getBoolean("web_dark", false)) {
            sp.edit().putInt("web_dark_mode", 2).apply();
        }
        if (!sp.contains("clear_cookies") && sp.getBoolean("clear_on_exit", false)) {
            sp.edit().putBoolean("clear_cookies", true).putBoolean("clear_cache", true)
                    .putBoolean("clear_history", true).apply();
        }
    }

    private static String secureValue(String key) {
        String stored = sp.getString(key, "");
        if (stored.isEmpty()) {
            return "";
        }
        if (stored.startsWith("gcm:") || stored.startsWith("b64:")) {
            return SecurePrefs.decrypt(stored);
        }
        String encrypted = SecurePrefs.encrypt(stored);
        if (!encrypted.isEmpty()) {
            sp.edit().putString(key, encrypted).apply();
        }
        return stored;
    }
}
