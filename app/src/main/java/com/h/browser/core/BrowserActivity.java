package com.h.browser.core;

import android.Manifest;
import android.app.Activity;
import android.app.SearchManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Picture;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.VelocityTracker;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.GeolocationPermissions;
import android.webkit.HttpAuthHandler;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.BuildConfig;
import com.h.browser.adblock.AdBlock;
import com.h.browser.ai.AiChatActivity;
import com.h.browser.data.Backup;
import com.h.browser.data.Db;
import com.h.browser.data.Prefs;
import com.h.browser.download.DownloadActivity;
import com.h.browser.download.Downloader;
import com.h.browser.ext.ExtensionBridge;
import com.h.browser.ext.ExtensionManager;
import com.h.browser.ext.ExtensionsActivity;
import com.h.browser.net.WebViewProxy;
import com.h.browser.privacy.Injection;
import com.h.browser.privacy.PermissionStore;
import com.h.browser.privacy.PrivacyNav;
import com.h.browser.privacy.PrivacyPrefs;
import com.h.browser.privacy.PrivacyStats;
import com.h.browser.privacy.SslExceptionStore;
import com.h.browser.privacy.TrustedChannel;
import com.h.browser.reader.ReaderActivity;
import com.h.browser.scanner.ScanActivity;
import com.h.browser.sniffer.MediaListActivity;
import com.h.browser.sniffer.MediaSniffer;
import com.h.browser.sync.SyncActivity;
import com.h.browser.theme.ThemeStore;
import com.h.browser.translate.Translator;
import com.h.browser.tts.ReadAloudService;
import com.h.browser.ui.BottomBlurStripView;
import com.h.browser.ui.G2Path;
import com.h.browser.ui.Glass;
import com.h.browser.ui.GlassDrawable;
import com.h.browser.ui.GlassPreset;
import com.h.browser.ui.GlassRenderer;
import com.h.browser.ui.GlassShadowView;
import com.h.browser.ui.GlassSheet;
import com.h.browser.ui.HMarkView;
import com.h.browser.ui.Haptics;
import com.h.browser.ui.InternalPages;
import com.h.browser.ui.LoadingLineView;
import com.h.browser.ui.MenuDefs;
import com.h.browser.ui.Motion;
import com.h.browser.ui.NativeBridge;
import com.h.browser.ui.SettingsActivity;
import com.h.browser.ui.SheetGesture;
import com.h.browser.ui.ThemeSwap;
import com.h.browser.ui.ToastBar;
import com.h.browser.ui.Ui;
import com.h.browser.ui.UndoBar;
import com.h.browser.ui.VideoGestureOverlay;
import com.h.browser.ui.WelcomeActivity;
import com.h.browser.userscript.CustomTheme;
import com.h.browser.userscript.GmBridge;
import com.h.browser.userscript.UserScriptInstaller;
import com.h.browser.userscript.UserScripts;
import com.h.browser.vault.VaultActivity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BrowserActivity extends AppCompatActivity {

    private static final int REQ_FILE = 1001;
    private static final int REQ_SCAN = 1002;
    private static final int REQ_FILL = 1003;
    private static final int REQ_IMPORT_BM = 1005;
    private static final int REQ_EXPORT_BM = 1006;
    private static final int REQ_EXPORT_HISTORY = 1007;
    private static final int REQ_PERM_MEDIA = 1008;
    private static final int REQ_PERM_LOCATION = 1009;
    private static final int REQ_FILE_PICK = 1010;
    private static final int REQ_WELCOME = 1011;
    private static final int MAX_TABS = 12;
    private static final int MAX_CLOSED = 8;
    private static final int MAX_THUMBS = 6;
    private static final int THUMB_WIDTH = 360;
    /** 最近关闭的标签（进程内有效，不落盘，无痕不入栈）。 */
    private static final ArrayDeque<ClosedTab> CLOSED = new ArrayDeque<>();
    private static final String LINK_JS = "(function(){if(window.__hLinkMenu)return;window.__hLinkMenu=1;"
            + "document.addEventListener('contextmenu',function(e){var t=e.target;"
            + "var a=t&&t.closest?t.closest('a'):null;var img=t&&t.closest?t.closest('img'):null;"
            + "if(!a&&!img)return;e.preventDefault();var s='';"
            + "try{if(window.__hAdSel)s=window.__hAdSel(a||img);}catch(x){}"
            + "try{HNative.showLinkMenu(a&&a.href?a.href:'',img&&img.src?img.src:'',s);}"
            + "catch(x){}},true);})();";
    private static String adPickJs;
    private static final String SCROLL_JS = "(function(){if(window.__hScrollHook)return;window.__hScrollHook=1;"
            + "var pend=0;"
            // 部分站点用内层容器滚动，window.pageYOffset 恒为 0，需要叠加实际滚动容器的偏移
            + "function cur(){var y=0;try{var se=document.scrollingElement||document.documentElement;"
            + "y=window.pageYOffset||se.scrollTop||0;}catch(e){}"
            + "try{var el=window.__hScrollEl;if(el&&el.scrollTop)y+=el.scrollTop;}catch(e){}"
            + "return Math.round(y);}"
            + "function post(){if(pend)return;pend=1;requestAnimationFrame(function(){pend=0;"
            + "try{HScroll.onScroll(cur());}catch(e){}});}"
            + "function mark(e){try{var t=e&&e.target;"
            + "if(t&&t.nodeType===1&&t!==document.documentElement&&t!==document.body"
            + "&&t.scrollTop>0)window.__hScrollEl=t;}catch(x){}post();}"
            + "window.addEventListener('scroll',mark,{passive:true,capture:true});"
            + "document.addEventListener('scroll',mark,{passive:true,capture:true});})();";

    private LinearLayout root;
    private LinearLayout column;
    private FrameLayout stage;
    private FrameLayout fullscreenHost;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private VideoGestureOverlay videoGesture;
    /** 已请求进入画中画：此时暂停 Activity 不能暂停 WebView，否则小窗是黑的。 */
    private boolean pipPending;
    private boolean barRevealStart;
    private float barRevealX;
    private float barRevealY;
    private FrameLayout webContainer;
    private FrameLayout errorOverlay;
    private TextView errorUrlView;
    private TextView httpFallbackView;
    private LinearLayout errorSuggestions;
    private TextView errorStatusView;
    private LinearLayout loadHintBar;
    private Runnable autoRetryTask;
    private FrameLayout pageHost;
    private FrameLayout homeOverlay;
    private FrameLayout homeBackdrop;
    private ImageView homeBackdropImage;
    private View homeBackdropDim;
    private ImageView homeBgImage;
    private View homeBgDim;
    private HMarkView homeLogo;
    private TextView homeLogoText;
    private LinearLayout homePill;
    private TextView homePillHint;
    private LinearLayout homeGrid;
    private TextView homeGridDone;
    private android.widget.HorizontalScrollView homeRecentScroll;
    private boolean homeEditing;
    /** 主页覆盖层是否已经历过首次布局（首次直接落位，不做淡入）。 */
    private boolean homeOverlayPrimed;
    private String homeSkinKey;
    private Boolean homeWebState;
    /** 窗口根底色当前值；主页显示时跟随皮肤，避免状态栏/导航栏区域露出系统浅底。 */
    private int windowBgApplied = Integer.MIN_VALUE;
    private final List<android.animation.ObjectAnimator> homeCellAnims = new ArrayList<>();
    private int homeBgVersionCache = -1;
    /** 主页布局版本（列数/最近数/Logo/联想），设置页变更后据此重载网页主页。 */
    private int homeLayoutVersionCache = -1;
    private int lastScrollY;
    private boolean barHidden;
    private android.app.Dialog menuDialog;
    private Boolean webDarkApplied;
    private View pageDim;
    private SwipeRefreshLayout refreshLayout;
    private AutoCompleteTextView address;
    private TextView titleView;
    private boolean editingAddress;
    private ImageButton clearButton;
    private LoadingLineView loadLine;
    private String lineUrl;
    private TextView retryButton;
    private String scriptPromptUrl;
    private boolean scriptPromptBusy;
    private boolean errorRetrying;
    private ImageButton backButton;
    private ImageButton forwardButton;
    private ImageButton menuButton;
    private ImageButton homeMenuButton;
    private ImageButton findButton;
    /** 当前标签是否在加载：刷新按钮据此在「刷新 / 停止」之间切换。 */
    private boolean pageLoading;
    private TextView tabCount;
    private LinearLayout toolbar;
    private LinearLayout bottomBar;
    private LinearLayout addressRow;
    private ImageButton addressAction;
    private ImageButton addressLead;
    private GlassDrawable bottomBarGlass;
    private GlassShadowView barShadow;
    private BottomBlurStripView bottomStrip;
    private LinearLayout homeBar;
    private ImageButton homeBackButton;
    private ImageButton homeForwardButton;
    private TextView homeTabCount;
    private final List<GlassDrawable> homeBarGlass = new ArrayList<>();
    private int imeLift;
    /** 键盘动画进行中：由 InsetsAnimation 直接驱动底栏位移，避免二次补间。 */
    private boolean imeAnimating;
    private boolean fullscreen;
    private String toolbarPref;
    private LinearLayout findBar;
    private EditText findInput;
    private TextView findCount;
    private float touchStartX;
    private float touchStartY;
    private int edgeStart;
    private boolean edgeHandled;
    private Runnable pendingPermGrant;
    private Runnable pendingPermDeny;
    private boolean sslDialogShowing;
    private String privacySignature;
    private int userScriptGeneration;
    private int extensionGeneration;
    private int themeGeneration;
    private volatile boolean pickerActive;
    private long lastLinkSheetAt;
    private com.h.browser.translate.PageTranslator.Job translateJob;
    private boolean pageTranslated;

    private final List<Tab> tabs = new ArrayList<>();
    private int current = -1;
    private int nextTabId = 1;
    private boolean settingAddress;
    private boolean restoredState;
    private int pendingScroll;
    private boolean suppressSelect;
    private int lastBarMode = -1;
    /** 上一个活动标签：关闭标签后「焦点回到上一个」用。 */
    private int previousTab = -1;
    private ValueCallback<Uri> legacyFileCallback;
    private ValueCallback<Uri[]> pendingFileCallback;
    private SuggestAdapter suggestionAdapter;
    /** 联想请求序号：只接受最新一次输入的结果。 */
    private int suggestSeq;
    private final android.os.Handler barHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable pendingAddressEdit = () -> {
        if (!editingAddress && !isFinishing()) {
            beginEdit();
        }
    };
    private long lastBarTapAt;
    private boolean barTapPending;
    private boolean barTapMoved;
    /** 长按地址条弹出快捷面板后，松开时不要再顺带进入编辑 */
    private boolean barLongPressed;
    /** 本次按下点是否位于工具栏/主页栏内（上滑开菜单用） */
    private boolean barSwipeFromBar;
    private float barDownX;
    private float barDownY;
    private boolean barMenuSwipe;
    private long lastBackAt;

    static final class Tab {
        final int id;
        final boolean incognito;
        WebView web;
        String url = "v://home";
        String title = "新标签";
        String urlBeforeLoad;
        String errorUrl;
        boolean errorPage;
        /** 已经自动重试过的地址，避免同一地址反复重试。 */
        String autoRetryFor;
        String httpsFrom;
        boolean needLoad;
        /** 标签面板缩略图；页面重新加载后置 stale，重新采集。 */
        Bitmap thumb;
        boolean thumbStale = true;

        Tab(int id, boolean incognito) {
            this.id = id;
            this.incognito = incognito;
        }
    }

    /** 最近关闭条目。 */
    static final class ClosedTab {
        final String url;
        final String title;

        ClosedTab(String url, String title) {
            this.url = url;
            this.title = title;
        }
    }

    /** 一条地址栏建议：展示用 label，实际打开用 value（"q:" 前缀表示搜索词）。 */
    static final class Suggestion {
        final String label;
        final String value;

        Suggestion(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    /** 地址栏建议适配器：过滤在后台线程算，结果回到主线程展示。 */
    private final class SuggestAdapter extends android.widget.BaseAdapter
            implements android.widget.Filterable {

        private final List<Suggestion> items = new ArrayList<>();
        private android.widget.Filter filter;

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Suggestion getItem(int position) {
            return position >= 0 && position < items.size() ? items.get(position) : null;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView view = convertView instanceof TextView ? (TextView) convertView
                    : (TextView) android.view.LayoutInflater.from(BrowserActivity.this)
                            .inflate(android.R.layout.simple_dropdown_item_1line, parent, false);
            Suggestion item = getItem(position);
            view.setText(item == null ? "" : item.label);
            return view;
        }

        @Override
        public android.widget.Filter getFilter() {
            if (filter == null) {
                filter = new android.widget.Filter() {
                    @Override
                    protected FilterResults performFiltering(CharSequence constraint) {
                        List<Suggestion> result = buildSuggestions(
                                constraint == null ? "" : constraint.toString().trim());
                        FilterResults results = new FilterResults();
                        results.values = result;
                        results.count = result.size();
                        return results;
                    }

                    @SuppressWarnings("unchecked")
                    @Override
                    protected void publishResults(CharSequence constraint, FilterResults results) {
                        items.clear();
                        if (results != null && results.values instanceof List) {
                            items.addAll((List<Suggestion>) results.values);
                        }
                        if (items.isEmpty()) {
                            notifyDataSetInvalidated();
                        } else {
                            notifyDataSetChanged();
                        }
                        // 建议变化后重算下拉高度，保持「一次展开到位」
                        sizeDropDown();
                        // 本地建议先出，Bing 联想词在后台拉取后追加
                        requestRemoteSuggestions(constraint == null
                                ? "" : constraint.toString().trim());
                    }
                };
            }
            return filter;
        }

        /** 合并联想词后整体替换列表。 */
        void setItems(List<Suggestion> next) {
            items.clear();
            items.addAll(next);
            notifyDataSetChanged();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.h.browser.ui.Ui.applyMonet(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        applySystemBars();
        setRequestedOrientation(Prefs.requestedOrientation());
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(Prefs.get().getBoolean("debug_web", false));
        }
        AdBlock.init(this);
        UserScripts.init(this);
        ExtensionManager.init(this);
        userScriptGeneration = UserScripts.generation();
        extensionGeneration = ExtensionManager.generation();
        themeGeneration = ThemeStore.generation();
        buildUi();
        com.h.browser.i18n.L.localize(root);
        boolean freshInstall = Prefs.firstRun();
        if (freshInstall) {
            Prefs.setFirstRun(false);
            startActivityForResult(new Intent(this, WelcomeActivity.class), REQ_WELCOME);
        }
        if (savedInstanceState == null) {
            showSplashOverlay();
        }
        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
            restoredState = true;
        }
        if (!restoredState) {
            presetStartupBarMode();
            if (!Prefs.stateRestore()) {
                Prefs.get().edit().remove("tabs_json").remove("tabs_current").apply();
            }
            root.post(() -> {
                if (isFinishing() || current >= 0) {
                    return;
                }
                if (!handleIntent(getIntent())
                        && !(Prefs.stateRestore() && restoreSession())) {
                    newTab(Prefs.homepage(), Prefs.incognitoDefault());
                }
            });
        }
        if (!freshInstall) {
            // 启动后静默检查更新，有新版本才弹窗
            root.postDelayed(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    com.h.browser.update.Updater.autoCheck(this);
                }
            }, 2500);
        }
    }

    private void applySystemBars() {
        if (Build.VERSION.SDK_INT >= 23) {
            boolean night = (getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            controller.setAppearanceLightStatusBars(!night);
            controller.setAppearanceLightNavigationBars(!night);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2001);
        }
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(R.color.surface));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            int barsBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            v.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0,
                    barsBottom);
            imeLift = Math.max(0,
                    insets.getInsets(WindowInsetsCompat.Type.ime()).bottom - barsBottom);
            if (!imeAnimating) {
                updateBottomBarLift();
            }
            return insets;
        });
        if (Build.VERSION.SDK_INT >= 30) {
            // 键盘弹出/收起时底栏跟随 IME 动画同速移动，不再事后补间
            ViewCompat.setWindowInsetsAnimationCallback(root,
                    new androidx.core.view.WindowInsetsAnimationCompat.Callback(
                            androidx.core.view.WindowInsetsAnimationCompat.Callback
                                    .DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                        @Override
                        public androidx.core.view.WindowInsetsCompat onProgress(
                                androidx.core.view.WindowInsetsCompat insets,
                                List<androidx.core.view.WindowInsetsAnimationCompat> running) {
                            boolean ime = false;
                            for (androidx.core.view.WindowInsetsAnimationCompat animation : running) {
                                if ((animation.getTypeMask()
                                        & WindowInsetsCompat.Type.ime()) != 0) {
                                    ime = true;
                                    break;
                                }
                            }
                            if (ime && (editingAddress || isFindVisible())) {
                                imeAnimating = true;
                                int imeBottom = insets.getInsets(
                                        WindowInsetsCompat.Type.ime()).bottom;
                                int barsBottom = insets.getInsets(
                                        WindowInsetsCompat.Type.systemBars()).bottom;
                                applyBarLift(-Math.max(0, imeBottom - barsBottom));
                            }
                            return insets;
                        }

                        @Override
                        public void onEnd(
                                androidx.core.view.WindowInsetsAnimationCompat animation) {
                            if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0) {
                                imeAnimating = false;
                                updateBottomBarLift();
                            }
                        }
                    });
        }
        setContentView(root);

        stage = new FrameLayout(this);
        root.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(color(R.color.surface));
        stage.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stage.setClipChildren(false);
        stage.setClipToPadding(false);
        bottomStrip = new BottomBlurStripView(this);
        stage.addView(bottomStrip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.BOTTOM));
        // 垫层自身布局完成后立即对位，避免等下一帧导致底栏与模糊错开一帧
        bottomStrip.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (v.getHeight() > 1 && v.getVisibility() == View.VISIBLE) {
                syncBottomStrip();
            }
        });
        barShadow = new GlassShadowView(this);
        barShadow.setVisibility(View.GONE);
        stage.addView(barShadow, new FrameLayout.LayoutParams(0, 0));
        addressRow = new LinearLayout(this);
        addressRow.setOrientation(LinearLayout.HORIZONTAL);
        addressRow.setGravity(Gravity.CENTER_VERTICAL);
        addressRow.setPadding(dp(4), 0, dp(4), 0);
        GradientDrawable pillBg = new GradientDrawable();
        // R93 夜间地址条是白色 14% 覆盖，日间约 #EFEFEF
        pillBg.setColor(Glass.night(this) ? 0x24FFFFFF : 0x99E8E8E8);
        pillBg.setCornerRadius(dp(20));
        addressRow.setBackground(pillBg);

        addressLead = toolButton(R.drawable.ic_search, "搜索或输入网址", v -> {
            Tab tab = currentTab();
            if (tab != null && (!UrlUtils.isInternal(tab.url) || isDataPage(tab.url))) {
                showSiteInfo();
            } else {
                beginEdit();
            }
        });
        addressRow.addView(addressLead, new LinearLayout.LayoutParams(dp(40), dp(40)));

        FrameLayout titleHost = new FrameLayout(this);
        titleView = new TextView(this);
        titleView.setTextSize(16);
        titleView.setTextColor(color(R.color.on_surface_variant));
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        titleView.setPadding(dp(8), 0, dp(8), 0);
        titleView.setText("主页");
        titleView.setBackground(selectableBackground());
        // 点击事件由 observeBarGesture 统一判定（单击延迟进编辑、双击回顶部），这里只保留按压反馈
        titleView.setOnClickListener(v -> { });
        titleHost.addView(titleView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40), Gravity.CENTER));

        address = new AutoCompleteTextView(this);
        address.setBackground(null);
        address.setHint("搜索或输入网址");
        address.setTextSize(16);
        address.setSingleLine(true);
        // 建议由 SuggestAdapter 的 Filter 计算：书签 → 历史 → 搜索
        address.setThreshold(1);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(6), 0, dp(4), 0);
        address.setTextColor(color(R.color.on_surface));
        address.setHintTextColor(color(R.color.on_surface_variant));
        address.setVisibility(View.GONE);
        titleHost.addView(address, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40), Gravity.CENTER));
        suggestionAdapter = new SuggestAdapter();
        address.setAdapter(suggestionAdapter);
        address.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEND
                    || (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER)) {
                submitAddress();
                return true;
            }
            return false;
        });
        // 硬件键盘的回车不走 IME action，会先触发焦点转移并清空输入，这里直接拦截
        address.setOnKeyListener((v, keyCode, event) -> {
            if (event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN
                    && keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                submitAddress();
                return true;
            }
            return false;
        });
        address.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                address.selectAll();
                updateClearButton();
            } else if (editingAddress) {
                endEdit();
            }
        });
        address.setOnItemClickListener((parent, view, position, id) -> {
            Suggestion picked = suggestionAdapter.getItem(position);
            if (picked == null) {
                return;
            }
            search(picked.value.startsWith("q:") ? picked.value.substring(2) : picked.value);
            address.clearFocus();
            hideKeyboard();
        });
        address.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateClearButton();
            }
        });
        addressRow.addView(titleHost, new LinearLayout.LayoutParams(0, dp(40), 1f));

        clearButton = toolButton(R.drawable.ic_close, "清除地址", v -> {
            address.setText("");
            address.requestFocus();
            showKeyboard();
        });
        clearButton.setVisibility(View.GONE);
        addressRow.addView(clearButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        addressAction = toolButton(R.drawable.ic_scan, "扫描二维码", v -> {
            Tab tab = currentTab();
            // 只有真正的首页才提供扫码；内页（书签/历史等）与网页一样是刷新/停止
            if (tab != null && UrlUtils.isHome(tab.url)) {
                startScan();
            } else if (pageLoading) {
                stopLoad();
            } else {
                reloadOrStop();
            }
        });
        addressRow.addView(addressAction, new LinearLayout.LayoutParams(dp(40), dp(40)));

        // 非编辑态长按地址条 → 快捷操作面板；编辑态交给文本选择
        View.OnLongClickListener addressLongClick = v -> {
            if (editingAddress) {
                return false;
            }
            barLongPressed = true;
            barHandler.removeCallbacks(pendingAddressEdit);
            showAddressMenu();
            return true;
        };
        addressRow.setOnLongClickListener(addressLongClick);
        titleView.setOnLongClickListener(addressLongClick);

        findBar = buildFindBar();
        // Via 的页内查找是浮在底栏上方的圆角卡片，不再占用页面顶部
        FrameLayout.LayoutParams findParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        findParams.setMargins(dp(12), 0, dp(12), dp(88));
        stage.addView(findBar, findParams);
        findBar.setVisibility(View.GONE);

        webContainer = new FrameLayout(this);
        refreshLayout = new SwipeRefreshLayout(this);
        refreshLayout.setColorSchemeColors(com.h.browser.ui.Ui.primary(this));
        refreshLayout.setEnabled(Prefs.pullRefresh());
        refreshLayout.setOnRefreshListener(() -> {
            Haptics.longPress(toolbar == null ? root : toolbar);
            if (barHidden) {
                barHidden = false;
                updateBottomBarLift();
            }
            WebView web = currentWeb();
            if (web != null) {
                web.reload();
            } else {
                refreshLayout.setRefreshing(false);
            }
        });
        // 默认实现只检查直接子 View（pageHost 是个 FrameLayout，永远“到顶”），
        // 会在页面中部抢走向下拖拽手势；改为查询当前 WebView 的真实滚动位置。
        refreshLayout.setOnChildScrollUpCallback((parent, child) -> {
            WebView web = currentWeb();
            return web != null && web.canScrollVertically(-1);
        });
        pageHost = new FrameLayout(this);
        refreshLayout.addView(pageHost, new SwipeRefreshLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        webContainer.addView(refreshLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 夜间模式与 R93 一致：网页整体压暗约 30%，主页/内部页不受影响
        pageDim = new View(this);
        pageDim.setBackgroundColor(0xFF000000);
        pageDim.setAlpha(0.3f);
        pageDim.setVisibility(View.GONE);
        webContainer.addView(pageDim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildHomeOverlay();
        buildLoadHint();
        column.addView(webContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setPadding(0, 0, 0, 0);
        bottomBar.setClipChildren(false);
        loadLine = new LoadingLineView(this);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        lineParams.setMargins(dp(14), dp(8), dp(14), 0);
        bottomBar.addView(loadLine, lineParams);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        rowParams.setMargins(dp(17), dp(Glass.addressGap()), dp(17), 0);
        if (Prefs.addressTop()) {
            // 置顶模式：地址行单独占一条，插在进度条之前；底栏只留工具栏
            LinearLayout addressHost = new LinearLayout(this);
            addressHost.setOrientation(LinearLayout.VERTICAL);
            addressHost.setBackgroundColor(color(R.color.surface));
            LinearLayout.LayoutParams topParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            topParams.setMargins(dp(17), dp(8), dp(17), dp(6));
            addressHost.addView(addressRow, topParams);
            column.addView(addressHost, 0);
        } else {
            bottomBar.addView(addressRow, rowParams);
        }

        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(2), 0, dp(2), 0);
        bottomBar.addView(toolbar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        stage.addView(bottomBar, bottomBarLayoutParams());
        bottomBar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (Glass.floatingToolbar() && v.getWidth() > 0 && v.getHeight() > 0) {
                G2Path.applyOutline(v, dp(Glass.outerRadius()), Glass.curve() / 100f);
            }
            syncBarShadow(v);
            // 查找卡片始终贴在底栏上方，底栏高度变化（地址栏置顶/隐藏）时同步
            if (findBar != null && findBar.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) findBar.getLayoutParams();
                int margin = v.getHeight()
                        + (Glass.floatingToolbar() ? dp(Glass.toolbarMargin()) : 0) + dp(12);
                if (lp.bottomMargin != margin) {
                    lp.bottomMargin = margin;
                    findBar.setLayoutParams(lp);
                }
            }
        });
        buildToolbar();
        applyToolbarStyle();
        buildHomeBar(stage);
        updateBarMode();

        fullscreenHost = new FrameLayout(this);
        fullscreenHost.setBackgroundColor(0xFF000000);
        fullscreenHost.setVisibility(View.GONE);
        stage.addView(fullscreenHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private FrameLayout.LayoutParams bottomBarLayoutParams() {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        int margin = Glass.floatingToolbar() ? dp(Glass.toolbarMargin()) : 0;
        params.setMargins(margin, 0, margin, margin);
        return params;
    }

    /**
     * 主页三段式悬浮栏（参考 mafari SafariSplit）：后退/前进、搜索、标签+菜单
     * 各自一块玻璃，仅主页显示；网页与编辑地址时回到两行整卡。
     */
    private void buildHomeBar(ViewGroup stage) {
        homeMenuButton = null;
        homeBar = new LinearLayout(this);
        homeBar.setOrientation(LinearLayout.HORIZONTAL);
        homeBar.setGravity(Gravity.CENTER_VERTICAL);
        homeBar.setClipChildren(false);
        homeBar.setClipToPadding(false);

        LinearLayout left = buildHomeSegment();
        homeBackButton = toolButton(R.drawable.ic_back, "后退", v -> goBack());
        longPress(homeBackButton, () -> closeTab(current, true, true));
        left.addView(homeBackButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
        homeForwardButton = toolButton(R.drawable.ic_forward, "前进", v -> goForward());
        longPress(homeForwardButton, this::forceReload);
        left.addView(homeForwardButton, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout middle = buildHomeSegment();
        middle.setClickable(true);
        middle.setContentDescription("搜索或输入网址");
        middle.setOnClickListener(v -> beginEdit());
        androidx.appcompat.widget.AppCompatImageView searchIcon =
                new androidx.appcompat.widget.AppCompatImageView(this);
        searchIcon.setImageResource(R.drawable.ic_search);
        searchIcon.setColorFilter(color(R.color.on_surface_variant));
        searchIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        searchIcon.setPadding(dp(11), dp(11), dp(5), dp(11));
        middle.addView(searchIcon, new LinearLayout.LayoutParams(dp(40), dp(44)));
        TextView hint = new TextView(this);
        hint.setText("搜索");
        hint.setTextSize(15);
        hint.setTextColor(color(R.color.on_surface_variant));
        hint.setSingleLine(true);
        middle.addView(hint, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageButton scan = toolButton(R.drawable.ic_scan, "扫描二维码", v -> startScan());
        middle.addView(scan, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout right = buildHomeSegment();
        FrameLayout tabHolder = new FrameLayout(this);
        ImageButton homeTabs = toolButton(R.drawable.ic_tabs_count, "标签页", v -> showTabs());
        longPress(homeTabs, () -> newTab(Prefs.homepage(), true));
        tabHolder.addView(homeTabs,
                new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        homeTabCount = new TextView(this);
        homeTabCount.setTextSize(11);
        homeTabCount.setGravity(Gravity.CENTER);
        homeTabCount.setTextColor(color(R.color.on_surface));
        homeTabCount.setIncludeFontPadding(false);
        homeTabCount.setSingleLine(true);
        tabHolder.addView(homeTabCount, new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER));
        right.addView(tabHolder, new LinearLayout.LayoutParams(dp(44), dp(44)));
        homeMenuButton = toolButton(R.drawable.ic_menu, "菜单", v -> showMenu());
        longPress(homeMenuButton, this::openSettings);
        right.addView(homeMenuButton, new LinearLayout.LayoutParams(dp(44), dp(44)));

        homeBar.addView(left, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)));
        LinearLayout.LayoutParams middleParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        middleParams.setMargins(dp(8), 0, dp(8), 0);
        homeBar.addView(middle, middleParams);
        homeBar.addView(right, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52)));
        // 三段同时入镜会互相污染快照，捕获时互相当作隐藏项
        for (GlassDrawable g : homeBarGlass) {
            g.addCaptureHide(left);
            g.addCaptureHide(middle);
            g.addCaptureHide(right);
        }
        homeBar.setVisibility(View.GONE);
        stage.addView(homeBar, bottomBarLayoutParams());
        updateTabCount();
    }

    private LinearLayout buildHomeSegment() {
        LinearLayout segment = new LinearLayout(this);
        segment.setOrientation(LinearLayout.HORIZONTAL);
        segment.setGravity(Gravity.CENTER_VERTICAL);
        segment.setClipChildren(false);
        segment.setClipToPadding(false);
        final int radiusDp = 26;
        if (Glass.enabled() && Build.VERSION.SDK_INT >= 26) {
            GlassDrawable glass = new GlassDrawable(getWindow(), true, radiusDp, Glass.curve());
            glass.setDrawShadow(false);
            homeBarGlass.add(glass);
            segment.setBackground(glass);
        } else if (Glass.enabled()) {
            segment.setBackground(Glass.panel(this, radiusDp));
        } else {
            GradientDrawable solid = new GradientDrawable();
            solid.setColor(color(R.color.surface_container));
            solid.setCornerRadius(dp(radiusDp));
            segment.setBackground(solid);
        }
        if (Build.VERSION.SDK_INT >= 21) {
            segment.setElevation(dp(6));
        }
        segment.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                G2Path.applyOutline(v, dp(radiusDp), Glass.curve() / 100f));
        return segment;
    }

    /**
     * 冷启动首帧就按目标页面决定栏型，避免先闪两行底栏再切三段。
     */
    private void presetStartupBarMode() {
        if (Prefs.addressTop()) {
            // 置顶模式没有三段悬浮栏，交给 updateBarMode 决定即可
            return;
        }
        String url = startupUrl();
        if (url == null || !UrlUtils.isHome(url)) {
            return;
        }
        if (homeBar != null) {
            homeBar.setVisibility(View.VISIBLE);
        }
        if (bottomBar != null) {
            bottomBar.setVisibility(View.GONE);
        }
        if (barShadow != null) {
            barShadow.setVisibility(View.GONE);
        }
        if (bottomStrip != null) {
            bottomStrip.clear();
        }
        lastBarMode = 1;
        for (GlassDrawable g : homeBarGlass) {
            g.refreshAfterIdle();
        }
    }

    private String startupUrl() {
        Intent intent = getIntent();
        if (intent != null) {
            String action = intent.getAction();
            if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
                String data = intent.getData().toString();
                if (isIncomingUrlAllowed(data)) {
                    return data;
                }
            }
            if (Intent.ACTION_WEB_SEARCH.equals(action)) {
                String query = intent.getStringExtra(SearchManager.QUERY);
                if (query != null) {
                    return UrlUtils.toUrl(query);
                }
            } else {
                String extra = intent.getStringExtra("url");
                if (extra != null && !extra.isEmpty()) {
                    return extra;
                }
            }
        }
        String json = Prefs.get().getString("tabs_json", "");
        if (!json.isEmpty()) {
            try {
                JSONArray array = new JSONArray(json);
                if (array.length() > 0) {
                    int index = Math.max(0,
                            Math.min(Prefs.get().getInt("tabs_current", 0), array.length() - 1));
                    JSONObject object = array.optJSONObject(index);
                    String saved = object == null ? "" : object.optString("url", "");
                    if (!saved.isEmpty()) {
                        return saved;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return Prefs.homepage();
    }

    /**
     * 外部应用投递进来的地址：只放行网页与内建页，
     * 挡住 javascript:/file:/intent: 这类能执行脚本或读本地文件的 scheme。
     */
    private static boolean isIncomingUrlAllowed(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String scheme;
        try {
            scheme = Uri.parse(url).getScheme();
        } catch (Throwable t) {
            return false;
        }
        if (scheme == null) {
            return false;
        }
        scheme = scheme.toLowerCase(java.util.Locale.US);
        return "http".equals(scheme) || "https".equals(scheme) || "v".equals(scheme);
    }

    private void updateBarMode() {
        Tab tab = currentTab();
        if (tab == null && lastBarMode >= 0) {
            return;
        }
        boolean home = tab != null && isHomeTab(tab);
        // 内页（书签/历史/关于等）由页面自带顶栏承担返回与操作，不再叠一层地址栏与工具栏
        boolean inner = tab != null && !home && UrlUtils.isInternal(tab.url) && !isDataPage(tab.url);
        // 地址栏置顶时不再使用主页三段悬浮栏，避免顶部/底部双栏
        boolean split = home && !editingAddress && !fullscreen && !Prefs.addressTop()
                && homeBar != null && Glass.floatingToolbar();
        int mode = fullscreen ? 2 : (split ? 1 : (inner ? 3 : 0));
        if ((split || fullscreen) && barHidden) {
            barHidden = false;
            updateBottomBarLift();
        }
        boolean showHomeBar = split;
        boolean showBottomBar = !split && !fullscreen && !inner;
        boolean showShadow = showBottomBar && Glass.enabled() && Glass.floatingToolbar();
        if (split) {
            updateTabCount();
            if (homeBackButton != null) {
                homeBackButton.setAlpha(1f);
            }
            if (homeForwardButton != null) {
                homeForwardButton.setAlpha(1f);
            }
        }
        // 首次布局或最终形态没变时直接落位，避免首帧动画
        boolean animate = lastBarMode >= 0 && mode != lastBarMode && Motion.enabled(this);
        lastBarMode = mode;
        if (!animate) {
            if (homeBar != null) {
                homeBar.animate().cancel();
                homeBar.setAlpha(1f);
                homeBar.setVisibility(showHomeBar ? View.VISIBLE : View.GONE);
            }
            if (bottomBar != null) {
                bottomBar.animate().cancel();
                bottomBar.setAlpha(1f);
                bottomBar.setVisibility(showBottomBar ? View.VISIBLE : View.GONE);
            }
            if (barShadow != null) {
                barShadow.animate().cancel();
                barShadow.setAlpha(1f);
                barShadow.setVisibility(showShadow ? View.VISIBLE : View.GONE);
            }
            if (split) {
                if (bottomStrip != null) {
                    bottomStrip.clear();
                }
                for (GlassDrawable g : homeBarGlass) {
                    g.refreshAfterIdle();
                }
            } else {
                syncBottomStrip();
            }
            return;
        }
        swapBars(showHomeBar, showBottomBar, showShadow);
    }

    /**
     * 主页三段栏与普通两行栏的交叉淡入：新栏淡入并轻微下落，旧栏淡出后隐藏，
     * 淡出期间禁用点击，避免两套栏同屏时被误触。
     */
    private void swapBars(boolean showHomeBar, boolean showBottomBar, boolean showShadow) {
        final View in = showHomeBar ? homeBar : showBottomBar ? bottomBar : null;
        final View out = showHomeBar ? bottomBar : showBottomBar ? homeBar
                : (bottomBar != null && bottomBar.getVisibility() == View.VISIBLE
                ? bottomBar : homeBar);
        long duration = Motion.duration(this, Motion.FAST);
        if (in != null) {
            in.animate().cancel();
            in.setVisibility(View.VISIBLE);
            in.setAlpha(0f);
            in.setTranslationY(dp(8));
            in.animate().alpha(1f).translationY(0f).setDuration(duration)
                    .setInterpolator(Motion.enter()).start();
        }
        if (out != null && out != in) {
            out.animate().cancel();
            out.setEnabled(false);
            out.animate().alpha(0f).setDuration(duration).setInterpolator(Motion.exit())
                    .withEndAction(() -> {
                        out.setVisibility(View.GONE);
                        out.setAlpha(1f);
                        out.setEnabled(true);
                        updateBottomBarLift();
                    }).start();
        }
        if (barShadow != null) {
            barShadow.animate().cancel();
            if (showShadow) {
                barShadow.setVisibility(View.VISIBLE);
                barShadow.setAlpha(0f);
                barShadow.animate().alpha(1f).setDuration(duration)
                        .setInterpolator(Motion.standard()).start();
            } else if (barShadow.getVisibility() == View.VISIBLE) {
                barShadow.animate().alpha(0f).setDuration(duration)
                        .setInterpolator(Motion.standard())
                        .withEndAction(() -> {
                            barShadow.setVisibility(View.GONE);
                            barShadow.setAlpha(1f);
                        }).start();
            }
        }
        if (showHomeBar) {
            if (bottomStrip != null) {
                bottomStrip.clear();
            }
            for (GlassDrawable g : homeBarGlass) {
                g.refreshAfterIdle();
            }
        } else {
            syncBottomStrip();
        }
    }

    private boolean isHomeTab(Tab tab) {
        if (tab == null) {
            return false;
        }
        if (UrlUtils.isHome(tab.url)) {
            return true;
        }
        if (!UrlUtils.isInternal(tab.url)) {
            return false;
        }
        try {
            return tab.web != null && UrlUtils.isHome(tab.web.getUrl());
        } catch (Throwable t) {
            return false;
        }
    }

    private static String internalFromTitle(String title) {
        if (title == null) {
            return null;
        }
        switch (title) {
            case "主页":
                return "v://home";
            case "书签":
                return "v://bookmarks";
            case "历史":
                return "v://history";
            case "拦截日志":
                return "v://log";
            case "隐私报告":
                return "v://privacy";
            case "关于":
                return "v://about";
            default:
                return null;
        }
    }

    private void assignPageUrl(Tab tab, String url) {
        if (tab == null || url == null || "about:blank".equals(url)
                || url.startsWith("data:") || url.startsWith("blob:")
                || url.startsWith("v://error")) {
            return;
        }
        tab.url = url;
    }

    private void applyToolbarStyle() {
        if (bottomBar == null || toolbar == null) {
            return;
        }
        bottomBar.setLayoutParams(bottomBarLayoutParams());
        int radiusDp = Glass.floatingToolbar() ? Glass.outerRadius() : 0;
        float curve = Glass.curve() / 100f;
        boolean glass = Glass.enabled() && Glass.floatingToolbar();
        boolean snapshot = glass && Build.VERSION.SDK_INT >= 26;
        if (bottomBarGlass != null) {
            bottomBarGlass.release();
            bottomBarGlass = null;
        }
        if (snapshot) {
            bottomBarGlass = new GlassDrawable(getWindow(), true, radiusDp, Glass.curve());
            bottomBarGlass.addCaptureHide(barShadow);
            bottomBarGlass.addCaptureHide(bottomStrip);
            bottomBarGlass.setOnBuilt(() -> syncBarShadow(bottomBar));
            bottomBar.setBackground(bottomBarGlass);
        } else if (glass) {
            bottomBar.setBackground(Glass.panel(this, radiusDp));
        } else {
            GradientDrawable solid = new GradientDrawable();
            solid.setColor(color(R.color.surface_container));
            solid.setCornerRadius(dp(radiusDp));
            bottomBar.setBackground(solid);
        }
        if (barShadow != null) {
            barShadow.setVisibility(glass ? View.VISIBLE : View.GONE);
            if (glass) {
                GlassPreset p = Glass.preset();
                barShadow.setShape(radiusDp, Glass.curve());
                barShadow.setShadow(p.shadowAlpha, p.shadowSpreadDp + 8f, p.shadowSigmaDp);
                if (bottomBarGlass != null) {
                    bottomBarGlass.setDrawShadow(false);
                }
                bottomBar.post(() -> syncBarShadow(bottomBar));
            }
        }
        if (Build.VERSION.SDK_INT >= 21) {
            // 快照玻璃自带离屏阴影，关掉系统 elevation 避免双层叠加
            bottomBar.setElevation(dp(snapshot ? 0 : (glass ? 6 : 0)));
            bottomBar.setClipToOutline(false);
        }
        final int outlineRadius = radiusDp;
        final float outlineCurve = curve;
        bottomBar.post(() -> G2Path.applyOutline(bottomBar, dp(outlineRadius), outlineCurve));
        toolbar.setBackground(null);
        if (Build.VERSION.SDK_INT >= 21) {
            toolbar.setElevation(0);
        }
        // 工具栏图标大小：只缩放图标本体，按钮点击区域与布局保持不变
        applyIconScale(toolbar, Prefs.toolbarIconScale() / 100f);
        bottomBar.invalidate();
    }

    /** 递归缩放工具栏内的图标按钮（不影响布局与点击区域）。 */
    private void applyIconScale(View view, float scale) {
        if (view instanceof ImageButton) {
            view.setScaleX(scale);
            view.setScaleY(scale);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyIconScale(group.getChildAt(i), scale);
            }
        }
    }

    private void syncBarShadow(View bar) {
        syncBottomStrip();
        if (barShadow == null || barShadow.getVisibility() != View.VISIBLE
                || bar.getWidth() < 2 || bar.getHeight() < 2) {
            return;
        }
        float spread = barShadow.spreadPx();
        int w = bar.getWidth() + Math.round(spread * 2);
        int h = bar.getHeight() + Math.round(spread * 2 + dp(6));
        int left = Math.round(bar.getLeft() - spread);
        int top = Math.round(bar.getTop() - spread);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) barShadow.getLayoutParams();
        if (lp.width != w || lp.height != h || lp.leftMargin != left
                || lp.topMargin != top) {
            lp.width = w;
            lp.height = h;
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.leftMargin = left;
            lp.topMargin = top;
            barShadow.setLayoutParams(lp);
        }
        barShadow.setTranslationY(bar.getTranslationY());
        if (bottomBarGlass != null && bottomBarGlass.backdrop() != null && Glass.progressive()) {
            // R93 的卡片阴影是压暗后的模糊页面，白天轻微、夜间更实
            barShadow.setBackdrop(bottomBarGlass.backdrop(),
                    spread - bottomBarGlass.offsetX(),
                    spread - bottomBarGlass.offsetY(),
                    Glass.night(this) ? 0.34f : 0.18f);
        } else {
            barShadow.clearBackdrop();
        }
    }

    /**
     * 底栏下方的模糊垫层（R93 导航区）：同一张窗口快照，压暗后铺满底部 23dp。
     * 快照已含夜间 30% 压暗，因此昼夜暗化系数接近，只差一点对比。
     */
    private void syncBottomStrip() {
        if (bottomStrip == null) {
            return;
        }
        boolean show = bottomBar != null && bottomBarGlass != null
                && bottomBarGlass.backdrop() != null && Glass.progressive()
                && bottomBar.getVisibility() == View.VISIBLE;
        if (!show) {
            bottomStrip.clear();
            return;
        }
        if (bottomStrip.getHeight() < 2) {
            // 首次布局尚未完成，等下一帧再对位
            bottomStrip.post(this::syncBottomStrip);
            return;
        }
        bottomStrip.setBackdrop(bottomBarGlass.backdrop(),
                bottomBar.getLeft() - bottomBarGlass.offsetX() - bottomStrip.getLeft(),
                bottomBar.getTop() - bottomBarGlass.offsetY() - bottomStrip.getTop(),
                Glass.night(this));
    }

    /** 直接设置底栏四件套位移（键盘动画逐帧调用，不再二次补间）。 */
    private void applyBarLift(float target) {
        if (homeBar != null) {
            homeBar.animate().cancel();
            homeBar.setTranslationY(target);
        }
        if (bottomBar != null) {
            bottomBar.animate().cancel();
            bottomBar.setTranslationY(target);
        }
        if (barShadow != null) {
            barShadow.animate().cancel();
            barShadow.setTranslationY(target);
        }
        if (bottomStrip != null) {
            bottomStrip.animate().cancel();
            bottomStrip.setTranslationY(target);
        }
    }

    private void updateBottomBarLift() {
        if (bottomBar == null) {
            return;
        }
        float hiddenOffset = bottomBar.getHeight() > 0
                ? bottomBar.getHeight() + dp(Glass.toolbarMargin()) + dp(12)
                : dp(120);
        float target = editingAddress || isFindVisible()
                ? -imeLift : (barHidden ? hiddenOffset : 0f);
        List<View> views = new ArrayList<>(5);
        if (homeBar != null) {
            views.add(homeBar);
        }
        if (bottomBar != null) {
            views.add(bottomBar);
        }
        if (barShadow != null) {
            views.add(barShadow);
        }
        if (bottomStrip != null) {
            views.add(bottomStrip);
        }
        if (findBar != null && findBar.getVisibility() == View.VISIBLE) {
            views.add(findBar);
        }
        boolean changed = false;
        for (View view : views) {
            if (Math.abs(view.getTranslationY() - target) > 0.5f) {
                changed = true;
                break;
            }
        }
        if (!changed) {
            return;
        }
        // 四件套同一个 AnimatorSet，避免底栏、阴影、垫层各动各的产生撕裂
        Motion.lift(views.toArray(new View[0]), target, Motion.BAR, null);
    }

    /** 向下滚动的累计量：滞回用，方向反转即清零。 */
    private int scrollAccum;

    private void handlePageScroll(int y) {
        Tab tab = currentTab();
        boolean page = tab != null && tab.web != null
                && !UrlUtils.isInternal(tab.url) && !isDataPage(tab.url);
        if (!Prefs.barAutoHide() || fullscreen || editingAddress || !page) {
            lastScrollY = y;
            scrollAccum = 0;
            if (barHidden) {
                barHidden = false;
                updateBottomBarLift();
            }
            return;
        }
        int delta = y - lastScrollY;
        // 忽略 3px 以内的回弹噪声，方向反转时清零累计，避免来回抖
        if (Math.abs(delta) >= 3) {
            if ((delta > 0 && scrollAccum < 0) || (delta < 0 && scrollAccum > 0)) {
                scrollAccum = 0;
            }
            scrollAccum += delta;
        }
        if (y <= 16) {
            scrollAccum = 0;
            if (barHidden) {
                barHidden = false;
                updateBottomBarLift();
            }
        } else if (!barHidden && scrollAccum >= 24 && y > 160) {
            scrollAccum = 0;
            barHidden = true;
            updateBottomBarLift();
        } else if (barHidden && scrollAccum <= -12) {
            scrollAccum = 0;
            barHidden = false;
            updateBottomBarLift();
        }
        lastScrollY = y;
    }

    private void buildHomeOverlay() {
        buildHomeBackdrop();
        homeOverlay = new FrameLayout(this);
        homeOverlay.setBackgroundColor(color(R.color.surface));
        homeOverlay.setClickable(true);

        homeBgImage = new ImageView(this);
        homeBgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        homeBgImage.setVisibility(View.GONE);
        homeBgImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        homeOverlay.addView(homeBgImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        homeBgDim = new View(this);
        homeBgDim.setBackgroundColor(0xFF000000);
        homeBgDim.setVisibility(View.GONE);
        homeBgDim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        homeOverlay.addView(homeBgDim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 原生层始终构建，显隐由 updateHomeOverlay 决定：网页主页开启时整体收起，
        // 关闭开关后无需重建 Activity 即可立刻恢复原生 Logo + 胶囊 + 宫格
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setGravity(Gravity.CENTER_HORIZONTAL);

        homeLogo = new HMarkView(this);
        group.addView(homeLogo, new LinearLayout.LayoutParams(dp(78), dp(65)));

        // Logo 样式「文字」：与网页主页保持一致
        homeLogoText = new TextView(this);
        homeLogoText.setTextSize(42);
        homeLogoText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        homeLogoText.setGravity(Gravity.CENTER);
        homeLogoText.setIncludeFontPadding(false);
        homeLogoText.setVisibility(View.GONE);
        group.addView(homeLogoText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        homePill = new LinearLayout(this);
        homePill.setOrientation(LinearLayout.HORIZONTAL);
        homePill.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable outline =
                new android.graphics.drawable.GradientDrawable();
        outline.setColor(Glass.night(this) ? 0xB31C1C1C : 0xCCFFFFFF);
        outline.setStroke(Math.max(1, dp(1)),
                Glass.night(this) ? 0x664A5154 : 0x44AEB7B8);
        outline.setCornerRadius(dp(23));
        homePill.setBackground(outline);
        homePill.setClickable(true);
        homePill.setContentDescription("搜索或输入网址");
        homePill.setOnClickListener(v -> beginEdit());
        homePillHint = new TextView(this);
        homePillHint.setText("搜索或输入网址");
        homePillHint.setTextSize(15);
        homePillHint.setSingleLine(true);
        homePillHint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        homePillHint.setTextColor(Glass.night(this) ? 0xFFDEE4E4 : 0xFF3F4849);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hintParams.setMarginStart(dp(20));
        hintParams.setMarginEnd(dp(16));
        homePill.addView(homePillHint, hintParams);
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        pillParams.setMargins(dp(24), dp(38), dp(24), 0);
        group.addView(homePill, pillParams);

        // 快捷站点宫格：默认按历史聚合生成，长按空白进入编辑
        homeGrid = new LinearLayout(this);
        homeGrid.setOrientation(LinearLayout.VERTICAL);
        homeGrid.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridParams.setMargins(dp(16), dp(22), dp(16), 0);
        group.addView(homeGrid, gridParams);
        homeGrid.setOnLongClickListener(v -> {
            if (!homeEditing && Prefs.homeQuick()) {
                setHomeEditing(true);
            }
            return true;
        });

        homeGridDone = new TextView(this);
        homeGridDone.setText("完成");
        homeGridDone.setTextSize(14);
        homeGridDone.setGravity(Gravity.CENTER);
        homeGridDone.setPadding(dp(22), dp(8), dp(22), dp(8));
        android.graphics.drawable.GradientDrawable doneBg = new android.graphics.drawable.GradientDrawable();
        doneBg.setCornerRadius(dp(18));
        doneBg.setColor(0x33000000);
        homeGridDone.setBackground(doneBg);
        homeGridDone.setVisibility(View.GONE);
        homeGridDone.setOnClickListener(v -> setHomeEditing(false));
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.setMargins(0, dp(14), 0, 0);
        group.addView(homeGridDone, doneParams);

        homeRecentScroll = new android.widget.HorizontalScrollView(this);
        homeRecentScroll.setHorizontalScrollBarEnabled(false);
        homeRecentScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout recentRow = new LinearLayout(this);
        recentRow.setOrientation(LinearLayout.HORIZONTAL);
        homeRecentScroll.addView(recentRow);
        homeRecentScroll.setVisibility(View.GONE);
        LinearLayout.LayoutParams recentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        recentParams.setMargins(dp(16), dp(14), dp(16), 0);
        group.addView(homeRecentScroll, recentParams);

        FrameLayout.LayoutParams groupParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        homeOverlay.addView(group, groupParams);
        group.setTranslationY(-dp(136));
        // 首次冷启动 System WebView 初始化会阻塞主线程，先让原生主页层可见，
        // 等标签选定后再由 updateHomeOverlay 决定显隐。
        homeOverlay.setVisibility(Prefs.homeWebView() ? View.GONE : View.VISIBLE);
        webContainer.addView(homeOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildErrorOverlay();
    }

    /**
     * 网页主页的背景层：铺在 WebView 下面，主页 WebView 透明后透出，
     * 这样自定义背景图与压暗仍然由原生承担，比 CSS 背景省内存也不闪白。
     */
    private void buildHomeBackdrop() {
        homeBackdrop = new FrameLayout(this);
        homeBackdrop.setBackgroundColor(color(R.color.surface));
        homeBackdrop.setVisibility(View.GONE);
        homeBackdrop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        homeBackdropImage = new ImageView(this);
        homeBackdropImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        homeBackdropImage.setVisibility(View.GONE);
        homeBackdropImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        homeBackdrop.addView(homeBackdropImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        homeBackdropDim = new View(this);
        homeBackdropDim.setBackgroundColor(0xFF000000);
        homeBackdropDim.setVisibility(View.GONE);
        homeBackdropDim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        homeBackdrop.addView(homeBackdropDim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        webContainer.addView(homeBackdrop, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildErrorOverlay() {
        errorOverlay = new FrameLayout(this);
        errorOverlay.setBackgroundColor(color(R.color.surface));
        errorOverlay.setClickable(true);
        errorOverlay.setVisibility(View.GONE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("无法打开这个页面");
        title.setTextSize(20);
        title.setTextColor(Glass.night(this) ? 0xFFDEE4E4 : 0xFF171D1E);
        box.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        errorUrlView = new TextView(this);
        errorUrlView.setTextSize(14);
        errorUrlView.setGravity(Gravity.CENTER);
        errorUrlView.setMaxLines(3);
        errorUrlView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        errorUrlView.setTextColor(Glass.night(this) ? 0xFFBEC8C9 : 0xFF3F4849);
        LinearLayout.LayoutParams urlParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        urlParams.setMargins(dp(24), dp(10), dp(24), dp(20));
        box.addView(errorUrlView, urlParams);

        errorStatusView = new TextView(this);
        errorStatusView.setTextSize(13);
        errorStatusView.setGravity(Gravity.CENTER);
        errorStatusView.setTextColor(Glass.night(this) ? 0xFFBEC8C9 : 0xFF3F4849);
        errorStatusView.setVisibility(View.GONE);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.setMargins(dp(24), 0, dp(24), dp(10));
        box.addView(errorStatusView, statusParams);

        errorSuggestions = new LinearLayout(this);
        errorSuggestions.setOrientation(LinearLayout.VERTICAL);
        errorSuggestions.setGravity(Gravity.CENTER_HORIZONTAL);
        errorSuggestions.setVisibility(View.GONE);
        LinearLayout.LayoutParams suggestionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        suggestionParams.setMargins(dp(24), 0, dp(24), dp(18));
        box.addView(errorSuggestions, suggestionParams);

        TextView retry = new TextView(this);
        retry.setText("重试");
        retry.setTextSize(15);
        retry.setTextColor(com.h.browser.ui.Ui.primary(this));
        retry.setGravity(Gravity.CENTER);
        retry.setBackground(com.h.browser.ui.Ui.ripple(this));
        retry.setPadding(dp(26), dp(12), dp(26), dp(12));
        retry.setOnClickListener(v -> retryError());
        retryButton = retry;
        box.addView(retry, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        httpFallbackView = new TextView(this);
        httpFallbackView.setText("继续访问 HTTP 地址");
        httpFallbackView.setTextSize(15);
        httpFallbackView.setTextColor(com.h.browser.ui.Ui.primary(this));
        httpFallbackView.setGravity(Gravity.CENTER);
        httpFallbackView.setBackground(com.h.browser.ui.Ui.ripple(this));
        httpFallbackView.setPadding(dp(26), dp(12), dp(26), dp(12));
        httpFallbackView.setVisibility(View.GONE);
        httpFallbackView.setOnClickListener(v -> fallbackToHttp());
        LinearLayout.LayoutParams fallbackParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fallbackParams.setMargins(0, dp(12), 0, 0);
        box.addView(httpFallbackView, fallbackParams);

        errorOverlay.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        webContainer.addView(errorOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void retryError() {
        Tab tab = currentTab();
        if (tab == null) {
            return;
        }
        String target = tab.errorUrl;
        if (target == null || target.isEmpty()) {
            target = tab.url != null && !UrlUtils.isInternal(tab.url) ? tab.url : null;
        }
        if (target == null) {
            return;
        }
        setRetryBusy(true);
        tab.errorPage = false;
        // 重试期间保持错误页可见，避免闪到 WebView 自带的英文错误页
        errorRetrying = true;
        loadUrl(tab, target);
    }

    private void setRetryBusy(boolean busy) {
        if (retryButton == null) {
            return;
        }
        retryButton.setEnabled(!busy);
        retryButton.setAlpha(busy ? 0.6f : 1f);
        retryButton.setText(com.h.browser.i18n.L.t(busy ? "正在重试…" : "重试"));
        if (busy) {
            retryButton.postDelayed(() -> setRetryBusy(false), 1200);
        }
    }

    private void fallbackToHttp() {
        Tab tab = currentTab();
        if (tab == null || tab.httpsFrom == null || !tab.httpsFrom.startsWith("http://")) {
            return;
        }
        String target = tab.httpsFrom;
        String host = UrlUtils.host(target);
        if (host != null && !host.isEmpty()) {
            Prefs.get().edit().putString("site_http_" + host, "true").apply();
        }
        tab.httpsFrom = null;
        tab.errorPage = false;
        tab.errorUrl = null;
        if (errorOverlay != null) {
            errorOverlay.setVisibility(View.GONE);
        }
        loadUrl(tab, target);
    }

    private void updateHttpFallback(Tab tab) {
        if (httpFallbackView == null) {
            return;
        }
        boolean show = tab != null && tab.httpsFrom != null
                && tab.httpsFrom.startsWith("http://")
                && tab.errorUrl != null && tab.errorUrl.startsWith("https://")
                && sameHost(tab.errorUrl, tab.httpsFrom);
        httpFallbackView.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private static boolean sameHost(String a, String b) {
        try {
            String ha = Uri.parse(a).getHost();
            String hb = Uri.parse(b).getHost();
            return ha != null && ha.equalsIgnoreCase(hb);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 主页显示时窗口根底色跟随皮肤：状态栏与导航栏区域由根布局底色透出，
     * 否则深色皮肤配浅色主题时会出现浅底 + 白色系统图标。非主页恢复系统底色。
     */
    private void applyHomeWindowBackground(boolean show, int skinBg) {
        if (root == null) {
            return;
        }
        int target = show && !Prefs.addressTop() ? skinBg : color(R.color.surface);
        if (windowBgApplied == target) {
            return;
        }
        windowBgApplied = target;
        root.setBackgroundColor(target);
        getWindow().setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(target));
    }

    private void updateHomeOverlay() {
        if (homeOverlay == null) {
            return;
        }
        Tab tab = currentTab();
        boolean show = tab == null || isHomeTab(tab);
        com.h.browser.ui.Skins.Skin skin = com.h.browser.ui.Skins.current();
        int homeBg = Prefs.get().getInt("home_bg", 0);
        int skinBg = homeBg != 0 ? homeBg : skin.background(this);
        homeOverlay.setBackgroundColor(skinBg);
        applyHomeWindowBackground(show, skinBg);
        if (Build.VERSION.SDK_INT >= 23) {
            // 地址栏置顶时状态栏区域由地址栏底色决定，不跟随主页皮肤
            boolean darkBg = Prefs.addressTop() ? Glass.night(this)
                    : (show ? android.graphics.Color.luminance(skinBg) < 0.5f : Glass.night(this));
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                    getWindow(), getWindow().getDecorView());
            controller.setAppearanceLightStatusBars(!darkBg);
            controller.setAppearanceLightNavigationBars(!darkBg);
        }
        // 皮肤或深色模式变化后，网页主页需要重渲染一次（CSS 变量在服务端注入）
        String skinKey = skin.id + (Glass.night(this) ? "/d" : "/l");
        boolean skinChanged = homeSkinKey != null && !homeSkinKey.equals(skinKey);
        homeSkinKey = skinKey;
        boolean webToggled = homeWebState != null && homeWebState != Prefs.homeWebView();
        homeWebState = Prefs.homeWebView();
        if (homePill != null) {
            android.graphics.drawable.GradientDrawable pill =
                    new android.graphics.drawable.GradientDrawable();
            pill.setColor(skin.pill(this));
            pill.setStroke(Math.max(1, dp(1)), skin.pillStroke(this));
            pill.setCornerRadius(dp(23));
            homePill.setBackground(pill);
        }
        if (homePillHint != null) {
            homePillHint.setTextColor(skin.foreground(this));
        }
        if (homeLogo != null) {
            homeLogo.setColors(skin.logoStart, skin.logoEnd);
        }
        boolean hasImage = new File(getFilesDir(), "home_bg.jpg").exists();
        if (homeBgImage != null) {
            homeBgImage.setVisibility(hasImage ? View.VISIBLE : View.GONE);
            loadHomeBackground(hasImage);
        }
        if (homeBgDim != null) {
            homeBgDim.setVisibility(hasImage ? View.VISIBLE : View.GONE);
            homeBgDim.setAlpha(Math.max(0, Math.min(80, Prefs.homeBgDim())) / 100f);
        }
        applyHomeBgBlur();
        int logoStyle = Prefs.homeLogoStyle();
        if (homeLogo != null) {
            homeLogo.setVisibility(Prefs.homeLogo() && logoStyle != 2
                    ? View.VISIBLE : View.GONE);
            float scale = Prefs.homeLogoScale() / 100f;
            homeLogo.setScaleX(scale);
            homeLogo.setScaleY(scale);
        }
        if (homeLogoText != null) {
            homeLogoText.setVisibility(Prefs.homeLogo() && logoStyle == 2
                    ? View.VISIBLE : View.GONE);
            homeLogoText.setText(Prefs.homeLogoText());
            homeLogoText.setTextColor(skin.logoStart);
        }
        if (homePill != null) {
            homePill.setVisibility(Prefs.homeSearch() ? View.VISIBLE : View.GONE);
        }
        if (homePillHint != null) {
            homePillHint.setText(com.h.browser.i18n.L.t(Prefs.homeSearchHint()));
        }
        if (!show) {
            homeEditing = false;
        }
        bindHomeGrid();
        bindHomeRecent();
        boolean webHome = Prefs.homeWebView();
        if (homeBackdrop != null) {
            homeBackdrop.setBackgroundColor(skinBg);
            homeBackdrop.setVisibility(webHome && show ? View.VISIBLE : View.GONE);
            if (homeBackdropImage != null) {
                homeBackdropImage.setVisibility(hasImage ? View.VISIBLE : View.GONE);
            }
            if (homeBackdropDim != null) {
                homeBackdropDim.setVisibility(hasImage ? View.VISIBLE : View.GONE);
                homeBackdropDim.setAlpha(Math.max(0, Math.min(80, Prefs.homeBgDim())) / 100f);
            }
        }
        boolean page = tab != null && !UrlUtils.isInternal(tab.url);
        boolean dim = !show && page && Glass.night(this);
        boolean animate = homeOverlayPrimed && Motion.enabled(this);
        if (pageDim != null) {
            boolean visible = pageDim.getVisibility() == View.VISIBLE;
            if (dim) {
                if (!visible) {
                    pageDim.setAlpha(0f);
                    pageDim.setVisibility(View.VISIBLE);
                }
                if (animate) {
                    pageDim.animate().cancel();
                    pageDim.animate().alpha(0.3f)
                            .setDuration(Motion.duration(this, Motion.FAST))
                            .setInterpolator(Motion.standard()).start();
                } else {
                    pageDim.setAlpha(0.3f);
                }
            } else if (visible) {
                if (animate) {
                    pageDim.animate().cancel();
                    pageDim.animate().alpha(0f)
                            .setDuration(Motion.duration(this, Motion.FAST))
                            .setInterpolator(Motion.standard())
                            .withEndAction(() -> pageDim.setVisibility(View.GONE)).start();
                } else {
                    pageDim.setVisibility(View.GONE);
                    pageDim.setAlpha(0.3f);
                }
            }
        }
        boolean wantHome = show && !webHome;
        boolean visible = homeOverlay.getVisibility() == View.VISIBLE;
        if (wantHome) {
            if (!visible) {
                homeOverlay.animate().cancel();
                homeOverlay.setAlpha(0f);
                homeOverlay.setVisibility(View.VISIBLE);
            }
            if (animate) {
                Motion.fadeIn(homeOverlay, Motion.FAST);
            } else {
                homeOverlay.animate().cancel();
                homeOverlay.setAlpha(1f);
            }
        } else if (visible) {
            homeOverlay.animate().cancel();
            if (animate) {
                Motion.fadeOut(homeOverlay, Motion.FAST, null);
            } else {
                homeOverlay.setVisibility(View.GONE);
                homeOverlay.setAlpha(1f);
            }
        }
        homeOverlayPrimed = true;
        if (show && !homeEditing && (skinChanged || webToggled)) {
            if (webHome) {
                refreshHomePage();
            } else {
                // 回到原生主页时，把透明白底与字号设置还原
                Tab current = currentTab();
                if (current != null && current.web != null && UrlUtils.isHome(current.url)) {
                    current.web.setBackgroundColor(color(R.color.surface));
                    current.web.getSettings().setTextZoom(Prefs.fontZoom());
                }
            }
        }
    }

    /** 主页背景模糊：Android 12+ 用 RenderEffect，低版本保持原图。 */
    private void applyHomeBgBlur() {
        if (Build.VERSION.SDK_INT < 31) {
            return;
        }
        int blur = Prefs.homeBgBlur();
        float radius = dp(blur);
        android.graphics.RenderEffect effect = blur <= 0 ? null
                : android.graphics.RenderEffect.createBlurEffect(radius, radius,
                android.graphics.Shader.TileMode.CLAMP);
        try {
            if (homeBgImage != null) {
                homeBgImage.setRenderEffect(effect);
            }
            if (homeBackdropImage != null) {
                homeBackdropImage.setRenderEffect(effect);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 首页快捷站点：标题 + 地址 + 是否为用户固定项。 */
    private static final class HomeEntry {
        final String title;
        final String url;
        final boolean pinned;

        HomeEntry(String title, String url, boolean pinned) {
            this.title = title;
            this.url = url;
            this.pinned = pinned;
        }
    }

    /** 固定项优先，不足再用历史聚合的常用站点补齐。 */
    private List<HomeEntry> homeEntries(int limit) {
        List<HomeEntry> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try {
            JSONArray pins = new JSONArray(Prefs.homePins());
            for (int i = 0; i < pins.length() && list.size() < limit; i++) {
                JSONObject item = pins.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String url = item.optString("url", "");
                if (url.isEmpty() || !seen.add(url)) {
                    continue;
                }
                list.add(new HomeEntry(item.optString("title", ""), url, true));
            }
        } catch (Throwable ignored) {
            // 固定项 JSON 损坏时按无固定项处理
        }
        if (list.size() < limit) {
            for (Db.Item site : Db.get(this).topSites(limit * 2)) {
                if (list.size() >= limit) {
                    break;
                }
                if (site.url == null || !seen.add(site.url)) {
                    continue;
                }
                list.add(new HomeEntry(cleanHomeTitle(site.title, site.url), site.url, false));
            }
        }
        return list;
    }

    /** 标题为空或本身就是网址时退回显示域名，避免宫格里出现长串 URL。 */
    private String cleanHomeTitle(String title, String url) {
        return InternalPages.cleanTitle(title, url);
    }

    private void bindHomeGrid() {
        if (homeGrid == null) {
            return;
        }
        for (android.animation.ObjectAnimator anim : homeCellAnims) {
            anim.cancel();
        }
        homeCellAnims.clear();
        homeGrid.removeAllViews();
        if (homeGridDone != null) {
            homeGridDone.setVisibility(homeEditing ? View.VISIBLE : View.GONE);
        }
        List<HomeEntry> entries = Prefs.homeQuick() ? homeEntries(8) : new ArrayList<>();
        if (entries.isEmpty()) {
            homeGrid.setVisibility(View.GONE);
            return;
        }
        homeGrid.setVisibility(View.VISIBLE);
        com.h.browser.ui.Skins.Skin skin = com.h.browser.ui.Skins.current();
        int accent = skin.accent(this);
        int fg = skin.foreground(this);
        for (int row = 0; row < 2 && row * 4 < entries.size(); row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            homeGrid.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            for (int col = 0; col < 4; col++) {
                int index = row * 4 + col;
                LinearLayout slot = new LinearLayout(this);
                slot.setOrientation(LinearLayout.VERTICAL);
                slot.setGravity(Gravity.CENTER_HORIZONTAL);
                line.addView(slot, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (index < entries.size()) {
                    fillHomeCell(slot, entries.get(index), accent, fg, index);
                }
            }
        }
    }

    /** 最近访问：横向胶囊，取最近历史里不同站点的前 5 条。 */
    private void bindHomeRecent() {
        if (homeRecentScroll == null) {
            return;
        }
        LinearLayout row = (LinearLayout) homeRecentScroll.getChildAt(0);
        row.removeAllViews();
        if (!Prefs.homeRecent() || homeEditing) {
            homeRecentScroll.setVisibility(View.GONE);
            return;
        }
        com.h.browser.ui.Skins.Skin skin = com.h.browser.ui.Skins.current();
        Set<String> hosts = new HashSet<>();
        int count = 0;
        for (Db.Item item : Db.get(this).history(40)) {
            if (count >= 5 || item.url == null || UrlUtils.isInternal(item.url)) {
                continue;
            }
            String host = UrlUtils.host(item.url);
            if (host == null || !hosts.add(host)) {
                continue;
            }
            TextView chip = new TextView(this);
            String title = cleanHomeTitle(item.title, item.url);
            chip.setText(title);
            chip.setTextSize(12);
            chip.setSingleLine(true);
            chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chip.setMaxWidth(dp(150));
            chip.setTextColor(skin.foreground(this));
            android.graphics.drawable.GradientDrawable chipBg = new android.graphics.drawable.GradientDrawable();
            chipBg.setColor(skin.pill(this));
            chipBg.setStroke(Math.max(1, dp(1)), skin.pillStroke(this));
            chipBg.setCornerRadius(dp(16));
            chip.setBackground(chipBg);
            chip.setPadding(dp(14), dp(7), dp(14), dp(7));
            chip.setClickable(true);
            chip.setOnClickListener(v -> newTab(item.url, false));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipParams.setMarginEnd(dp(8));
            row.addView(chip, chipParams);
            count++;
        }
        homeRecentScroll.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
    }

    private void fillHomeCell(LinearLayout slot, final HomeEntry entry,                              int accent, int fg, int index) {
        TextView badge = new TextView(this);
        badge.setText(initialOf(entry));
        badge.setTextSize(18);
        badge.setTypeface(badge.getTypeface(), android.graphics.Typeface.BOLD);
        badge.setGravity(Gravity.CENTER);
        badge.setTextColor(0xFFFFFFFF);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        // 强调色固定，仅透明度分 6 档，切换皮肤时整组颜色跟着变
        bg.setColor((accent & 0x00FFFFFF) | ((0x40 + (index % 6) * 0x12) << 24));
        bg.setCornerRadius(dp(14));
        badge.setBackground(bg);
        slot.addView(badge, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView name = new TextView(this);
        name.setText(cleanHomeTitle(entry.title, entry.url));
        name.setTextSize(11);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        name.setTextColor(fg);
        name.setMaxWidth(dp(64));
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.setMargins(0, dp(6), 0, 0);
        slot.addView(name, nameParams);
        slot.setBackground(selectableBackground());
        slot.setContentDescription(name.getText() + (homeEditing ? "，点击移除" : "，长按更多操作"));
        slot.setOnClickListener(v -> {
            if (homeEditing) {
                if (entry.pinned) {
                    removeHomePin(entry.url);
                } else {
                    toast("未固定的站点会随历史变化");
                }
                return;
            }
            newTab(entry.url, false);
        });
        slot.setOnLongClickListener(v -> {
            if (!homeEditing) {
                homeEntryMenu(entry);
            }
            return true;
        });
        if (homeEditing) {
            android.animation.ObjectAnimator anim =
                    android.animation.ObjectAnimator.ofFloat(slot, "rotation", -2f, 2f);
            anim.setDuration(150);
            anim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            anim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            anim.start();
            homeCellAnims.add(anim);
        }
    }

    private String initialOf(HomeEntry entry) {
        String text = entry.title == null ? "" : entry.title.trim();
        if (text.isEmpty()) {
            String host = UrlUtils.host(entry.url);
            text = host == null ? "" : host;
        }
        if (text.isEmpty()) {
            return "?";
        }
        return text.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }

    private void setHomeEditing(boolean editing) {
        homeEditing = editing;
        if (editing) {
            Haptics.longPress(homeGrid);
        }
        bindHomeGrid();
    }

    private void removeHomePin(String url) {
        List<HomeEntry> pins = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(Prefs.homePins());
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String itemUrl = item.optString("url", "");
                if (itemUrl.isEmpty() || itemUrl.equals(url)) {
                    continue;
                }
                pins.add(new HomeEntry(item.optString("title", ""), itemUrl, true));
            }
        } catch (Throwable ignored) {
            // 同上，损坏即清空
        }
        saveHomePins(pins);
        toast("已从首页移除");
    }

    private void pinHome(HomeEntry entry) {
        List<HomeEntry> pins = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(Prefs.homePins());
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String itemUrl = item.optString("url", "");
                if (itemUrl.isEmpty() || itemUrl.equals(entry.url)) {
                    continue;
                }
                pins.add(new HomeEntry(item.optString("title", ""), itemUrl, true));
            }
        } catch (Throwable ignored) {
            // 同上
        }
        if (pins.size() >= 8) {
            toast("最多固定 8 个站点");
            return;
        }
        pins.add(0, new HomeEntry(entry.title, entry.url, true));
        saveHomePins(pins);
        toast("已固定到首页");
    }

    private void saveHomePins(List<HomeEntry> pins) {
        JSONArray array = new JSONArray();
        for (HomeEntry pin : pins) {
            JSONObject item = new JSONObject();
            try {
                item.put("title", pin.title == null ? "" : pin.title);
                item.put("url", pin.url);
            } catch (Throwable ignored) {
                continue;
            }
            array.put(item);
        }
        Prefs.setHomePins(array.toString());
        bindHomeGrid();
        refreshHomePage();
    }

    /** 网页主页时，固定项变化需要重载主页 HTML 才能看到新宫格。 */
    private void refreshHomePage() {
        Tab tab = currentTab();
        if (tab != null && Prefs.homeWebView() && isHomeTab(tab)) {
            handleInternal(tab, tab.url);
        }
    }

    private void homeEntryMenu(final HomeEntry entry) {
        Haptics.longPress(homeGrid != null ? homeGrid : webContainer);
        GlassSheet sheet = newSheet();
        LinearLayout list = sheet.content();
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView title = new TextView(this);
        title.setText(entry.title == null || entry.title.isEmpty() ? entry.url : entry.title);
        title.setTextSize(15);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextColor(color(R.color.on_surface));
        head.addView(title);
        TextView sub = new TextView(this);
        sub.setText(entry.url);
        sub.setTextSize(12);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        sub.setTextColor(color(R.color.on_surface_variant));
        sub.setPadding(0, dp(4), 0, 0);
        head.addView(sub);
        list.addView(head);
        item(list, sheet, R.drawable.ic_add, "在新标签打开", () -> newTab(entry.url, false));
        item(list, sheet, R.drawable.ic_visibility_off, "无痕打开", () -> newTab(entry.url, true));
        if (entry.pinned) {
            item(list, sheet, R.drawable.ic_close, "移除固定", () -> removeHomePin(entry.url));
        } else {
            item(list, sheet, R.drawable.ic_star, "固定到首页", () -> pinHome(entry));
        }
        sheet.setPaneTitle("快捷站点");
        sheet.show();
    }

    /** 皮肤切换后刷新主页配色（Preference 已由调用方写入）。 */
    public void applySkin() {
        runOnUiThread(() -> {
            Tab tab = currentTab();
            com.h.browser.ui.Skins.Skin skin = com.h.browser.ui.Skins.current();
            if (tab != null && tab.web != null && UrlUtils.isInternal(tab.url)) {
                // 重载前先把 WebView 底色换成皮肤色，避免内页刷新瞬间白底一闪
                tab.web.setBackgroundColor(skin.background(this));
            }
            updateHomeOverlay();
            if (tab != null && UrlUtils.isInternal(tab.url)) {
                reloadInternal();
            }
        });
    }

    private void loadHomeBackground(boolean exists) {
        int version = Prefs.get().getInt("home_bg_version", 0);
        if (version == homeBgVersionCache) {
            return;
        }
        homeBgVersionCache = version;
        if (!exists) {
            homeBgImage.setImageDrawable(null);
            if (homeBackdropImage != null) {
                homeBackdropImage.setImageDrawable(null);
            }
            return;
        }
        final File file = new File(getFilesDir(), "home_bg.jpg");
        new Thread(() -> {
            Bitmap bitmap = null;
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
                int sample = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1600) {
                    sample *= 2;
                }
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            } catch (Throwable ignored) {
            }
            final Bitmap decoded = bitmap;
            if (decoded == null) {
                return;
            }
            runOnUiThread(() -> {
                if (homeBgImage != null && !isFinishing()) {
                    homeBgImage.setImageBitmap(decoded);
                }
                if (homeBackdropImage != null && !isFinishing()) {
                    homeBackdropImage.setImageBitmap(decoded);
                }
            });
        }, "home-bg-load").start();
    }

    private void buildToolbar() {
        if (toolbar == null) {
            return;
        }
        toolbarPref = Prefs.toolbarItems();
        toolbar.removeAllViews();
        backButton = null;
        forwardButton = null;
        menuButton = null;
        findButton = null;
        boolean menu = false;
        int shown = 0;
        String[] items = Prefs.toolbarItems().split(",");
        for (String item : items) {
            String id = item.trim();
            if (shown >= com.h.browser.ui.ToolbarDefs.MAX_VISIBLE) {
                break;
            }
            if (!com.h.browser.ui.ToolbarDefs.valid(id)) {
                continue;
            }
            shown++;
            switch (id) {
                case "back":
                    backButton = toolButton(R.drawable.ic_back, "后退", v -> goBack());
                    longPress(backButton, () -> closeTab(current, true, true));
                    toolbar.addView(backButton, weightParams());
                    break;
                case "forward":
                    forwardButton = toolButton(R.drawable.ic_forward, "前进", v -> goForward());
                    longPress(forwardButton, this::forceReload);
                    toolbar.addView(forwardButton, weightParams());
                    break;
                case "home": {
                    ImageButton homeButton = toolButton(R.drawable.ic_home, "主页",
                            v -> handleInternal("v://home"));
                    longPress(homeButton, this::openPersonalize);
                    toolbar.addView(homeButton, weightParams());
                    break;
                }
                case "tabs": {
                    FrameLayout holder = new FrameLayout(this);
                    holder.setLayoutParams(weightParams());
                    ImageButton tabsButton = toolButton(R.drawable.ic_tabs_count, "标签页",
                            v -> showTabs());
                    longPress(tabsButton, () -> newTab(Prefs.homepage(), true));
                    holder.addView(tabsButton, new FrameLayout.LayoutParams(
                            dp(44), dp(44), Gravity.CENTER));
                    tabCount = new TextView(this);
                    tabCount.setTextSize(11);
                    tabCount.setGravity(Gravity.CENTER);
                    tabCount.setTextColor(color(R.color.on_surface));
                    tabCount.setIncludeFontPadding(false);
                    tabCount.setSingleLine(true);
                    holder.addView(tabCount, new FrameLayout.LayoutParams(
                            dp(24), dp(24), Gravity.CENTER));
                    toolbar.addView(holder);
                    updateTabCount();
                    break;
                }
                case "newtab":
                    toolbar.addView(toolButton(R.drawable.ic_add, "新建标签",
                            v -> newTab(Prefs.homepage(), false)), weightParams());
                    break;
                case "bookmarks":
                    toolbar.addView(toolButton(R.drawable.ic_star, "书签",
                            v -> openUrl("v://bookmarks", false)), weightParams());
                    break;
                case "downloads":
                    toolbar.addView(toolButton(R.drawable.ic_download, "下载",
                            v -> openDownloads()), weightParams());
                    break;
                case "share":
                    toolbar.addView(toolButton(R.drawable.ic_share, "分享",
                            v -> sharePage()), weightParams());
                    break;
                case "search":
                    toolbar.addView(toolButton(R.drawable.ic_search, "搜索",
                            v -> beginEdit()), weightParams());
                    break;
                case "find":
                    findButton = toolButton(R.drawable.ic_log, "页内查找",
                            v -> showFindBar());
                    toolbar.addView(findButton, weightParams());
                    setToolActive(findButton, findBar != null
                            && findBar.getVisibility() == View.VISIBLE);
                    break;
                case "settings":
                    toolbar.addView(toolButton(R.drawable.ic_settings, "设置",
                            v -> openSettings()), weightParams());
                    break;
                case "ai":
                    toolbar.addView(toolButton(R.drawable.ic_ai, "AI",
                            v -> askAi()), weightParams());
                    break;
                case "menu":
                    {
                        menuButton = toolButton(R.drawable.ic_menu, "菜单",
                                v -> showMenu());
                        longPress(menuButton, this::openSettings);
                        toolbar.addView(menuButton, weightParams());
                    }
                    menu = true;
                    break;
                default:
                    break;
            }
        }
        if (!menu) {
            ImageButton moreButton = toolButton(R.drawable.ic_more, "菜单", v -> showMenu());
            longPress(moreButton, this::openSettings);
            toolbar.addView(moreButton, weightParams());
        }
        updateUi();
    }

    private LinearLayout buildFindBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // Via：圆角卡片 + 无边框输入 + 上/下/关闭三枚细线图标
        GradientDrawable findBg = new GradientDrawable();
        findBg.setColor(color(R.color.surface_container));
        findBg.setCornerRadius(dp(26));
        bar.setBackground(findBg);
        bar.setPadding(dp(16), dp(2), dp(6), dp(2));
        bar.setElevation(dp(8));
        bar.setVisibility(View.GONE);
        findInput = new EditText(this);
        findInput.setHint("页内查找");
        findInput.setTextSize(15);
        findInput.setSingleLine(true);
        findInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        findInput.setBackgroundResource(R.drawable.bg_find_input);
        findInput.setTextColor(color(R.color.on_surface));
        findInput.setHintTextColor(color(R.color.on_surface_variant));
        bar.addView(findInput, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        findCount = new TextView(this);
        findCount.setTextSize(12);
        findCount.setTextColor(color(R.color.on_surface_variant));
        findCount.setPadding(dp(6), 0, dp(4), 0);
        bar.addView(findCount);
        bar.addView(toolButton(R.drawable.ic_chevron_up, "上一处", v -> findStep(false)),
                new LinearLayout.LayoutParams(dp(40), dp(40)));
        bar.addView(toolButton(R.drawable.ic_chevron_down, "下一处", v -> findStep(true)),
                new LinearLayout.LayoutParams(dp(40), dp(40)));
        bar.addView(toolButton(R.drawable.ic_close, "关闭查找", v -> hideFindBar()),
                new LinearLayout.LayoutParams(dp(40), dp(40)));
        findInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                WebView web = currentWeb();
                if (web == null) {
                    return;
                }
                String query = s.toString();
                if (query.isEmpty()) {
                    web.clearMatches();
                    findCount.setText("");
                } else {
                    web.findAllAsync(query);
                }
            }
        });
        findInput.setOnEditorActionListener((v, actionId, event) -> {
            findStep(true);
            return true;
        });
        return bar;
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, dp(48), 1f);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private Drawable selectableBackground() {
        TypedValue value = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, value, true);
        if (value.resourceId != 0) {
            return ContextCompat.getDrawable(this, value.resourceId);
        }
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return ContextCompat.getDrawable(this, value.resourceId);
    }

    private ImageButton toolButton(int icon, String description, View.OnClickListener listener) {        androidx.appcompat.widget.AppCompatImageButton button =
                new androidx.appcompat.widget.AppCompatImageButton(this);
        button.setImageResource(icon);
        button.setBackground(selectableBackground());
        button.setContentDescription(description);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        if (Build.VERSION.SDK_INT >= 21) {
            int normal = color(R.color.on_surface);
            int disabled = (normal & 0x00FFFFFF) | 0x61000000;
            button.setImageTintList(new ColorStateList(
                    new int[][]{{-android.R.attr.state_enabled}, new int[]{}},
                    new int[]{disabled, normal}));
        }
        button.setOnClickListener(listener);
        return button;
    }

    /** 地址栏右侧按钮：首页显示扫码，网页加载中显示停止，空闲显示刷新。 */
    private void applyRefreshState() {
        if (addressAction == null) {
            return;
        }
        Tab tab = currentTab();
        boolean home = tab == null || UrlUtils.isHome(tab.url);
        if (home) {
            addressAction.setImageResource(R.drawable.ic_scan);
            addressAction.setContentDescription("扫描二维码");
            return;
        }
        addressAction.setImageResource(pageLoading ? R.drawable.ic_close : R.drawable.ic_refresh);
        addressAction.setContentDescription(pageLoading ? "停止" : "刷新");
    }

    private void setPageLoading(boolean loading) {
        if (pageLoading == loading) {
            return;
        }
        pageLoading = loading;
        applyRefreshState();
    }

    /** 切换类功能的按钮状态：激活时用强调色图标 + 淡色胶囊底，点按一眼可辨。 */
    private void setToolActive(ImageButton button, boolean active) {
        if (button == null) {
            return;
        }
        if (active) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor((color(R.color.primary) & 0x00FFFFFF) | 0x24000000);
            bg.setCornerRadius(dp(com.h.browser.ui.Ui.R_SM));
            button.setBackground(bg);
            button.setImageTintList(ColorStateList.valueOf(color(R.color.primary)));
        } else {
            button.setBackground(selectableBackground());
            int normal = color(R.color.on_surface);
            int disabled = (normal & 0x00FFFFFF) | 0x61000000;
            button.setImageTintList(new ColorStateList(
                    new int[][]{{-android.R.attr.state_enabled}, new int[]{}},
                    new int[]{disabled, normal}));
        }
    }

    /** 长按工具栏按钮的增强动作，附带触感反馈。 */
    private void longPress(View button, Runnable action) {
        if (button == null) {
            return;
        }
        button.setOnLongClickListener(v -> {
            Haptics.longPress(v);
            action.run();
            return true;
        });
    }

    private void openPersonalize() {
        Ui.start(this, new Intent(this, SettingsActivity.class).putExtra("cat", "appearance"));
    }

    /** 前进长按：忽略缓存强制刷新。 */
    private void forceReload() {
        WebView web = currentWeb();
        if (web == null) {
            return;
        }
        web.clearCache(true);
        web.reload();
    }

    /** 刷新长按：停止当前加载。 */
    private void stopLoad() {
        WebView web = currentWeb();
        if (web != null) {
            web.stopLoading();
        }
        stopLoadingLine();
        setPageLoading(false);
    }

    private boolean handleIntent(Intent intent) {
        if (intent == null) {
            return false;
        }
        String action = intent.getAction();
        String url = null;
        if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
            String data = intent.getData().toString();
            if (!isIncomingUrlAllowed(data)) {
                return false;
            }
            url = data;
        } else if (Intent.ACTION_SEND.equals(action)) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null && !text.trim().isEmpty()) {
                url = UrlUtils.toUrl(text.trim());
            }
        } else if (Intent.ACTION_WEB_SEARCH.equals(action)) {
            String query = intent.getStringExtra(SearchManager.QUERY);
            if (query != null) {
                url = UrlUtils.toUrl(query);
            }
        } else {
            String extra = intent.getStringExtra("url");
            if (extra != null && !extra.isEmpty()) {
                url = extra;
            }
        }
        if (url == null) {
            return false;
        }
        if (maybeOfferUserScript(url)) {
            return true;
        }
        if (current >= 0) {
            if (intent.getBooleanExtra("new_tab", false)) {
                newTab(url, Prefs.incognitoDefault());
            } else {
                loadUrl(currentTab(), url);
            }
        } else {
            newTab(url, Prefs.incognitoDefault());
        }
        return true;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private Tab currentTab() {
        return current >= 0 && current < tabs.size() ? tabs.get(current) : null;
    }

    private WebView currentWeb() {
        Tab tab = currentTab();
        return tab == null ? null : tab.web;
    }

    private Tab tabFor(WebView view) {
        for (Tab tab : tabs) {
            if (tab.web == view) {
                return tab;
            }
        }
        return null;
    }

    public boolean currentPageInternal() {
        Tab tab = currentTab();
        if (tab == null) {
            return false;
        }
        if (UrlUtils.isInternal(tab.url)) {
            return true;
        }
        if (tab.errorPage && tab.errorUrl != null) {
            return true;
        }
        return tab.web != null && UrlUtils.isInternal(tab.web.getUrl());
    }

    private void newTab(String url, boolean incognito) {
        errorRetrying = false;
        Tab tab = newEmptyTab(incognito);
        if (tab == null) {
            return;
        }
        loadUrl(tab, url == null || url.isEmpty() ? Prefs.homepage() : url);
        tab.web.postDelayed(() -> {
            if (tab.web.getContentHeight() == 0 && UrlUtils.isInternal(tab.url)
                    && !isDataPage(tab.url)) {
                handleInternal(tab, tab.url);
            }
        }, 500);
    }

    private Tab newEmptyTab(boolean incognito) {
        while (tabs.size() >= MAX_TABS) {
            int victim = current == 0 ? 1 : 0;
            closeTab(victim, false);
        }
        Tab tab = new Tab(nextTabId++, incognito);
        tab.web = createWebView(tab);
        int insert = tabs.size();
        // 新标签插入位置：默认末尾，「当前右侧」紧跟当前标签
        if (Prefs.newTabPosition() == 1 && current >= 0 && current < tabs.size()) {
            insert = current + 1;
        }
        tabs.add(insert, tab);
        if (!suppressSelect) {
            selectTab(insert);
        }
        return tab;
    }

    private WebView createWebView(final Tab tab) {
        WebView web = new ScrollWebView(this);
        applyIncognitoProfile(tab, web);
        web.addJavascriptInterface(new ScrollBridge(), "HScroll");
        ((ScrollWebView) web).setScrollListener(y -> {
            if (bottomBarGlass != null) {
                bottomBarGlass.refreshAfterIdle();
            }
        });
        ((ScrollWebView) web).setTextMenuProvider(this::wrapTextMenuCallback);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        if (Build.VERSION.SDK_INT >= 16) {
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
        }
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setTextZoom(Prefs.fontZoom());
        settings.setGeolocationEnabled(true);
        if (Build.VERSION.SDK_INT >= 21) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }
        if (Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }
        try {
            CookieManager.getInstance().setAcceptThirdPartyCookies(
                    web, !PrivacyPrefs.blockThirdPartyCookies());
        } catch (Throwable ignored) {
        }
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) {
                WebSettingsCompat.setWebAuthenticationSupport(settings,
                        WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER);
                if (WebSettingsCompat.getWebAuthenticationSupport(settings)
                        == WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_NONE) {
                    WebSettingsCompat.setWebAuthenticationSupport(settings,
                            WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP);
                }
            }
        } catch (Throwable ignored) {
        }
        if (Prefs.webDarkFor(Glass.night(this))) {
            try {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true);
                } else if (Build.VERSION.SDK_INT >= 29) {
                    settings.setForceDark(WebSettings.FORCE_DARK_ON);
                }
            } catch (Throwable ignored) {
            }
        }
        int uaMode = Prefs.uaMode();
        if (uaMode == 1) {
            settings.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/122.0 Safari/537.36 H/0.1");
        } else if (uaMode == 2 && !Prefs.customUa().isEmpty()) {
            settings.setUserAgentString(Prefs.customUa());
        }
        web.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(color(R.color.surface));
        if (Build.VERSION.SDK_INT >= 26) {
            web.setWebViewClient(new HClient26());
        } else if (Build.VERSION.SDK_INT >= 21) {
            web.setWebViewClient(new HClient21());
        } else {
            web.setWebViewClient(new HClient());
        }
        web.setWebChromeClient(Build.VERSION.SDK_INT >= 21 ? new HChrome21(web) : new HChrome(web));
        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                Tab tab = tabFor(web);
                boolean restore = tab != null && url.equals(tab.url)
                        && tab.urlBeforeLoad != null && !tab.urlBeforeLoad.isEmpty();
                if (maybeOfferUserScript(url)) {
                    restoreAddress(tab, restore);
                    return;
                }
                Downloader.enqueue(BrowserActivity.this, url, userAgent, contentDisposition, mimeType);
                restoreAddress(tab, restore);
            }
        });
        web.addJavascriptInterface(new GmBridge(this, web), "HGM");
        web.addJavascriptInterface(new ExtensionBridge(this), "HChrome");
        web.addJavascriptInterface(new NativeBridge(this), "HNative");
        Injection.install(web, this);
        UserScripts.installDocumentStart(web);
        ExtensionManager.installDocumentStart(web, this);
        TrustedChannel.install(web, tab.incognito);
        web.setOnLongClickListener(v -> showLinkMenu(web));
        web.setFindListener((active, numberOfMatches, done) -> {
            if (findBar == null || findBar.getVisibility() != View.VISIBLE) {
                return;
            }
            if (numberOfMatches == 0) {
                findCount.setText("无结果");
            } else {
                findCount.setText((active + 1) + "/" + numberOfMatches);
            }
        });
        return web;
    }

    private void selectTab(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        if (current >= 0 && current < tabs.size()) {
            WebView old = tabs.get(current).web;
            if (old.getParent() instanceof ViewGroup) {
                ((ViewGroup) old.getParent()).removeView(old);
            }
            old.onPause();
        }
        if (current >= 0 && current != index) {
            previousTab = current;
        }
        current = index;
        errorRetrying = false;
        Tab tab = tabs.get(index);
        if (tab.needLoad) {
            tab.needLoad = false;
            loadUrl(tab, tab.url);
        }
        if (tab.web.getParent() instanceof ViewGroup) {
            ((ViewGroup) tab.web.getParent()).removeView(tab.web);
        }
        pageHost.removeAllViews();
        pageHost.addView(tab.web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tab.web.onResume();
        // 淡入避免标签切换硬切；关动效时直接落位
        tab.web.animate().cancel();
        long fade = Motion.duration(this, Motion.FAST);
        if (fade <= 0) {
            tab.web.setAlpha(1f);
        } else {
            tab.web.setAlpha(0.35f);
            tab.web.animate().alpha(1f).setDuration(fade)
                    .setInterpolator(Motion.standard()).start();
        }
        stopLoadingLine();
        barHidden = false;
        lastScrollY = 0;
        updateUi();
        address.clearFocus();
        updateBottomBarLift();
    }

    private static final String INCOGNITO_PROFILE = "h-incognito";

    /** 系统 WebView 是否支持多 Profile（无痕独立 Cookie/存储）。 */
    public static boolean incognitoProfileSupported() {
        try {
            return WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE);
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyIncognitoProfile(Tab tab, WebView web) {
        if (!tab.incognito || !incognitoProfileSupported()) {
            return;
        }
        try {
            WebViewCompat.setProfile(web, INCOGNITO_PROFILE);
        } catch (Throwable ignored) {
        }
    }

    /** 最后一个无痕标签关闭后清空独立存储。 */
    private void cleanupIncognitoProfile() {
        for (Tab tab : tabs) {
            if (tab.incognito) {
                return;
            }
        }
        if (!incognitoProfileSupported()) {
            return;
        }
        try {
            androidx.webkit.ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE);
        } catch (Throwable ignored) {
        }
    }

    private void closeTab(int index, boolean switchIfCurrent) {
        closeTab(index, switchIfCurrent, false);
    }

    /** @param undoable 用户主动关闭时记入最近关闭，并给 3 秒撤销。 */
    private void closeTab(int index, boolean switchIfCurrent, boolean undoable) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        Tab tab = tabs.remove(index);
        recycleThumb(tab);
        if (tab.web.getParent() != null) {
            ((ViewGroup) tab.web.getParent()).removeView(tab.web);
        }
        tab.web.stopLoading();
        tab.web.destroy();
        if (undoable && !tab.incognito) {
            String title = rememberClosed(tab);
            if (title != null) {
                UndoBar.show(this, "已关闭「" + title + "」", "撤销",
                        () -> restoreClosed(0), bottomBarHeight());
            }
        }
        if (tabs.isEmpty()) {
            current = -1;
            newTab(Prefs.homepage(), Prefs.incognitoDefault());
            return;
        }
        cleanupIncognitoProfile();
        if (index < current) {
            current--;
        } else if (index == current) {
            current = -1;
            if (switchIfCurrent) {
                selectTab(focusAfterClose(index));
            } else {
                selectTab(Math.max(0, Math.min(index, tabs.size() - 1)));
            }
        } else if (current < 0) {
            selectTab(0);
        }
    }

    /** 关闭标签后的焦点位置：上一个 / 右侧 / 左侧。 */
    private int focusAfterClose(int removedIndex) {
        int size = tabs.size();
        if (size <= 0) {
            return 0;
        }
        int mode = Prefs.closeTabFocus();
        if (mode == 0 && previousTab >= 0) {
            return Math.max(0, Math.min(previousTab, size - 1));
        }
        if (mode == 2) {
            return Math.max(0, Math.min(removedIndex - 1, size - 1));
        }
        return Math.min(removedIndex, size - 1);
    }

    /** 底栏（含悬浮外边距）占用高度：提示条据此让位。 */
    private int bottomBarHeight() {
        View bar = homeBar != null && homeBar.getVisibility() == View.VISIBLE
                ? homeBar : bottomBar;
        if (bar == null || bar.getVisibility() != View.VISIBLE) {
            return 0;
        }
        int height = bar.getHeight() > 0 ? bar.getHeight() : dp(56);
        if (Glass.floatingToolbar()) {
            height += dp(Glass.toolbarMargin());
        }
        return height;
    }

    private void pinTab(int index) {
        if (index <= 0 || index >= tabs.size()) {
            return;
        }
        Tab tab = tabs.remove(index);
        tabs.add(0, tab);
        selectTab(0);
    }

    private void closeOtherTabs(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        Tab kept = tabs.get(index);
        List<Tab> removed = new ArrayList<>();
        for (Tab tab : new ArrayList<>(tabs)) {
            if (tab != kept) {
                tabs.remove(tab);
                removed.add(tab);
            }
        }
        for (Tab tab : removed) {
            recycleThumb(tab);
            if (tab.web.getParent() != null) {
                ((ViewGroup) tab.web.getParent()).removeView(tab.web);
            }
            tab.web.stopLoading();
            tab.web.destroy();
        }
        cleanupIncognitoProfile();
        selectTab(tabs.indexOf(kept));
    }

    private String rememberClosed(Tab tab) {
        String url = tab.url;
        if (url == null || url.isEmpty() || UrlUtils.isInternal(url)) {
            return null;
        }
        String title = tab.title == null || tab.title.isEmpty() ? url : tab.title;
        CLOSED.addFirst(new ClosedTab(url, title));
        while (CLOSED.size() > MAX_CLOSED) {
            CLOSED.removeLast();
        }
        return title;
    }

    private void restoreClosed(int index) {
        List<ClosedTab> list = new ArrayList<>(CLOSED);
        if (index < 0 || index >= list.size()) {
            return;
        }
        ClosedTab item = list.remove(index);
        CLOSED.clear();
        CLOSED.addAll(list);
        newTab(item.url, false);
    }

    /** 采集当前标签与其余前几个标签的缩略图，并淘汰超出上限的。 */
    private void prepareThumbs() {
        Tab current = currentTab();
        if (current != null) {
            captureThumb(current);
        }
        for (Tab tab : tabs) {
            if (tab != current) {
                captureThumb(tab);
            }
        }
        pruneThumbs();
    }

    private void captureThumb(Tab tab) {
        if (tab == null || (tab.thumb != null && !tab.thumbStale)) {
            return;
        }
        Bitmap bitmap = renderThumb(tab.web);
        if (bitmap != null) {
            if (tab.thumb != null && tab.thumb != bitmap) {
                tab.thumb.recycle();
            }
            tab.thumb = bitmap;
        }
        tab.thumbStale = false;
    }

    /** capturePicture 不可用或页面为空时返回 null，由面板退化为首字母占位。 */
    private Bitmap renderThumb(WebView web) {
        if (web == null) {
            return null;
        }
        try {
            Picture picture = web.capturePicture();
            if (picture == null || picture.getWidth() <= 0 || picture.getHeight() <= 0) {
                return null;
            }
            int width = Math.min(THUMB_WIDTH, picture.getWidth());
            float scale = width / (float) picture.getWidth();
            int height = Math.max(1, Math.min(Math.round(picture.getHeight() * scale), 640));
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
            Canvas canvas = new Canvas(bitmap);
            canvas.scale(scale, scale);
            canvas.drawPicture(picture);
            return bitmap;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 只保留最近使用的 6 张缩略图，其余回收，避免长时间使用内存增长。 */
    private void pruneThumbs() {
        List<Tab> order = new ArrayList<>();
        Tab current = currentTab();
        if (current != null) {
            order.add(current);
        }
        for (Tab tab : tabs) {
            if (tab != current) {
                order.add(tab);
            }
        }
        int kept = 0;
        for (Tab tab : order) {
            if (tab.thumb == null) {
                continue;
            }
            kept++;
            if (kept > MAX_THUMBS) {
                recycleThumb(tab);
            }
        }
    }

    private void recycleThumb(Tab tab) {
        if (tab.thumb != null && !tab.thumb.isRecycled()) {
            tab.thumb.recycle();
        }
        tab.thumb = null;
        tab.thumbStale = true;
    }

    private void loadUrl(Tab tab, String url) {
        if (tab == null) {
            return;
        }
        // 用户主动导航时取消待执行的自动重试；同一地址重试时保留标记，避免无限重试
        if (autoRetryTask != null) {
            barHandler.removeCallbacks(autoRetryTask);
            autoRetryTask = null;
        }
        if (tab.autoRetryFor != null && !tab.autoRetryFor.equals(url)) {
            tab.autoRetryFor = null;
        }
        if (url == null || url.isEmpty()) {
            url = Prefs.homepage();
        }
        if (UrlUtils.isInternal(url)) {
            handleInternal(tab, url);
            return;
        }
        url = PrivacyNav.strip(url);
        String upgraded = PrivacyNav.upgrade(url);
        tab.httpsFrom = upgraded.startsWith("https://") && url.startsWith("http://")
                ? url : null;
        url = upgraded;
        tab.web.setBackgroundColor(color(R.color.surface));
        tab.web.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        tab.web.getSettings().setTextZoom(Prefs.fontZoom());
        applySiteSettings(tab.web, url);
        tab.urlBeforeLoad = tab.url;
        tab.url = url;
        tab.errorPage = false;
        java.util.Map<String, String> headers = PrivacyNav.headers();
        if (headers.isEmpty()) {
            tab.web.loadUrl(url);
        } else {
            tab.web.loadUrl(url, headers);
        }
        if (tab == currentTab()) {
            startLoadingLine(url);
            updateAddress();
            updateUi();
        }
    }

    /** 底栏加载线：发起加载或页面开始加载时启动，同一 URL 重复调用不会重置。 */
    private void startLoadingLine(String url) {
        if (loadLine == null) {
            return;
        }
        // 下拉刷新自带转圈，再叠一条进度线会打架
        if (refreshLayout != null && refreshLayout.isRefreshing()) {
            return;
        }
        lineUrl = url;
        loadLine.start();
        // 30 秒还没加载完时给一条可停止的提示，避免用户以为卡死
        barHandler.removeCallbacks(loadHintTask);
        barHandler.postDelayed(loadHintTask, 30000);
    }

    private final Runnable loadHintTask = () -> {
        if (loadHintBar == null || isFinishing()) {
            return;
        }
        Tab tab = currentTab();
        if (tab == null || tab.web == null || tab.web.getProgress() >= 100) {
            return;
        }
        // 错误页与主页不提示「仍在加载」
        if (tab.errorPage || UrlUtils.isInternal(tab.url)) {
            return;
        }
        loadHintBar.animate().cancel();
        loadHintBar.setVisibility(View.VISIBLE);
        loadHintBar.setAlpha(0f);
        loadHintBar.animate().alpha(1f).setDuration(160).start();
    };

    private void buildLoadHint() {
        loadHintBar = new LinearLayout(this);
        loadHintBar.setOrientation(LinearLayout.HORIZONTAL);
        loadHintBar.setGravity(Gravity.CENTER_VERTICAL);
        loadHintBar.setPadding(dp(18), dp(10), dp(4), dp(10));
        loadHintBar.setBackground(Glass.panelFallback(this, 18));
        loadHintBar.setVisibility(View.GONE);
        loadHintBar.setAlpha(0f);

        TextView text = new TextView(this);
        text.setText("仍在加载…");
        text.setTextSize(14);
        text.setTextColor(color(R.color.on_surface));
        text.setSingleLine(true);
        loadHintBar.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView stop = new TextView(this);
        stop.setText("停止");
        stop.setTextSize(14);
        stop.setTextColor(com.h.browser.ui.Ui.primary(this));
        stop.setPadding(dp(16), dp(6), dp(14), dp(6));
        stop.setBackground(com.h.browser.ui.Ui.ripple(this));
        stop.setOnClickListener(v -> {
            WebView web = currentWeb();
            if (web != null) {
                web.stopLoading();
            }
            stopLoadingLine();
        });
        loadHintBar.addView(stop, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        // 抬到底栏之上，避免被悬浮工具栏挡住
        params.setMargins(dp(14), 0, dp(14), dp(92));
        webContainer.addView(loadHintBar, params);
    }

    private void hideLoadHint() {
        barHandler.removeCallbacks(loadHintTask);
        if (loadHintBar == null || loadHintBar.getVisibility() != View.VISIBLE) {
            return;
        }
        loadHintBar.animate().cancel();
        loadHintBar.animate().alpha(0f).setDuration(140)
                .withEndAction(() -> loadHintBar.setVisibility(View.GONE)).start();
    }

    private void finishLoadingLine(String url) {
        if (loadLine == null) {
            return;
        }
        hideLoadHint();
        String from = lineUrl;
        lineUrl = null;
        if (from == null || url == null || from.equals(url)) {
            loadLine.finish();
            return;
        }
        // 上一个页面的回调可能晚到，host 不同时直接忽略
        String a = UrlUtils.host(from);
        String b = UrlUtils.host(url);
        if (a != null && !a.isEmpty() && a.equals(b)) {
            loadLine.finish();
        }
    }

    private void stopLoadingLine() {
        lineUrl = null;
        hideLoadHint();
        if (loadLine != null) {
            loadLine.cancel();
        }
    }

    private void handleInternal(String url) {
        handleInternal(currentTab(), url);
    }

    private void handleInternal(Tab tab, String url) {
        if (tab == null || isDataPage(url)) {
            return;
        }
        errorRetrying = false;
        String path = url.substring(4);
        int slash = path.indexOf('/');
        if (slash >= 0) {
            path = path.substring(0, slash);
        }
        switch (path) {
            case "tabs":
                showTabs();
                return;
            case "search":
                address.requestFocus();
                showKeyboard();
                return;
            case "settings":
                openSettings();
                return;
            case "downloader":
            case "downloads":
                openDownloads();
                return;
            case "vault":
                openVault();
                return;
            case "sync":
                openSync();
                return;
            case "scanner":
                startScan();
                return;
            case "ai":
                Ui.start(this, new Intent(this, AiChatActivity.class));
                return;
            case "media":
                Ui.start(this, new Intent(this, MediaListActivity.class));
                return;
            case "error":
                if (tab.errorUrl != null) {
                    loadUrl(tab, tab.errorUrl);
                }
                return;
            default:
                break;
        }
        tab.url = url;
        tab.title = "";
        if (tab.web.getWidth() == 0 || tab.web.getHeight() == 0) {
            final String pending = url;
            tab.web.getViewTreeObserver().addOnPreDrawListener(
                    new android.view.ViewTreeObserver.OnPreDrawListener() {
                        @Override
                        public boolean onPreDraw() {
                            android.view.ViewTreeObserver vto = tab.web.getViewTreeObserver();
                            if (vto.isAlive()) {
                                vto.removeOnPreDrawListener(this);
                            }
                            if (tab.web.getWidth() > 0) {
                                handleInternal(tab, pending);
                            }
                            return true;
                        }
                    });
            updateAddress();
            return;
        }
        boolean webHome = UrlUtils.isHome(url) && Prefs.homeWebView();
        if (webHome) {
            // 主页透明化：背景色与压暗交给下方的 homeBackdrop，主页自身不滚动
            tab.web.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            tab.web.setOverScrollMode(View.OVER_SCROLL_NEVER);
            // 主页字号由 CSS 控制，不跟随「网页字号」放大，避免宫格被截断
            tab.web.getSettings().setTextZoom(100);
        } else {
            tab.web.setBackgroundColor(color(R.color.surface));
            tab.web.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        }
        String html;
        try {
            html = InternalPages.render(this, url);
        } catch (Throwable t) {
            if (webHome) {
                fallbackToNativeHome();
                return;
            }
            html = "<html><body style='font-family:sans-serif;padding:24px'>"
                    + "页面渲染失败</body></html>";
        }
        tab.web.loadDataWithBaseURL(url, html, "text/html", "utf-8", null);
        scheduleRepaint(tab.web);
        stopLoadingLine();
        updateAddress();
    }

    /** 主页 WebView 渲染失败时自动回退原生主页（只提示一次，偏好写入后不再走网页版）。 */
    private void fallbackToNativeHome() {
        Prefs.setHomeWebView(false);
        toast("主页渲染失败，已切回原生主页");
        recreate();
    }

    private void scheduleRepaint(final WebView web) {
        for (long delay : new long[]{350, 1600}) {
            web.postDelayed(() -> forceRepaint(web), delay);
        }
    }

    private void forceRepaint(WebView web) {
        if (web.getParent() == null) {
            return;
        }
        // 不再用 INVISIBLE/VISIBLE 强制重绘：整块页面会瞬间消失，造成闪屏。
        web.invalidate();
        web.postInvalidateOnAnimation();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            updateHomeOverlay();
            Tab tab = currentTab();
            if (tab != null && UrlUtils.isInternal(tab.url)) {
                forceRepaint(tab.web);
            }
        }
    }

    public void reloadInternal() {
        Tab tab = currentTab();
        if (tab == null) {
            return;
        }
        if (tab.errorPage && tab.errorUrl != null) {
            loadUrl(tab, tab.errorUrl);
            return;
        }
        if (UrlUtils.isInternal(tab.url) && !isDataPage(tab.url)) {
            handleInternal(tab, tab.url);
        } else {
            tab.web.reload();
        }
    }

    public void refreshCurrentIfInternal() {
        Tab tab = currentTab();
        if (tab != null && UrlUtils.isInternal(tab.url) && !isDataPage(tab.url)) {
            handleInternal(tab, tab.url);
        }
    }

    private void submitAddress() {
        String query = address.getText().toString();
        if (query.trim().isEmpty()) {
            address.clearFocus();
            hideKeyboard();
            return;
        }
        search(query);
        hideKeyboard();
        address.clearFocus();
    }

    public void search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return;
        }
        String target = UrlUtils.toUrl(query);
        if (maybeOfferUserScript(target)) {
            return;
        }
        errorRetrying = false;
        if (Prefs.searchNewTab() && !UrlUtils.looksLikeUrl(query)) {
            newTab(target, false);
        } else {
            loadUrl(currentTab(), target);
        }
        updateAddress();
    }

    /** 主页网页调用：打开浏览器菜单。 */
    public void openPageMenu() {
        runOnUiThread(this::showMenu);
    }

    /** 主页网页调用：打开标签页面板。 */
    public void openPageTabs() {
        runOnUiThread(this::showTabs);
    }

    /** 主页搜索框联想：拉取 Bing 联想词后回写给主页脚本。 */
    public void homeSuggest(String query) {
        Tab tab = currentTab();
        if (tab == null || tab.web == null) {
            return;
        }
        final String q = query == null ? "" : query.trim();
        if (q.isEmpty() || !Prefs.homeSuggest()) {
            tab.web.evaluateJavascript("window.__hSuggest&&window.__hSuggest([])", null);
            return;
        }
        final int seq = ++suggestSeq;
        com.h.browser.core.SearchSuggest.fetch(q, (key, terms) -> runOnUiThread(() -> {
            if (seq != suggestSeq || isFinishing()) {
                return;
            }
            Tab active = currentTab();
            if (active == null || active.web == null || !isHomeTab(active)) {
                return;
            }
            org.json.JSONArray array = new org.json.JSONArray();
            int limit = Math.min(terms.size(), Prefs.searchSuggestCount());
            for (int i = 0; i < limit; i++) {
                array.put(terms.get(i));
            }
            active.web.evaluateJavascript(
                    "window.__hSuggest&&window.__hSuggest(" + array + ")", null);
        }));
    }

    /** 主页长按站点：弹原生快捷站点面板。 */
    public void showHomeSiteMenu(String url, String title, boolean pinned) {
        if (url == null || url.isEmpty()) {
            return;
        }
        homeEntryMenu(new HomeEntry(title, url, pinned));
    }

    /** 主页网页调用：固定站点到首页。 */
    public void pinHomeSite(String url, String title) {
        if (url == null || url.isEmpty()) {
            return;
        }
        pinHome(new HomeEntry(title, url, false));
    }

    /** 主页网页调用：取消固定。 */
    public void removeHomeSite(String url) {
        if (url != null && !url.isEmpty()) {
            removeHomePin(url);
        }
    }

    /** 地址栏输入建议：书签 → 历史 → 搜索；空输入时优先给「粘贴并打开」。 */
    private List<Suggestion> buildSuggestions(String query) {
        List<Suggestion> out = new ArrayList<>();
        if (query.isEmpty()) {
            String clip = clipboardUrl();
            Tab tab = currentTab();
            if (clip != null && (tab == null || !clip.equals(tab.url))) {
                out.add(new Suggestion("粘贴并打开：" + clip, clip));
            }
            return out;
        }
        Set<String> seen = new HashSet<>();
        for (Db.Item book : Db.get(this).searchBookmarks(query)) {
            if (out.size() >= 3) {
                break;
            }
            if (book.url == null || !seen.add(book.url)) {
                continue;
            }
            out.add(new Suggestion("★ " + suggestionLabel(book), book.url));
        }
        for (Db.Item record : Db.get(this).searchHistory(query, 8)) {
            if (out.size() >= 6) {
                break;
            }
            if (record.url == null || !seen.add(record.url)) {
                continue;
            }
            out.add(new Suggestion("↺ " + suggestionLabel(record), record.url));
        }
        if (!UrlUtils.looksLikeUrl(query)) {
            out.add(new Suggestion("搜索 “" + query + "”", "q:" + query));
        }
        return out;
    }

    /**
     * 拉取 Bing 联想词并合并进下拉：序号 + 输入比对，过期结果直接丢弃。
     * 关闭「搜索建议」、输入为空或像网址时都不发请求。
     */
    private void requestRemoteSuggestions(final String query) {
        final int seq = ++suggestSeq;
        if (!Prefs.searchSuggest() || query.isEmpty() || UrlUtils.looksLikeUrl(query)
                || suggestionAdapter == null) {
            return;
        }
        SearchSuggest.fetch(query, (key, terms) -> runOnUiThread(() -> {
            if (seq != suggestSeq || !editingAddress || terms.isEmpty()
                    || address == null || !address.hasFocus()) {
                return;
            }
            CharSequence now = address.getText();
            if (now == null || !query.equals(now.toString().trim())) {
                return;
            }
            List<Suggestion> merged = buildSuggestions(query);
            int insert = merged.size();
            if (!merged.isEmpty() && merged.get(merged.size() - 1).value.startsWith("q:")) {
                insert = merged.size() - 1;
            }
            Set<String> values = new HashSet<>();
            for (Suggestion item : merged) {
                values.add(item.value);
            }
            for (String term : terms) {
                if (insert >= 11) {
                    break;
                }
                if (term.equalsIgnoreCase(query) || !values.add("q:" + term)) {
                    continue;
                }
                merged.add(insert++, new Suggestion(term, "q:" + term));
            }
            // 按「联想条数」截断，并保证「搜索…」这一条始终保留
            int limit = Math.max(4, Prefs.searchSuggestCount());
            if (merged.size() > limit) {
                List<Suggestion> cut = new ArrayList<>(merged.subList(0, limit));
                for (Suggestion item : merged) {
                    if (!item.value.startsWith("q:")) {
                        continue;
                    }
                    boolean exists = false;
                    for (Suggestion kept : cut) {
                        if (kept.value.equals(item.value)) {
                            exists = true;
                            break;
                        }
                    }
                    if (!exists && !cut.isEmpty()) {
                        cut.set(cut.size() - 1, item);
                    }
                    break;
                }
                merged = cut;
            }
            suggestionAdapter.setItems(merged);
            sizeDropDown();
            address.showDropDown();
        }));
    }

    private String suggestionLabel(Db.Item item) {
        String title = item.title == null ? "" : item.title.trim();
        return title.isEmpty() ? item.url : title;
    }

    /** 剪贴板文本（可能为 null）。 */
    private String clipboardText() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null || manager.getPrimaryClip() == null
                || manager.getPrimaryClip().getItemCount() == 0) {
            return null;
        }
        CharSequence text = manager.getPrimaryClip().getItemAt(0).coerceToText(this);
        return text == null ? null : text.toString().trim();
    }

    private String clipboardUrl() {
        String value = clipboardText();
        if (value == null) {
            return null;
        }
        return value.startsWith("http://") || value.startsWith("https://") ? value : null;
    }

    /** 长按地址栏：菜单项由「设置 → 搜索 → 地址栏长按菜单项」决定。 */
    private void showAddressMenu() {
        final Tab tab = currentTab();
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetTitle(list, "地址栏", "长按快捷操作");
        final String clip = clipboardText();
        // 逗号包裹后匹配，避免 prefix 误命中（如 refresh 与 refreshxxx）
        final String enabled = "," + Prefs.addressMenuItems() + ",";
        if (enabled.contains(",paste,")) {
            item(list, sheet, R.drawable.ic_edit,
                    clip == null || clip.isEmpty() ? "粘贴" : "粘贴并前往", () -> {
                        if (clip == null || clip.isEmpty()) {
                            beginEdit();
                            return;
                        }
                        if (clip.startsWith("http://") || clip.startsWith("https://")) {
                            search(clip);
                        } else {
                            beginEdit();
                            address.setText(clip);
                            address.setSelection(address.getText().length());
                        }
                    });
        }
        if (tab != null && tab.url != null && !tab.url.isEmpty()) {
            if (enabled.contains(",copy,")) {
                item(list, sheet, R.drawable.ic_source, "复制当前网址", () -> copy(tab.url));
            }
            if (enabled.contains(",qr,")) {
                item(list, sheet, R.drawable.ic_scan, "分享二维码",
                        () -> com.h.browser.ui.QrDialog.show(this, tab.url, tab.title));
            }
            if (enabled.contains(",refresh,")
                    && (!UrlUtils.isInternal(tab.url) || isDataPage(tab.url))) {
                item(list, sheet, R.drawable.ic_refresh, "刷新", this::reloadOrStop);
            }
        }
        if (enabled.contains(",engine,")) {
            item(list, sheet, R.drawable.ic_search, "切换搜索引擎", this::pickSearchEngine);
        }
        sheet.show();
    }

    /** 地址栏长按菜单的快捷引擎切换，与设置页共用同一份内置列表。 */
    private void pickSearchEngine() {
        final String[][] engines = Prefs.SEARCH_ENGINES;
        String[] labels = new String[engines.length];
        int checked = -1;
        for (int i = 0; i < engines.length; i++) {
            labels[i] = engines[i][0];
            if (engines[i][1].equals(Prefs.searchEngine())) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this).setTitle("切换搜索引擎")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    Prefs.setSearchEngine(engines[which][1]);
                    toast("已切换为" + engines[which][0]);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    public void openUrl(String url, boolean newTab) {
        if (url == null || url.isEmpty()) {
            return;
        }
        if (maybeOfferUserScript(url)) {
            return;
        }
        errorRetrying = false;
        if (newTab) {
            newTab(url, Prefs.incognitoDefault());
        } else {
            loadUrl(currentTab(), url);
        }
    }

    /**
     * 命中 .user.js 链接时接管导航并弹窗确认安装。
     *
     * @return true 表示已接管，调用方不应再导航或下载
     */
    private boolean maybeOfferUserScript(String url) {
        if (url == null || !Prefs.userscriptPrompt()
                || !UserScriptInstaller.isUserScriptUrl(url)) {
            return false;
        }
        if (scriptPromptBusy || url.equals(scriptPromptUrl)) {
            return true;
        }
        scriptPromptBusy = true;
        scriptPromptUrl = url;
        toast("正在获取脚本…");
        new Thread(() -> {
            final UserScriptInstaller.Fetched fetched = UserScriptInstaller.fetch(url);
            runOnUiThread(() -> {
                scriptPromptBusy = false;
                if (isFinishing()) {
                    scriptPromptUrl = null;
                    return;
                }
                showUserScriptDialog(url, fetched);
            });
        }, "us-prompt").start();
        return true;
    }

    private void showUserScriptDialog(final String url, UserScriptInstaller.Fetched fetched) {
        if (fetched == null || fetched.error != UserScriptInstaller.ERROR_NONE) {
            String reason = fetched != null && fetched.error == UserScriptInstaller.ERROR_TOO_LARGE
                    ? "超过 2MB 上限" : "网络请求失败";
            new MaterialAlertDialogBuilder(this)
                    .setTitle(com.h.browser.i18n.L.t("无法安装这个脚本"))
                    .setMessage(com.h.browser.i18n.L.t(reason))
                    .setPositiveButton(com.h.browser.i18n.L.t("重试"), (d, w) -> {
                        scriptPromptUrl = null;
                        maybeOfferUserScript(url);
                    })
                    .setNegativeButton(com.h.browser.i18n.L.t("取消"), null)
                    .setOnDismissListener(d -> scriptPromptUrl = null)
                    .show();
            return;
        }
        final String source = fetched.source;
        if (!UserScriptInstaller.looksLikeUserScript(source)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(com.h.browser.i18n.L.t("无法安装这个脚本"))
                    .setMessage(com.h.browser.i18n.L.t("不是用户脚本"))
                    .setPositiveButton(com.h.browser.i18n.L.t("好"), null)
                    .setOnDismissListener(d -> scriptPromptUrl = null)
                    .show();
            return;
        }
        final UserScripts.Script preview = UserScriptInstaller.previewSource(source);
        final boolean update = UserScriptInstaller.installedByUrl(url) != null;
        String version = preview.version == null || preview.version.isEmpty()
                ? com.h.browser.i18n.L.t("未知") : preview.version;
        StringBuilder body = new StringBuilder();
        body.append(com.h.browser.i18n.L.t("名称")).append("：").append(preview.name).append('\n');
        body.append(com.h.browser.i18n.L.t("版本")).append("：").append(version).append('\n');
        if (preview.description != null && !preview.description.isEmpty()) {
            body.append(com.h.browser.i18n.L.t("说明")).append("：")
                    .append(preview.description).append('\n');
        }
        body.append(com.h.browser.i18n.L.t("适用")).append("：")
                .append(userScriptSites(preview)).append('\n');
        body.append(com.h.browser.i18n.L.t("来源")).append("：")
                .append(UrlUtils.host(url));
        Tab tab = currentTab();
        if (tab != null && tab.incognito) {
            body.append('\n').append(com.h.browser.i18n.L.t("用户脚本对所有标签生效，包括普通标签"));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(com.h.browser.i18n.L.t(update ? "更新用户脚本？" : "安装用户脚本？"))
                .setMessage(body.toString())
                .setPositiveButton(com.h.browser.i18n.L.t(update ? "更新" : "安装"),
                        (d, w) -> installUserScript(url, source))
                .setNeutralButton(com.h.browser.i18n.L.t("查看源码"),
                        (d, w) -> showUserScriptSource(url, source, update))
                .setNegativeButton(com.h.browser.i18n.L.t("取消"), null)
                .setOnDismissListener(d -> scriptPromptUrl = null)
                .show();
    }

    private void showUserScriptSource(final String url, final String source, final boolean update) {
        String text = source.length() > 60000
                ? source.substring(0, 60000) + "\n\n…" : source;
        TextView code = new TextView(this);
        code.setText(text);
        code.setTextSize(12);
        code.setTypeface(android.graphics.Typeface.MONOSPACE);
        code.setTextIsSelectable(true);
        code.setPadding(dp(16), dp(12), dp(16), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(code, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(this)
                .setTitle(com.h.browser.i18n.L.t("查看源码"))
                .setView(scroll)
                .setPositiveButton(com.h.browser.i18n.L.t(update ? "更新" : "安装"),
                        (d, w) -> installUserScript(url, source))
                .setNegativeButton(com.h.browser.i18n.L.t("关闭"), null)
                .setOnDismissListener(d -> scriptPromptUrl = null)
                .show();
    }

    private void installUserScript(final String url, final String source) {
        final UserScripts.Script installed;
        try {
            installed = UserScriptInstaller.install(this, url, source);
        } catch (Throwable t) {
            toast("安装失败");
            return;
        }
        scriptPromptUrl = null;
        Tab tab = currentTab();
        String page = tab == null ? null : tab.url;
        final WebView web = currentWeb();
        if (web == null || page == null || !UserScripts.matches(installed, page)) {
            toast(com.h.browser.i18n.L.t("已安装：") + installed.name);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(com.h.browser.i18n.L.t("已安装：") + installed.name)
                .setMessage(com.h.browser.i18n.L.t("刷新页面后生效"))
                .setPositiveButton(com.h.browser.i18n.L.t("刷新"), (d, w) -> web.reload())
                .setNegativeButton(com.h.browser.i18n.L.t("稍后"), null)
                .show();
    }

    private String userScriptSites(UserScripts.Script script) {
        List<String> hosts = new ArrayList<>();
        collectScriptHosts(hosts, script.matches);
        collectScriptHosts(hosts, script.includes);
        if (hosts.isEmpty()) {
            return com.h.browser.i18n.L.t("未声明");
        }
        StringBuilder out = new StringBuilder();
        int shown = Math.min(3, hosts.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                out.append("、");
            }
            out.append(hosts.get(i));
        }
        if (hosts.size() > shown) {
            out.append(' ').append(com.h.browser.i18n.L.t("等"))
                    .append(hosts.size()).append(com.h.browser.i18n.L.t("个站点"));
        }
        return out.toString();
    }

    private static void collectScriptHosts(List<String> hosts, List<String> patterns) {
        if (patterns == null) {
            return;
        }
        for (String pattern : patterns) {
            if (pattern == null) {
                continue;
            }
            String value = pattern.trim();
            if (value.isEmpty()) {
                continue;
            }
            if ("<all_urls>".equals(value)) {
                value = com.h.browser.i18n.L.t("所有站点");
            } else {
                int scheme = value.indexOf("://");
                if (scheme >= 0) {
                    value = value.substring(scheme + 3);
                }
                int slash = value.indexOf('/');
                if (slash >= 0) {
                    value = value.substring(0, slash);
                }
            }
            if (!value.isEmpty() && !hosts.contains(value)) {
                hosts.add(value);
            }
        }
    }

    /**
     * 纯下载/用户脚本提示不会触发页面导航，loadUrl 乐观写入的地址要还原成发起前的页面，
     * 否则底栏停在下载链接、主页层被隐藏，与 WebView 实际内容不一致。
     */
    private void restoreAddress(Tab tab, boolean restore) {
        if (!restore || tab == null) {
            return;
        }
        tab.url = tab.urlBeforeLoad;
        tab.urlBeforeLoad = null;
        if (tab == currentTab()) {
            updateAddress();
        }
    }

    private void goBack() {
        WebView web = currentWeb();
        if (!atHome() && web != null && web.canGoBack()) {
            web.goBack();
        } else if (tabs.size() > 1) {
            closeTab(current, true);
        }
    }

    /** 当前标签停在主页：主页是起点页，不进历史，返回时不应退回内页。 */
    private boolean atHome() {
        Tab tab = currentTab();
        return tab != null && UrlUtils.isHome(tab.url);
    }

    private void goForward() {
        WebView web = currentWeb();
        if (web != null && web.canGoForward()) {
            web.goForward();
        }
    }

    private void reloadOrStop() {
        WebView web = currentWeb();
        if (web == null) {
            return;
        }
        Tab tab = currentTab();
        if (tab != null && tab.errorPage && tab.errorUrl != null) {
            loadUrl(tab, tab.errorUrl);
        } else if (tab != null && UrlUtils.isInternal(tab.url) && !isDataPage(tab.url)) {
            handleInternal(tab, tab.url);
        } else {
            web.reload();
        }
    }

    private void updateAddress() {
        Tab tab = currentTab();
        if (tab == null) {
            return;
        }
        if (errorOverlay != null && !errorRetrying) {
            if (errorUrlView != null) {
                errorUrlView.setText(tab.errorUrl == null ? "" : tab.errorUrl);
            }
            updateHttpFallback(tab);
            errorOverlay.setVisibility(tab.errorPage ? View.VISIBLE : View.GONE);
        }
        // 首页与内页（书签/历史等）都在本应用内渲染，但地址栏表现要区分：
        // 只有首页显示「主页 + 扫码」，内页显示自己的标题并给刷新。
        boolean home = UrlUtils.isHome(tab.url);
        boolean internalPage = UrlUtils.isInternal(tab.url) && !home && !isDataPage(tab.url);
        updateBarMode();
        if (titleView != null) {
            titleView.setText(addressLabel(tab, home));
        }
        if (addressLead != null) {
            String current = tab.url == null ? "" : tab.url;
            if (home || internalPage) {
                addressLead.setImageResource(R.drawable.ic_search);
                addressLead.setContentDescription("搜索或输入网址");
                addressLead.clearColorFilter();
            } else if (current.startsWith("https://")) {
                addressLead.setImageResource(R.drawable.ic_lock);
                addressLead.setContentDescription("安全连接");
                addressLead.clearColorFilter();
            } else if (current.startsWith("http://")) {
                addressLead.setImageResource(R.drawable.ic_warning);
                addressLead.setContentDescription("不安全连接");
                addressLead.setColorFilter(color(R.color.error));
            } else {
                addressLead.setImageResource(R.drawable.ic_shield_check);
                addressLead.setContentDescription("网站信息");
                addressLead.clearColorFilter();
            }
        }
        applyRefreshState();
        updateHomeOverlay();
        if (editingAddress || address.hasFocus()) {
            updateClearButton();
            return;
        }
        String url = tab.url;
        settingAddress = true;
        address.setText(home || internalPage ? "" : url);
        address.setSelection(address.getText().length());
        settingAddress = false;
        updateClearButton();
    }

    private String addressLabel(Tab tab, boolean home) {
        if (home) {
            return tab.incognito ? "无痕 · 主页" : "主页";
        }
        String url = tab.url == null ? "" : tab.url;
        String title = tab.title;
        boolean internal = UrlUtils.isInternal(url);
        // 内页的 <title> 还没回传时先用中文名称占位，避免地址栏闪出 v://bookmarks
        if (internal && (title == null || title.isEmpty() || title.equals(url))) {
            title = internalLabel(url);
        }
        String host = UrlUtils.host(url);
        int style = Prefs.addressStyle();
        String label;
        if (style == 0 || internal) {
            label = title == null || title.isEmpty() || title.equals(url)
                    ? (host.isEmpty() ? url : host) : title;
        } else if (style == 2) {
            int scheme = url.indexOf("://");
            label = scheme >= 0 ? url.substring(scheme + 3) : url;
        } else {
            label = host.startsWith("www.") ? host.substring(4) : host;
            if (label.isEmpty()) {
                label = title == null || title.isEmpty() ? url : title;
            }
        }
        return tab.incognito ? "无痕 · " + label : label;
    }

    /** 内页固定名称；未知内页返回 null 时沿用域名/地址兜底。 */
    private static String internalLabel(String url) {
        int start = url.indexOf("://");
        String path = start >= 0 ? url.substring(start + 3) : url;
        int slash = path.indexOf('/');
        if (slash >= 0) {
            path = path.substring(0, slash);
        }
        switch (path) {
            case "home":
                return "主页";
            case "bookmarks":
                return "书签";
            case "history":
                return "历史";
            case "log":
                return "拦截日志";
            case "privacy":
                return "隐私报告";
            case "about":
                return "关于";
            case "skins":
                return "主页皮肤";
            default:
                return null;
        }
    }

    private void updateTabCount() {
        String count = String.valueOf(Math.max(1, tabs.size()));
        if (tabCount != null) {
            tabCount.setText(count);
        }
        if (homeTabCount != null) {
            homeTabCount.setText(count);
        }
    }

    private void updateClearButton() {
        if (clearButton == null) {
            return;
        }
        boolean show = editingAddress && address.getText().length() > 0;
        clearButton.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** 冷启动衔接系统启动页：纯色或 Logo 二选一，短暂停留后淡出。 */
    private void showSplashOverlay() {
        if (stage == null) {
            return;
        }
        final FrameLayout cover = new FrameLayout(this);
        cover.setBackgroundColor(getResources().getColor(R.color.surface));
        cover.setClickable(true);
        if (Prefs.splashStyle() == 0) {
            HMarkView mark = new HMarkView(this);
            int width = dp(92);
            cover.addView(mark, new FrameLayout.LayoutParams(width, Math.round(width * 0.84f),
                    Gravity.CENTER));
        }
        stage.addView(cover, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        cover.postDelayed(() -> {
            long duration = Motion.duration(this, 220);
            if (duration <= 0) {
                if (cover.getParent() instanceof ViewGroup) {
                    ((ViewGroup) cover.getParent()).removeView(cover);
                }
                return;
            }
            cover.animate().alpha(0f).setDuration(duration).setInterpolator(Motion.exit())
                    .withEndAction(() -> {
                        if (cover.getParent() instanceof ViewGroup) {
                            ((ViewGroup) cover.getParent()).removeView(cover);
                        }
                    }).start();
        }, 260);
    }

    /** 无痕标签页禁止截图：随当前标签切换即时开合 FLAG_SECURE。 */
    private void applySecureFlag() {
        Tab tab = currentTab();
        boolean secure = Prefs.incognitoSecure() && tab != null && tab.incognito;
        if (secure) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    private void updateUi() {
        Tab tab = currentTab();
        if (tab == null || tab.web == null) {
            return;
        }
        // 没有前进历史时按钮点了没有任何反应，置灰避免出现「可点但无反馈」的死按钮
        float dim = 0.4f;
        boolean canForward = tab.web.canGoForward();
        if (backButton != null) {
            backButton.setAlpha(1f);
        }
        if (forwardButton != null) {
            forwardButton.setAlpha(canForward ? 1f : dim);
        }
        if (homeBackButton != null) {
            homeBackButton.setAlpha(1f);
        }
        if (homeForwardButton != null) {
            homeForwardButton.setAlpha(canForward ? 1f : dim);
        }
        updateTabCount();
        updateAddress();
        applySecureFlag();
        // 切换标签后按当前网页进度同步刷新按钮：加载中显示停止，空闲显示刷新
        boolean loading = tab.web.getProgress() < 100;
        if (loading != pageLoading) {
            pageLoading = loading;
            applyRefreshState();
        }
    }

    private void applyWebDarkToTabs(boolean reload) {
        // 网页深色三态：关 / 跟随界面 / 强制
        boolean enable = Prefs.webDarkFor(Glass.night(this));
        for (Tab tab : tabs) {
            if (tab.web == null) {
                continue;
            }
            try {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(
                            tab.web.getSettings(), enable);
                } else if (Build.VERSION.SDK_INT >= 29) {
                    tab.web.getSettings().setForceDark(enable
                            ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
                }
            } catch (Throwable ignored) {
            }
            if (reload && !UrlUtils.isInternal(tab.url)) {
                tab.web.reload();
            }
        }
    }

    private void injectCosmetic(WebView web, String url) {
        if (UrlUtils.isInternal(url) || !AdBlock.isEnabled() || !siteAdAllowed(url)) {
            return;
        }
        String script = AdBlock.injectScript(url);
        if (!script.isEmpty()) {
            web.evaluateJavascript(script, null);
        }
    }

    private boolean isNetworkError(int code) {
        return code == WebViewClient.ERROR_HOST_LOOKUP
                || code == WebViewClient.ERROR_CONNECT
                || code == WebViewClient.ERROR_TIMEOUT;
    }

    private void showError(String failingUrl, int errorCode) {
        Tab tab = currentTab();
        if (tab == null || tab.web == null) {
            return;
        }
        setPageLoading(false);
        tab.errorUrl = failingUrl;
        tab.errorPage = true;
        errorRetrying = false;
        boolean network = isNetworkError(errorCode);
        // 同一地址只自动重试一次；仍失败时把决定权交回用户
        boolean willRetry = network && !failingUrl.equals(tab.autoRetryFor);
        if (errorOverlay != null) {
            if (errorUrlView != null) {
                errorUrlView.setText(failingUrl);
            }
            updateHttpFallback(tab);
            fillErrorSuggestions(network, failingUrl);
            if (errorStatusView != null) {
                errorStatusView.setVisibility(network ? View.VISIBLE : View.GONE);
                if (willRetry) {
                    errorStatusView.setText("2 秒后自动重试…");
                } else if (network) {
                    errorStatusView.setText("已自动重试一次，仍无法连接");
                }
            }
            errorOverlay.setVisibility(View.VISIBLE);
        }
        if (retryButton != null) {
            retryButton.setEnabled(!willRetry);
            retryButton.setAlpha(willRetry ? 0.6f : 1f);
        }
        if (willRetry) {
            tab.autoRetryFor = failingUrl;
            scheduleAutoRetry(tab, failingUrl);
        }
    }

    /** 网络类错误给出可执行建议：检查网络 / 尝试 HTTP / 复制地址。 */
    private void fillErrorSuggestions(boolean network, String url) {
        if (errorSuggestions == null) {
            return;
        }
        errorSuggestions.removeAllViews();
        if (network) {
            errorSuggestions.addView(suggestionRow("检查网络连接", this::openNetworkSettings));
        }
        if (network && url != null && url.startsWith("https://")) {
            final String target = "http://" + url.substring("https://".length());
            errorSuggestions.addView(suggestionRow("尝试用 HTTP 打开", () -> loadAfterError(target)));
        }
        if (url != null && !url.isEmpty()) {
            errorSuggestions.addView(suggestionRow("复制地址", () -> copy(url)));
        }
        errorSuggestions.setVisibility(errorSuggestions.getChildCount() > 0
                ? View.VISIBLE : View.GONE);
    }

    private TextView suggestionRow(String label, Runnable action) {
        TextView row = new TextView(this);
        row.setText("· " + label);
        row.setTextSize(15);
        row.setTextColor(com.h.browser.ui.Ui.primary(this));
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setBackground(com.h.browser.ui.Ui.ripple(this));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private void openNetworkSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));
        } catch (Throwable t) {
            toast("请打开系统设置检查网络");
        }
    }

    private void loadAfterError(String url) {
        Tab tab = currentTab();
        if (tab == null) {
            return;
        }
        tab.errorPage = false;
        tab.errorUrl = null;
        tab.autoRetryFor = null;
        errorRetrying = false;
        if (errorOverlay != null) {
            errorOverlay.setVisibility(View.GONE);
        }
        loadUrl(tab, url);
    }

    private void scheduleAutoRetry(final Tab tab, final String url) {
        if (autoRetryTask != null) {
            barHandler.removeCallbacks(autoRetryTask);
        }
        autoRetryTask = () -> {
            autoRetryTask = null;
            if (isFinishing() || currentTab() != tab || tabs.indexOf(tab) < 0) {
                return;
            }
            // 重试期间保持错误页可见，避免露出 WebView 自带的英文错误页
            errorRetrying = true;
            if (errorStatusView != null) {
                errorStatusView.setText("正在自动重试…");
            }
            loadUrl(tab, url);
        };
        barHandler.postDelayed(autoRetryTask, 2000);
    }

    private static final class MenuGestureLayout extends SheetGesture {
        MenuGestureLayout(Context context) {
            super(context);
        }
    }

    private static final class MenuAction {
        final String id;
        final int icon;
        final String label;
        final boolean enabled;
        final Runnable task;

        MenuAction(String id, int icon, String label, boolean enabled, Runnable task) {
            this.id = id;
            this.icon = icon;
            this.label = label;
            this.enabled = enabled;
            this.task = task;
        }
    }

    private void showMenu() {
        if (menuDialog != null) {
            return;
        }
        // 菜单展开期间按钮保持激活态，收起时恢复，让「点开/切换」有明确反馈
        setToolActive(menuButton, true);
        setToolActive(homeMenuButton, true);
        if (editingAddress) {
            hideKeyboard();
            endEdit();
        }
        if (barHidden) {
            barHidden = false;
            updateBottomBarLift();
        }
        Haptics.tap(toolbar == null ? root : toolbar);
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        float radius = dp(Glass.outerRadius());
        final GlassDrawable menuGlass;
        if (Glass.enabled() && Build.VERSION.SDK_INT >= 26) {
            menuGlass = new GlassDrawable(getWindow(), true, Glass.outerRadius(), Glass.curve());
            menuGlass.setTintAlpha(Glass.preset().menuDay, Glass.preset().menuNight);
            menuGlass.setDrawShadow(false);
            sheet.setBackground(menuGlass);
        } else {
            menuGlass = null;
            GradientDrawable sheetBg = Glass.enabled()
                    ? Glass.panel(this, Glass.outerRadius())
                    : new GradientDrawable();
            if (!Glass.enabled()) {
                sheetBg.setColor(color(R.color.surface_container));
            }
            sheetBg.setCornerRadii(new float[]{radius, radius, radius, radius,
                    radius, radius, radius, radius});
            sheet.setBackground(sheetBg);
        }
        sheet.setPadding(dp(8), dp(14), dp(8), 0);
        sheet.setClickable(true);

        final List<List<MenuAction>> pages = buildMenuPages();
        final int[] currentPage = {0};

        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, dp(2), 0, dp(2));
        final List<View> dotViews = new ArrayList<>();

        final Runnable[] closeRef = new Runnable[1];
        for (int i = 0; i < pages.size(); i++) {
            FrameLayout holder = new FrameLayout(this);
            holder.setBackground(selectableBackground());
            holder.setContentDescription("菜单第" + (i + 1) + "页");
            View dot = new View(this);
            holder.addView(dot, new FrameLayout.LayoutParams(dp(5), dp(5), Gravity.CENTER));
            final int index = i;
            holder.setOnClickListener(v -> {
                if (currentPage[0] == index) {
                    return;
                }
                int direction = index > currentPage[0] ? 1 : -1;
                currentPage[0] = index;
                animateMenuPage(grid, dotViews, pages, index, dialog, direction);
            });
            dots.addView(holder, new LinearLayout.LayoutParams(dp(17), dp(17)));
            dotViews.add(dot);
        }
        sheet.addView(dots, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dots.setVisibility(pages.size() > 1 ? View.VISIBLE : View.GONE);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        footer.setPadding(dp(12), 0, dp(16), dp(2));
        footer.addView(toolButton(R.drawable.ic_power, "退出", v -> {
            dialog.dismiss();
            finish();
        }), new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        chevronParams.leftMargin = dp(12);
        footer.addView(toolButton(R.drawable.ic_chevron_down, "收起菜单",
                v -> {
                    if (closeRef[0] != null) {
                        closeRef[0].run();
                    }
                }), chevronParams);
        sheet.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        renderMenuPage(grid, dotViews, pages.get(0), 0, dialog);

        MenuGestureLayout floating = new MenuGestureLayout(this);
        floating.setClipChildren(false);
        floating.setClipToPadding(false);
        final GlassShadowView menuShadow;
        if (menuGlass != null) {
            menuShadow = new GlassShadowView(this);
            GlassPreset p = Glass.preset();
            menuShadow.setShape(Glass.outerRadius(), Glass.curve());
            menuShadow.setShadow(p.shadowAlpha, p.shadowSpreadDp + 8f, p.shadowSigmaDp);
            floating.addView(menuShadow, new FrameLayout.LayoutParams(0, 0));
        } else {
            menuShadow = null;
        }
        View anchorBar = homeBar != null && homeBar.getVisibility() == View.VISIBLE
                ? homeBar : bottomBar;
        int barHeight = anchorBar == null || anchorBar.getHeight() <= 0
                ? dp(56) : anchorBar.getHeight();
        int barMargin = Glass.floatingToolbar() ? dp(Glass.toolbarMargin()) : 0;
        final int sidePadding = dp(14);
        floating.setPadding(sidePadding, 0, sidePadding, 0);
        // 菜单遮罩与 GlassSheet 共用同一套透明度与时长
        final float menuScrimMax = Glass.night(this) ? Motion.SCRIM_NIGHT : Motion.SCRIM_DAY;
        final View menuScrim = new View(this);
        menuScrim.setBackgroundColor(android.graphics.Color.BLACK);
        menuScrim.setAlpha(0f);
        menuScrim.setVisibility(View.GONE);
        menuScrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams scrimParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        scrimParams.leftMargin = -sidePadding;
        scrimParams.rightMargin = -sidePadding;
        floating.addView(menuScrim, 0, scrimParams);
        FrameLayout.LayoutParams sheetParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        // R93 菜单底边距底栏顶部约 15dp
        sheetParams.bottomMargin = barHeight + barMargin + dp(15);
        floating.addView(sheet, sheetParams);
        final Runnable closeMenu = () -> {
            if (!dialog.isShowing()) {
                return;
            }
            float distance = Math.max(0f, sheet.getTranslationY()) + dp(70);
            sheet.animate().translationY(distance).alpha(0f)
                    .setDuration(Motion.duration(this, Motion.OUT))
                    .setInterpolator(Motion.exit())
                    .withEndAction(dialog::dismiss).start();
            if (menuShadow != null) {
                menuShadow.animate().translationY(distance).alpha(0f)
                        .setDuration(Motion.duration(this, Motion.OUT)).start();
            }
            Motion.scrimOut(menuScrim);
        };
        closeRef[0] = closeMenu;
        floating.setOnClickListener(v -> closeMenu.run());
        floating.setCallback(new MenuGestureLayout.Callback() {
            @Override
            public void onHorizontal(float dx) {
                if (pages.size() > 1) {
                    grid.setTranslationX(dx * 0.32f);
                }
            }

            @Override
            public void onPageSwipe(float dx) {
                if (pages.size() <= 1) {
                    return;
                }
                int direction = dx < 0 ? 1 : -1;
                int next = currentPage[0] + direction;
                if (Math.abs(dx) < dp(36) || next < 0 || next >= pages.size()) {
                    grid.animate().translationX(0f)
                            .setDuration(Motion.duration(BrowserActivity.this, Motion.FAST))
                            .setInterpolator(Motion.enter()).start();
                    return;
                }
                currentPage[0] = next;
                animateMenuPage(grid, dotViews, pages, next, dialog, direction);
            }

            @Override
            public void onDrag(float dy) {
                sheet.setTranslationY(dy);
                sheet.setAlpha(1f - Math.min(0.45f,
                        dy / Math.max(1f, sheet.getHeight()) * 0.8f));
                if (menuShadow != null) {
                    menuShadow.setTranslationY(dy);
                }
                if (menuScrim.getVisibility() == View.VISIBLE) {
                    float ratio = Math.min(1f,
                            dy / Math.max(1f, sheet.getHeight() + dp(70)));
                    menuScrim.setAlpha(Math.max(0.08f, menuScrimMax * (1f - ratio)));
                }
            }

            @Override
            public void onDragRelease(float dy, float velocityY) {
                if (dy > dp(88) || velocityY > 1100f) {
                    closeMenu.run();
                    return;
                }
                sheet.animate().translationY(0f).alpha(1f)
                        .setDuration(Motion.duration(BrowserActivity.this, Motion.OUT))
                        .setInterpolator(Motion.enter()).start();
                if (menuShadow != null) {
                    menuShadow.animate().translationY(0f).alpha(1f)
                            .setDuration(Motion.duration(BrowserActivity.this, Motion.OUT)).start();
                }
                if (menuScrim.getVisibility() == View.VISIBLE) {
                    menuScrim.animate().alpha(menuScrimMax)
                            .setDuration(Motion.duration(BrowserActivity.this, Motion.OUT))
                            .setInterpolator(Motion.enter()).start();
                }
            }
        });
        if (Build.VERSION.SDK_INT >= 21) {
            sheet.setElevation(dp(menuGlass != null ? 0 : 24));
            sheet.setClipToOutline(false);
        }
        final Runnable placeMenuShadow = () -> {
            if (menuShadow == null || sheet.getWidth() <= 0 || sheet.getHeight() <= 0) {
                return;
            }
            float spread = menuShadow.spreadPx();
            int sw = sheet.getWidth() + Math.round(spread * 2);
            int sh = sheet.getHeight() + Math.round(spread * 2 + dp(6));
            int left = Math.round(sheet.getLeft() - sidePadding - spread);
            int top = Math.round(sheet.getTop() - spread);
            FrameLayout.LayoutParams lp =
                    (FrameLayout.LayoutParams) menuShadow.getLayoutParams();
            if (lp.width != sw || lp.height != sh || lp.leftMargin != left
                    || lp.topMargin != top) {
                lp.width = sw;
                lp.height = sh;
                lp.gravity = Gravity.TOP | Gravity.LEFT;
                lp.leftMargin = left;
                lp.topMargin = top;
                menuShadow.setLayoutParams(lp);
            }
            if (menuGlass != null && menuGlass.backdrop() != null) {
                menuShadow.setBackdrop(menuGlass.backdrop(),
                        spread - menuGlass.offsetX(),
                        spread - menuGlass.offsetY(),
                        Glass.night(BrowserActivity.this) ? 0.34f : 0.18f);
            }
        };
        sheet.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (v.getWidth() > 0 && v.getHeight() > 0) {
                G2Path.applyOutline(v, dp(Glass.outerRadius()), Glass.curve() / 100f);
            }
            placeMenuShadow.run();
        });
        if (menuGlass != null) {
            menuGlass.setOnBuilt(() -> sheet.post(placeMenuShadow));
        }
        dialog.setContentView(floating);
        menuDialog = dialog;
        // 窗口参数必须在 show() 之前设置，否则首帧会按默认居中小窗绘制，
        // 出现先闪到一侧再跳到正确位置的跳变。
        android.view.Window menuWindow = dialog.getWindow();
        if (menuWindow != null) {
            menuWindow.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    android.graphics.Color.TRANSPARENT));
            menuWindow.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            menuWindow.setDimAmount(0f);
            menuWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            menuWindow.setGravity(Gravity.BOTTOM);
            menuWindow.setWindowAnimations(0);
            if (Glass.frosted()) {
                Glass.applyWindowBlur(menuWindow);
            }
        }
        floating.setAlpha(0f);
        sheet.setTranslationY(dp(Motion.SHEET_LIFT_DP));
        if (menuShadow != null) {
            menuShadow.setTranslationY(dp(Motion.SHEET_LIFT_DP));
        }
        dialog.setOnShowListener(d -> {
            floating.animate().alpha(1f)
                    .setDuration(Motion.duration(this, Motion.FAST))
                    .setInterpolator(Motion.enter()).start();
            sheet.animate().translationY(0f)
                    .setDuration(Motion.duration(this, Motion.STD))
                    .setInterpolator(Motion.enter()).start();
            if (menuShadow != null) {
                menuShadow.animate().translationY(0f)
                        .setDuration(Motion.duration(this, Motion.STD)).start();
            }
            Motion.scrimIn(menuScrim, menuScrimMax);
        });
        dialog.setOnDismissListener(d -> {
            menuDialog = null;
            setToolActive(menuButton, false);
            setToolActive(homeMenuButton, false);
            if (menuGlass != null) {
                menuGlass.release();
            }
        });
        com.h.browser.i18n.L.localize(sheet);
        dialog.show();
        if (menuGlass != null) {
            sheet.post(menuGlass::refresh);
            sheet.postDelayed(menuGlass::refresh, 260);
        }
    }

    private List<List<MenuAction>> buildMenuPages() {
        return buildMenuPages(true);
    }

    private List<List<MenuAction>> buildMenuPages(boolean applyHidden) {
        boolean content = hasContentPage();
        Set<String> hidden = MenuDefs.hiddenIds();
        int limit = applyHidden && Glass.menuSimple()
                ? MenuDefs.SIMPLE_COUNT : Integer.MAX_VALUE;
        List<MenuAction> actions = new ArrayList<>();
        for (String id : MenuDefs.order()) {
            if (applyHidden && !MenuDefs.CUSTOMIZE_ID.equals(id) && hidden.contains(id)) {
                continue;
            }
            MenuAction action = buildMenuAction(id, content);
            if (action == null) {
                continue;
            }
            actions.add(action);
            if (actions.size() >= limit) {
                break;
            }
        }
        if (translateJob != null || pageTranslated) {
            for (int i = 0; i < actions.size(); i++) {
                MenuAction action = actions.get(i);
                if ("pagetranslate".equals(action.id)) {
                    actions.set(i, new MenuAction(action.id, action.icon,
                            translateJob != null ? "停止翻译" : "恢复原文",
                            action.enabled, action.task));
                }
            }
        }
        if (actions.isEmpty()) {
            actions.add(buildMenuAction(MenuDefs.CUSTOMIZE_ID, content));
        }
        if (UserScripts.hasCommands()) {
            actions.add(new MenuAction("script_cmd", R.drawable.ic_menu, "脚本命令", true,
                    this::showScriptCommands));
        }
        if (ExtensionManager.hasAny(this)) {
            actions.add(new MenuAction("extensions", R.drawable.ic_menu, "扩展", true,
                    () -> startActivity(new Intent(BrowserActivity.this,
                            ExtensionsActivity.class))));
        }
        List<List<MenuAction>> pages = new ArrayList<>();
        if (applyHidden && Glass.menuSimple()) {
            pages.add(actions);
            return pages;
        }
        for (int start = 0; start < actions.size(); start += MenuDefs.PAGE_SIZE) {
            pages.add(new ArrayList<>(actions.subList(start,
                    Math.min(actions.size(), start + MenuDefs.PAGE_SIZE))));
        }
        return pages;
    }

    private void showScriptCommands() {
        List<String[]> commands = UserScripts.commands();
        if (commands.isEmpty()) {
            toast("当前页面没有脚本命令");
            return;
        }
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetTitle(list, "脚本命令", "由当前页面的用户脚本注册");
        for (String[] command : commands) {
            sheetButtonRow(list, command[2], color(R.color.primary), () -> {
                sheet.dismiss();
                WebView web = currentWeb();
                if (web != null) {
                    web.evaluateJavascript("window.__hMenuCmd && window.__hMenuCmd("
                            + JSONObject.quote(command[1]) + ")", null);
                }
            });
        }
        sheet.show();
    }

    private MenuAction buildMenuAction(String id, boolean content) {        MenuDefs.Item item = MenuDefs.find(id);
        if (item == null) {
            return null;
        }
        Runnable task;
        switch (id) {
            case "night":
                task = this::toggleNightMode;
                break;
            case "bookmarks":
                task = () -> openUrl("v://bookmarks", false);
                break;
            case "history":
                task = () -> openUrl("v://history", false);
                break;
            case "downloads":
                task = this::openDownloads;
                break;
            case "incognito":
                task = () -> newTab(Prefs.homepage(), true);
                break;
            case "share":
                task = this::sharePage;
                break;
            case "add_bookmark":
                task = this::showAddBookmarkDialog;
                break;
            case "desktop":
                task = this::uaDialog;
                break;
            case "toolbox":
                task = this::toolboxDialog;
                break;
            case "settings":
                task = this::openSettings;
                break;
            case "find":
                task = this::showFindBar;
                break;
            case "save":
                task = this::saveOffline;
                break;
            case "offline":
                task = () -> openUrl("v://saved", false);
                break;
            case "translate":
                task = this::translateSelection;
                break;
            case "pagetranslate":
                task = this::pageTranslate;
                break;
            case "source":
                task = this::viewSource;
                break;
            case "fullscreen":
                task = this::toggleFullscreen;
                break;
            case "pip":
                task = this::togglePip;
                break;
            case "images":
                task = this::toggleImages;
                break;
            case "sniffer":
                task = () -> Ui.start(this, new Intent(this, MediaListActivity.class));
                break;
            case "site_settings":
                task = this::siteSettingsDialog;
                break;
            case "netlog":
                task = this::showNetLog;
                break;
            case "scan":
                task = this::startScan;
                break;
            case "shortcut":
                task = this::addShortcut;
                break;
            case "tts":
                task = this::readAloud;
                break;
            case "ai":
                task = this::askAi;
                break;
            case "rotate":
                task = this::orientationDialog;
                break;
            case "adblock":
                task = this::toggleAdBlock;
                break;
            case "mark_ad":
                task = this::markAd;
                break;
            case "font":
                task = this::showZoomDialog;
                break;
            case "report":
                task = this::reportSite;
                break;
            case "privacy":
                task = this::showPrivacyReport;
                break;
            case MenuDefs.CUSTOMIZE_ID:
                task = this::customizeMenu;
                break;
            default:
                return null;
        }
        boolean enabled = !item.needsContent || content;
        return new MenuAction(item.id, item.icon, item.label, enabled, task);
    }

    private boolean isNightActive() {
        return (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private boolean hasContentPage() {
        Tab tab = currentTab();
        return tab != null && tab.web != null && !UrlUtils.isInternal(tab.url)
                && !"v://source".equals(tab.url);
    }

    private boolean isDataPage(String url) {
        return url != null
                && (url.startsWith("v://offline") || url.startsWith("v://source"));
    }

    private void animateMenuPage(LinearLayout grid, List<View> dotViews,
                                 List<List<MenuAction>> pages, int pageIndex,
                                 android.app.Dialog dialog, int direction) {
        int width = Math.max(grid.getWidth(), dp(260));
        float out = direction >= 0 ? -width * 0.22f : width * 0.22f;
        grid.animate().cancel();
        grid.animate().translationX(out).alpha(0.2f)
                .setDuration(Motion.duration(this, Motion.FAST))
                .setInterpolator(Motion.exit())
                .withEndAction(() -> {
                    grid.setTranslationX(-out);
                    grid.setAlpha(0.2f);
                    renderMenuPage(grid, dotViews, pages.get(pageIndex), pageIndex, dialog);
                    grid.animate().translationX(0f).alpha(1f)
                            .setDuration(Motion.duration(BrowserActivity.this, Motion.OUT))
                            .setInterpolator(Motion.enter()).start();
                }).start();
    }

    private void renderMenuPage(LinearLayout grid, List<View> dotViews,
                                List<MenuAction> actions, int pageIndex,
                                final android.app.Dialog dialog) {
        grid.removeAllViews();
        LinearLayout row = null;
        for (int i = 0; i < actions.size(); i++) {
            if (i % MenuDefs.COLUMNS == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) {
                    rowParams.topMargin = dp(10);
                }
                grid.addView(row, rowParams);
            }
            row.addView(menuCell(dialog, actions.get(i)),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int i = 0; i < dotViews.size(); i++) {
            android.graphics.drawable.GradientDrawable bg =
                    new android.graphics.drawable.GradientDrawable();
            bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            bg.setColor(i == pageIndex ? color(R.color.on_surface) : color(R.color.outline_variant));
            dotViews.get(i).setBackground(bg);
        }
    }

    private View menuCell(final android.app.Dialog dialog, final MenuAction action) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        // Via 菜单：5 列 × 2 行，单格约 104dp 高，图标与文字整体居中
        cell.setGravity(Gravity.CENTER);
        cell.setMinimumHeight(dp(104));
        cell.setBackground(selectableBackground());
        cell.setPadding(dp(2), dp(10), dp(2), dp(10));
        ImageView image = new androidx.appcompat.widget.AppCompatImageView(this);
        image.setImageResource(action.icon);
        image.setColorFilter(color(R.color.on_surface));
        cell.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView label = new TextView(this);
        label.setText(action.label);
        label.setTextSize(12);
        boolean highlight = "night".equals(action.id) && isNightActive();
        label.setTextColor(highlight ? com.h.browser.ui.Ui.primary(this)
                : color(R.color.on_surface_variant));
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(10);
        cell.addView(label, labelParams);
        if (!action.enabled) {
            cell.setAlpha(0.38f);
        } else {
            cell.setOnClickListener(v -> {
                dialog.dismiss();
                action.task.run();
            });
        }
        return cell;
    }

    private void saveOffline() {
        final WebView web = currentWeb();
        if (web == null) {
            return;
        }
        web.evaluateJavascript(
                "(function(){try{return JSON.stringify(document.documentElement.outerHTML)}"
                        + "catch(e){return 'null'}})()",
                value -> {
                    String html = decodeJsString(value);
                    if (html == null) {
                        toast("保存失败");
                        return;
                    }
                    try {
                        File dir = new File(getFilesDir(), "offline");
                        if (!dir.exists() && !dir.mkdirs()) {
                            toast("保存失败");
                            return;
                        }
                        Tab tab = currentTab();
                        String name = tab == null || tab.title == null || tab.title.isEmpty()
                                ? "page" : tab.title.replaceAll("[\\\\/:*?\"<>|]", "_");
                        File file = new File(dir, name + "-" + System.currentTimeMillis() + ".html");
                        try (OutputStream out = new java.io.FileOutputStream(file)) {
                            out.write(html.getBytes(StandardCharsets.UTF_8));
                        }
                        toast("已保存离线页面");
                    } catch (Throwable t) {
                        toast("保存失败");
                    }
                });
    }

    /** 内页「离线页面」列表点击后按文件名打开，只接受保存目录下的纯文件名。 */
    public void openOffline(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")
                || name.contains("..")) {
            return;
        }
        File file = new File(new File(getFilesDir(), "offline"), name);
        if (file.isFile()) {
            openOfflineFile(file);
        }
    }

    /** 内页「离线页面」编辑态删除：只删保存目录下的单个文件。 */
    public void deleteOffline(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")
                || name.contains("..")) {
            return;
        }
        File file = new File(new File(getFilesDir(), "offline"), name);
        if (file.isFile() && file.delete()) {
            toast("已删除离线页面");
        }
    }

    private void openOfflineFile(File file) {        try {
            InputStream in = new java.io.FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            in.close();
            String html = new String(out.toByteArray(), StandardCharsets.UTF_8);
            Tab tab = newEmptyTab(false);
            if (tab == null) {
                return;
            }
            tab.url = "v://offline";
            tab.title = file.getName().replaceAll("\\.html?$", "").replaceAll("-\\d{10,}$", "");
            tab.web.loadDataWithBaseURL("v://offline", html, "text/html", "utf-8", null);
            updateAddress();
        } catch (Throwable t) {
            toast("打开失败");
        }
    }

    private void viewSource() {
        final WebView web = currentWeb();
        if (web == null) {
            return;
        }
        web.evaluateJavascript(
                "(function(){try{return JSON.stringify(document.documentElement.outerHTML)}"
                        + "catch(e){return 'null'}})()",
                value -> {
                    String html = decodeJsString(value);
                    if (html == null) {
                        toast("无法读取源码");
                        return;
                    }
                    String escaped = html.replace("&", "&amp;")
                            .replace("<", "&lt;").replace(">", "&gt;");
                    Tab tab = newEmptyTab(false);
                    if (tab == null) {
                        return;
                    }
                    tab.url = "v://source";
                    tab.title = "源码";
                    tab.web.loadDataWithBaseURL("v://source",
                            "<!doctype html><html><head><meta name=viewport "
                                    + "content='width=device-width,initial-scale=1'>"
                                    + "<style>body{margin:0;background:#111;color:#ddd}"
                                    + "pre{white-space:pre-wrap;word-break:break-all;padding:14px;"
                                    + "font:12px/1.6 ui-monospace,monospace}</style></head><body><pre>"
                                    + escaped + "</pre></body></html>",
                            "text/html", "utf-8", null);
                });
    }

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars());
            applySystemBars();
        }
        if (bottomBar != null) {
            updateBarMode();
        }
        toast(fullscreen ? "全屏 已开启，返回键退出" : "全屏 已关闭");
    }

    /** 网页视频正在全屏播放时，customView 才会被挂上。 */
    private boolean hasVideoFullscreen() {
        return customView != null;
    }

    private boolean pipSupported() {
        return Build.VERSION.SDK_INT >= 26
                && getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
    }

    /** 菜单里的「画中画」：没有全屏视频时给出提示，避免点了没反应。 */
    private void togglePip() {
        if (!hasVideoFullscreen()) {
            toast("请先播放全屏视频");
            return;
        }
        if (!pipSupported()) {
            toast("当前系统不支持画中画");
            return;
        }
        try {
            pipPending = true;
            enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(new android.util.Rational(16, 9))
                    .build());
        } catch (Throwable t) {
            pipPending = false;
            toast("无法进入画中画");
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (hasVideoFullscreen() && pipSupported()
                && !isInPictureInPictureMode()) {
            try {
                pipPending = true;
                enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder()
                        .setAspectRatio(new android.util.Rational(16, 9))
                        .build());
            } catch (Throwable ignored) {
                pipPending = false;
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration config) {
        super.onPictureInPictureModeChanged(inPip, config);
        if (menuDialog != null) {
            menuDialog.dismiss();
            menuDialog = null;
        }
        if (inPip) {
            if (bottomBar != null) {
                bottomBar.setVisibility(View.GONE);
            }
            if (homeBar != null) {
                homeBar.setVisibility(View.GONE);
            }
            if (barShadow != null) {
                barShadow.setVisibility(View.GONE);
            }
        } else {
            pipPending = false;
            WebView web = currentWeb();
            if (web != null) {
                web.onResume();
            }
            updateBarMode();
            updateUi();
        }
    }

    private void toggleImages() {
        boolean block = !Prefs.get().getBoolean("block_images", false);
        Prefs.get().edit().putBoolean("block_images", block).apply();
        for (Tab tab : tabs) {
            if (tab.web != null) {
                tab.web.getSettings().setBlockNetworkImage(block);
                tab.web.reload();
            }
        }
        toast(block ? "已切换无图模式" : "已切换有图模式");
    }

    private static final String DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36 H/0.1";

    private void siteSettingsDialog() {
        Tab tab = currentTab();
        final String url = tab == null ? null : tab.url;
        if (url == null || UrlUtils.isInternal(url) || UrlUtils.host(url).isEmpty()) {
            toast("当前页面不支持网站设定");
            return;
        }
        final String host = UrlUtils.host(url);
        final WebView web = tab.web;
        final boolean[] changed = {false};
        final GlassSheet dialog = newSheet();
        LinearLayout list = listOf(dialog);
        sheetTitle(list, host, "网站设定 · 仅对当前网站生效");
        sheetToggle(list, R.drawable.ic_source, "JavaScript", "关闭后本页脚本不再执行",
                Prefs.get().getBoolean("site_js_" + host, true), checked -> {
                    Prefs.get().edit().putBoolean("site_js_" + host, checked).apply();
                    applySiteSettings(web, url);
                    changed[0] = true;
                });
        sheetToggle(list, R.drawable.ic_image, "加载图片", "关闭后本页不下载图片",
                Prefs.get().getBoolean("site_img_" + host,
                        !Prefs.get().getBoolean("block_images", false)), checked -> {
                    Prefs.get().edit().putBoolean("site_img_" + host, checked).apply();
                    applySiteSettings(web, url);
                    changed[0] = true;
                });
        sheetToggle(list, R.drawable.ic_desktop, "桌面版网页", "以电脑浏览器标识请求本页",
                Prefs.get().getBoolean("site_ua_" + host, false), checked -> {
                    Prefs.get().edit().putBoolean("site_ua_" + host, checked).apply();
                    applySiteSettings(web, url);
                    changed[0] = true;
                });
        final boolean fingerprintExempt = com.h.browser.privacy.PrivacyPrefs
                .fingerprintExemptions().contains(host);
        sheetToggle(list, R.drawable.ic_shield_check, "指纹保护",
                fingerprintExempt ? "本站已豁免，不注入噪声" : "跟随全局指纹保护设置",
                !fingerprintExempt, checked -> {
                    java.util.Set<String> hosts = new java.util.HashSet<>(
                            com.h.browser.privacy.PrivacyPrefs.fingerprintExemptions());
                    if (checked) {
                        hosts.remove(host);
                    } else {
                        hosts.add(host);
                    }
                    com.h.browser.privacy.PrivacyPrefs.setFingerprintExemptions(hosts);
                    if (web != null) {
                        Injection.install(web, this);
                    }
                    changed[0] = true;
                });
        sheetToggle(list, R.drawable.ic_block, "广告拦截", "关闭后本站不再过滤广告与跟踪器",
                Prefs.get().getBoolean("site_ad_" + host, true), checked -> {
                    Prefs.get().edit().putBoolean("site_ad_" + host, checked).apply();
                    changed[0] = true;
                });
        sheetToggle(list, R.drawable.ic_shield_check, "清理跟踪参数",
                "关闭后本站链接保留 utm 等跟踪参数",
                !"false".equals(Prefs.get().getString("site_strip_" + host, null)), checked -> {
                    android.content.SharedPreferences.Editor editor = Prefs.get().edit();
                    if (checked) {
                        editor.remove("site_strip_" + host);
                    } else {
                        editor.putString("site_strip_" + host, "false");
                    }
                    editor.apply();
                });
        sheetToggle(list, R.drawable.ic_lock, "仅 HTTPS",
                "关闭后本站允许以 HTTP 访问",
                !"true".equals(Prefs.get().getString("site_http_" + host, null)), checked -> {
                    android.content.SharedPreferences.Editor editor = Prefs.get().edit();
                    if (checked) {
                        editor.remove("site_http_" + host);
                    } else {
                        editor.putString("site_http_" + host, "true");
                    }
                    editor.apply();
                });
        sheetNote(list, permissionSummary(host));
        sheetButtonRow(list, "重置本站权限", color(R.color.primary), () -> {
            PermissionStore.clearHost(this, host);
            toast("已重置本站权限");
        });
        sheetButtonRow(list, "重置网站设定", color(R.color.primary), () -> {
            Prefs.get().edit()
                    .remove("site_js_" + host).remove("site_img_" + host)
                    .remove("site_ua_" + host).remove("site_ad_" + host)
                    .remove("site_strip_" + host).remove("site_http_" + host).apply();
            applySiteSettings(web, url);
            if (web != null) {
                web.reload();
            }
            dialog.dismiss();
            toast("已重置网站设定");
        });
        sheetButtonRow(list, "清除本站数据（Cookie/存储）", color(R.color.error),
                () -> clearSiteData(host, web));
        dialog.setOnDismissListener(d -> {
            if (changed[0] && web != null) {
                web.reload();
            }
        });
        dialog.show();
    }

    private String permissionSummary(String host) {
        String[] types = {"geolocation", "camera", "microphone"};
        String[] names = {"位置", "相机", "麦克风"};
        StringBuilder sb = new StringBuilder("本站权限：");
        for (int i = 0; i < types.length; i++) {
            int mode = PermissionStore.mode(this, types[i], host);
            String value = mode == PermissionStore.ALLOW ? "允许"
                    : mode == PermissionStore.DENY ? "拒绝" : "询问";
            if (i > 0) {
                sb.append(" · ");
            }
            sb.append(names[i]).append(' ').append(value);
        }
        return sb.toString();
    }

    private void clearSiteData(String host, WebView web) {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String scheme : new String[]{"https", "http"}) {
                String base = scheme + "://" + host;
                String cookie = cm.getCookie(base);
                if (cookie == null) {
                    continue;
                }
                for (String pair : cookie.split(";")) {
                    String name = pair.split("=", 2)[0].trim();
                    if (!name.isEmpty()) {
                        cm.setCookie(base, name + "=; Max-Age=0; Path=/");
                    }
                }
            }
            cm.flush();
        } catch (Throwable ignored) {
        }
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                android.webkit.WebStorage storage = android.webkit.WebStorage.getInstance();
                storage.deleteOrigin("https://" + host);
                storage.deleteOrigin("http://" + host);
            } catch (Throwable ignored) {
            }
        }
        if (web != null) {
            web.reload();
        }
        toast("已清除 " + host + " 的 Cookie 与站点存储");
    }

    private boolean siteAdAllowed(String url) {
        String host = UrlUtils.host(url);
        return host.isEmpty() || Prefs.get().getBoolean("site_ad_" + host, true);
    }

    /**
     * 主页由 CSS 控制字号、背景透明；从内容页返回主页（历史恢复）时也要恢复这两项，
     * 否则会带着「网页字号」放大和白色底。
     */
    private void applyPageTextZoom(WebView view, String url) {
        if (view == null) {
            return;
        }
        boolean webHome = Prefs.homeWebView() && UrlUtils.isHome(url);
        view.getSettings().setTextZoom(webHome ? 100 : Prefs.fontZoom());
        if (webHome) {
            view.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        } else if (UrlUtils.isInternal(url)) {
            view.setBackgroundColor(color(R.color.surface));
            view.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        }
    }

    private void applySiteSettings(WebView web, String url) {
        if (web == null || url == null || UrlUtils.isInternal(url)) {
            return;
        }
        String host = UrlUtils.host(url);
        if (host.isEmpty()) {
            return;
        }
        android.webkit.WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(Prefs.get().getBoolean("site_js_" + host, true));
        boolean images = Prefs.get().getBoolean("site_img_" + host,
                !Prefs.get().getBoolean("block_images", false));
        settings.setBlockNetworkImage(!images);
        if (Prefs.get().getBoolean("site_ua_" + host, false)) {
            settings.setUserAgentString(DESKTOP_UA);
        } else {
            int uaMode = Prefs.uaMode();
            if (uaMode == 1) {
                settings.setUserAgentString(DESKTOP_UA);
            } else if (uaMode == 2 && !Prefs.customUa().isEmpty()) {
                settings.setUserAgentString(Prefs.customUa());
            } else {
                settings.setUserAgentString(null);
            }
        }
    }

    private void uaDialog() {
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetChoice(list, sheet, "浏览器标识",
                new String[]{"Android（默认）", "桌面版", "自定义"}, Prefs.uaMode(), which -> {
                    Prefs.setUaMode(which);
                    if (which == 2) {
                        final EditText input = new EditText(this);
                        input.setText(Prefs.customUa());
                        input.setSingleLine(false);
                        int pad = dp(20);
                        LinearLayout wrapper = new LinearLayout(this);
                        wrapper.setPadding(pad, dp(8), pad, 0);
                        wrapper.addView(input);
                        new MaterialAlertDialogBuilder(this).setTitle("自定义 UA")
                                .setView(wrapper)
                                .setPositiveButton("保存", (d2, w2) -> {
                                    Prefs.setCustomUa(input.getText().toString().trim());
                                    applyUserAgent();
                                    toast("已更新浏览器标识");
                                })
                                .setNegativeButton("取消", null).show();
                    } else {
                        applyUserAgent();
                        toast("已更新浏览器标识");
                    }
                });
        sheet.show();
    }

    private void applyUserAgent() {
        int mode = Prefs.uaMode();
        String ua = mode == 1
                ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/122.0 Safari/537.36 H/0.3"
                : mode == 2 && !Prefs.customUa().isEmpty() ? Prefs.customUa() : null;
        for (Tab tab : tabs) {
            if (tab.web != null) {
                tab.web.getSettings().setUserAgentString(ua);
                tab.web.reload();
            }
        }
    }

    private void showSiteInfo() {
        Tab tab = currentTab();
        if (tab == null) {
            return;
        }
        String url = tab.url;
        boolean secure = url != null && url.startsWith("https://");
        String host;
        try {
            host = Uri.parse(url).getHost();
        } catch (Throwable t) {
            host = url;
        }
        String display = host == null || host.isEmpty() ? String.valueOf(url) : host;
        final GlassSheet dialog = newSheet();
        LinearLayout list = listOf(dialog);
        sheetTitle(list, display, "网站信息");
        sheetNote(list, "连接" + (secure ? "安全（HTTPS）" : "不安全（HTTP）")
                + (tab.incognito ? "\n无痕标签页：不记录历史与隐私统计" : "")
                + (url == null || url.isEmpty() ? "" : "\n" + url));
        if (!UrlUtils.isInternal(url)) {
            sheetButtonRow(list, "网站设定", color(R.color.primary), () -> {
                dialog.dismiss();
                siteSettingsDialog();
            });
            sheetButtonRow(list, "网络日志", color(R.color.primary), () -> {
                dialog.dismiss();
                showNetLog();
            });
        }
        dialog.show();
    }

    private void showNetLog() {
        StringBuilder sb = new StringBuilder();
        sb.append("已拦截 ").append(AdBlock.blockedCount()).append(" 次请求\n")
                .append("规则 ").append(AdBlock.ruleCount()).append(" 条\n")
                .append(AdBlock.statsSummary()).append('\n');
        List<String> recent = AdBlock.recentBlocks();
        if (!recent.isEmpty()) {
            sb.append("\n最近拦截：\n");
            int limit = Math.min(recent.size(), 8);
            for (int i = 0; i < limit; i++) {
                sb.append("· ").append(recent.get(i)).append('\n');
            }
        }
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetTitle(list, "网络日志", null);
        sheetNote(list, sb.toString().trim());
        sheetButtonRow(list, "查看全部", color(R.color.primary), () -> {
            sheet.dismiss();
            openUrl("v://log", false);
        });
        sheetButtonRow(list, "清空", color(R.color.on_surface), () -> {
            sheet.dismiss();
            AdBlock.clearLog();
            toast("已清空拦截日志");
        });
        sheetButtonRow(list, "关闭", color(R.color.on_surface_variant), sheet::dismiss);
        sheet.show();
    }

    private void showPrivacyReport() {
        final GlassSheet dialog = newSheet();
        LinearLayout list = listOf(dialog);
        sheetTitle(list, "隐私报告",
                "今日拦截 " + PrivacyStats.blockedToday()
                        + " · 指纹读取 " + PrivacyStats.fingerprintsToday()
                        + " · 清参 " + PrivacyStats.strippedToday());
        StringBuilder stats = new StringBuilder();
        stats.append("广告与跟踪器：今日 ").append(PrivacyStats.blockedToday())
                .append(" 次，累计 ").append(PrivacyStats.blockedTotal()).append(" 次（")
                .append(AdBlock.statsSummary()).append("）\n")
                .append("指纹读取：今日 ").append(PrivacyStats.fingerprintsToday())
                .append(" 次，累计 ").append(PrivacyStats.fingerprintsTotal()).append(" 次\n")
                .append("清理跟踪参数：今日 ").append(PrivacyStats.strippedToday())
                .append(" 次，累计 ").append(PrivacyStats.strippedTotal()).append(" 次\n")
                .append("权限询问：今日 ").append(PrivacyStats.permissionsToday()).append(" 次");
        org.json.JSONArray frequent = PrivacyStats.frequentPermissions(3);
        if (frequent.length() > 0) {
            stats.append("\n\n近 24 小时频繁请求敏感权限的站点：");
            for (int i = 0; i < frequent.length(); i++) {
                org.json.JSONObject event = frequent.optJSONObject(i);
                if (event == null) {
                    continue;
                }
                String kind = event.optString("kind", "");
                String name = "geolocation".equals(kind) ? "位置"
                        : kind.startsWith("camera") && kind.contains("microphone") ? "相机+麦克风"
                        : "camera".equals(kind) ? "相机"
                        : "microphone".equals(kind) ? "麦克风" : kind;
                stats.append("\n· ").append(event.optString("host", ""))
                        .append("（").append(name).append(" ×")
                        .append(event.optInt("count", 0)).append("）");
            }
        }
        sheetNote(list, stats.toString());
        sheetToggle(list, R.drawable.ic_shield_check, "不跟踪（DNT / GPC）",
                "请求头与页面均发送隐私信号", PrivacyPrefs.dnt(), checked -> {
                    PrivacyPrefs.setDnt(checked);
                    refreshPrivacyInjection();
                });
        sheetToggle(list, R.drawable.ic_visibility_off, "WebRTC 防泄露",
                "阻止网页利用 WebRTC 探测真实 IP", PrivacyPrefs.blockWebRtc(), checked -> {
                    PrivacyPrefs.setBlockWebRtc(checked);
                    refreshPrivacyInjection();
                });
        sheetToggle(list, R.drawable.ic_lock, "仅 HTTPS",
                "HTTP 页面自动升级；失败可手动继续", PrivacyPrefs.httpsOnly(),
                PrivacyPrefs::setHttpsOnly);
        sheetToggle(list, R.drawable.ic_block, "阻止第三方 Cookie",
                "关闭可提高兼容性；默认允许", PrivacyPrefs.blockThirdPartyCookies(), checked -> {
                    PrivacyPrefs.setBlockThirdPartyCookies(checked);
                    for (Tab tab : tabs) {
                        if (tab.web != null) {
                            CookieManager.getInstance().setAcceptThirdPartyCookies(
                                    tab.web, !checked);
                        }
                    }
                });
        sheetToggle(list, R.drawable.ic_tune, "清理跟踪参数",
                "剥离 utm、fbclid 等参数，保留登录回调", PrivacyPrefs.stripTracking(),
                PrivacyPrefs::setStripTracking);
        sheetToggle(list, R.drawable.ic_shield_check, "指纹保护",
                "Canvas / WebGL 微噪声，站点可单独豁免", PrivacyPrefs.fingerprintMaster(),
                checked -> {
                    Prefs.get().edit().putBoolean("privacy_fp", checked).apply();
                    refreshPrivacyInjection();
                });
        sheetNote(list, privateDnsSummary());
        sheetButtonRow(list, "清空隐私统计", color(R.color.primary), () -> {
            PrivacyStats.reset();
            dialog.dismiss();
            toast("已清空隐私统计");
        });
        sheetButtonRow(list, "反跟踪订阅与规则", color(R.color.primary), () -> {
            dialog.dismiss();
            openUrl("v://log", false);
        });
        dialog.show();
    }

    private void refreshPrivacyInjection() {
        for (Tab tab : tabs) {
            if (tab.web != null) {
                Injection.install(tab.web, this);
            }
        }
        WebView web = currentWeb();
        if (web != null) {
            web.reload();
        }
    }

    private String privateDnsSummary() {
        if (Build.VERSION.SDK_INT < 28) {
            return "系统 Private DNS：当前系统版本不支持";
        }
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.LinkProperties lp = cm == null || cm.getActiveNetwork() == null
                    ? null : cm.getLinkProperties(cm.getActiveNetwork());
            if (lp == null) {
                return "系统 Private DNS：无活动网络";
            }
            String name = lp.getPrivateDnsServerName();
            return "系统 Private DNS：" + (lp.isPrivateDnsActive()
                    ? (name == null ? "已启用（自动）" : "已启用 · " + name)
                    : "未启用（跟随系统设置）");
        } catch (Throwable t) {
            return "系统 Private DNS：无法读取";
        }
    }

    private void addShortcut() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                android.content.pm.ShortcutManager manager =
                        (android.content.pm.ShortcutManager) getSystemService(SHORTCUT_SERVICE);
                if (manager == null) {
                    return;
                }
                android.content.pm.ShortcutInfo info =
                        new android.content.pm.ShortcutInfo.Builder(this, "h-home")
                                .setShortLabel("氢")
                                .setIcon(android.graphics.drawable.Icon.createWithResource(
                                        this, R.drawable.ic_launcher_foreground))
                                .setIntent(new Intent(this, BrowserActivity.class)
                                        .setAction(Intent.ACTION_MAIN))
                                .build();
                boolean ok = manager.requestPinShortcut(info, null);
                toast(ok ? "已添加到桌面" : "当前启动器不支持固定快捷方式");
            } else {
                Intent shortcut = new Intent("com.android.launcher.action.INSTALL_SHORTCUT");
                shortcut.putExtra(Intent.EXTRA_SHORTCUT_INTENT,
                        new Intent(this, BrowserActivity.class));
                shortcut.putExtra(Intent.EXTRA_SHORTCUT_NAME, "氢");
                shortcut.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                        Intent.ShortcutIconResource.fromContext(this,
                                R.drawable.ic_launcher_foreground));
                sendBroadcast(shortcut);
                toast("已发送到桌面");
            }
        } catch (Throwable t) {
            toast("添加失败");
        }
    }

    private void toolboxDialog() {
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetTitle(list, "工具箱", null);
        String[] labels = {"阅读模式", "朗读网页", "翻译选区", "资源嗅探",
                "下载管理", "扫描二维码", "密码库", "AI 助手"};
        int[] icons = {R.drawable.ic_reader, R.drawable.ic_tts, R.drawable.ic_translate,
                R.drawable.ic_wave_square, R.drawable.ic_download, R.drawable.ic_scan,
                R.drawable.ic_lock, R.drawable.ic_ai};
        Runnable[] actions = {this::openReader, this::readAloud, this::translateSelection,
                () -> startActivity(new Intent(this, MediaListActivity.class)),
                this::openDownloads, this::startScan, this::fillPassword, this::askAi};
        for (int i = 0; i < labels.length; i++) {
            item(list, sheet, icons[i], labels[i], actions[i]);
        }
        sheet.show();
    }

    private void orientationDialog() {
        int selected = Math.max(0,
                java.util.Arrays.asList("跟随系统", "自动", "竖屏", "横屏")
                        .indexOf(Prefs.orientationLabel()));
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetChoice(list, sheet, "屏幕方向",
                new String[]{"跟随系统", "自动", "竖屏", "横屏"}, selected, which -> {
                    int value;
                    switch (which) {
                        case 1:
                            value = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR;
                            break;
                        case 2:
                            value = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
                            break;
                        case 3:
                            value = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
                            break;
                        default:
                            value = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
                            break;
                    }
                    Prefs.setOrientation(value);
                    setRequestedOrientation(value);
                });
        sheet.show();
    }

    private void toggleAdBlock() {
        boolean enable = !Prefs.adblockEnabled();
        Prefs.setAdblockEnabled(enable);
        AdBlock.init(this);
        WebView web = currentWeb();
        if (web != null) {
            web.reload();
        }
        toast(enable ? "广告拦截已开启" : "广告拦截已关闭");
    }

    private String adPickScript() {
        if (adPickJs == null) {
            try (java.io.InputStream in = getAssets().open("adpick.js")) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                adPickJs = out.toString("UTF-8");
            } catch (Throwable t) {
                adPickJs = "";
            }
        }
        return adPickJs;
    }

    private void markAd() {
        WebView web = currentWeb();
        if (web == null) {
            return;
        }
        pickerActive = true;
        web.postDelayed(() -> pickerActive = false, 16000);
        web.evaluateJavascript(adPickScript() + "(function(){if(window.__hAdPick)return;window.__hAdPick=1;"
                        + "var bar=document.createElement('div');"
                        + "bar.textContent='点击要隐藏的广告元素，点此提示条退出';"
                        + "bar.style.cssText='position:fixed;left:12px;right:12px;"
                        + "top:calc(env(safe-area-inset-top,0px) + 12px);z-index:2147483647;"
                        + "padding:12px 14px;border-radius:14px;text-align:center;"
                        + "font:14px -apple-system,sans-serif;color:#fff;background:rgba(20,24,26,.92);"
                        + "box-shadow:0 6px 24px rgba(0,0,0,.35)';"
                        + "document.documentElement.appendChild(bar);"
                        + "function done(){window.__hAdPick=0;"
                        + "if(bar.parentNode)bar.parentNode.removeChild(bar);"
                        + "document.removeEventListener('click',pick,true);}"
                        + "function pick(e){"
                        + "if(e.target===bar||bar.contains(e.target)){e.preventDefault();"
                        + "e.stopPropagation();done();return;}"
                        + "e.preventDefault();e.stopPropagation();var el=e.target;"
                        + "if(!el||el.nodeType!==1)return;var s=window.__hAdSel?window.__hAdSel(el):'';"
                        + "try{el.style.setProperty('display','none','important');}catch(x){}"
                        + "try{HNative.saveAdRule(location.hostname,s);}catch(x){}done();}"
                        + "document.addEventListener('click',pick,true);setTimeout(done,15000);})()",
                null);
        toast("标记模式：点选广告元素，点击顶部提示条退出");
    }

    public void saveAdRule(String host, String selector) {
        if (!pickerActive) {
            return;
        }
        Tab tab = currentTab();
        if (tab == null || tab.web == null) {
            return;
        }
        String currentHost = UrlUtils.host(tab.url);
        if (currentHost.isEmpty() || host == null
                || !currentHost.equalsIgnoreCase(host.trim())) {
            return;
        }
        pickerActive = false;
        final WebView web = tab.web;
        final String url = tab.url;
        new Thread(() -> {
            boolean ok = AdBlock.saveUserRule(BrowserActivity.this, currentHost, selector);
            runOnUiThread(() -> {
                if (!ok) {
                    toast("规则无效或已达 500 条上限");
                    return;
                }
                toast("已保存广告规则");
                if (web != null && url != null) {
                    web.evaluateJavascript(AdBlock.injectScript(url), null);
                }
            });
        }, "adblock-save-rule").start();
    }

    private void reportSite() {
        Tab tab = currentTab();
        String url = tab == null ? "" : tab.url;
        String report = "https://github.com/zejiahuang/H-browser/issues/new?title="
                + Uri.encode("网站问题：" + url)
                + "&body=" + Uri.encode(url);
        openUrl(report, false);
    }

    private void customizeMenu() {
        MenuDefs.showEditor(this, () -> toast("菜单已更新"));
    }

    private void toggleNightMode() {
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Prefs.get().edit().putInt("theme_mode", night ? 1 : 2).apply();
        // 先预涂目标底色并淡出，AppCompat 重建后的首帧就是最终配色
        ThemeSwap.prepare(this, !night);
        // 不能对 decor 做淡出再重建：重建后窗口会沿用旧帧，屏幕停留在上一套配色。
        // 预涂目标底色后直接切换，AppCompat 重建的首帧即为新配色。
        AppCompatDelegate.setDefaultNightMode(night
                ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
    }

    private void toggleDesktopMode() {
        boolean desktop = Prefs.uaMode() != 1;
        Prefs.setUaMode(desktop ? 1 : 0);
        WebView web = currentWeb();
        if (web != null) {
            if (desktop) {
                web.getSettings().setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                        + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36 H/0.1");
            } else {
                web.getSettings().setUserAgentString(null);
            }
            web.reload();
        }
        toast(desktop ? "已切换电脑版" : "已切换移动版");
    }

    private GlassSheet newSheet() {
        View anchorBar = homeBar != null && homeBar.getVisibility() == View.VISIBLE
                ? homeBar : bottomBar;
        int barHeight = anchorBar == null || anchorBar.getHeight() <= 0
                ? dp(56) : anchorBar.getHeight();
        int barMargin = Glass.floatingToolbar() ? dp(Glass.toolbarMargin()) : 0;
        return new GlassSheet(this).setBottomInset(barHeight + barMargin);
    }

    private LinearLayout listOf(GlassSheet dialog) {
        return dialog.content();
    }

    private void item(LinearLayout parent, final GlassSheet dialog, int icon,
                      String text, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.setBackground(selectableBackground());
        ImageView image = new androidx.appcompat.widget.AppCompatImageView(this);
        image.setImageResource(icon);
        row.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(16);
        label.setTextColor(color(R.color.on_surface));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(16));
        row.addView(label, labelParams);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            action.run();
        });
        parent.addView(row);
    }

    private TextView sheetTitle(LinearLayout list, String title, String subtitle) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(18), dp(16), dp(18), dp(8));
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextSize(18);
        name.setTextColor(color(R.color.on_surface));
        head.addView(name);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(this);
            sub.setText(subtitle);
            sub.setTextSize(13);
            sub.setTextColor(color(R.color.on_surface_variant));
            sub.setPadding(0, dp(6), 0, 0);
            head.addView(sub);
        }
        list.addView(head);
        return name;
    }

    private void sheetToggle(LinearLayout list, int icon, String text, String subtitle,
                             boolean checked, java.util.function.Consumer<Boolean> change) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(18), dp(6), dp(18), dp(6));
        row.setBackground(selectableBackground());
        ImageView image = new androidx.appcompat.widget.AppCompatImageView(this);
        image.setImageResource(icon);
        row.addView(image, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textsParams.setMarginStart(dp(16));
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(16);
        label.setTextColor(color(R.color.on_surface));
        texts.addView(label);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(this);
            sub.setText(subtitle);
            sub.setTextSize(12);
            sub.setTextColor(color(R.color.on_surface_variant));
            sub.setPadding(0, dp(2), 0, 0);
            texts.addView(sub);
        }
        row.addView(texts, textsParams);
        android.widget.Switch toggle = new android.widget.Switch(this);
        toggle.setChecked(checked);
        toggle.setClickable(false);
        toggle.setFocusable(false);
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> {
            toggle.setChecked(!toggle.isChecked());
            change.accept(toggle.isChecked());
        });
        list.addView(row);
    }

    private void sheetButtonRow(LinearLayout list, String text, int textColor, Runnable action) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(15);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(48));
        button.setTextColor(textColor);
        button.setBackground(selectableBackground());
        button.setPadding(dp(16), dp(12), dp(16), dp(12));
        button.setOnClickListener(v -> action.run());
        list.addView(button, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void sheetNote(LinearLayout list, String text) {
        TextView note = new TextView(this);
        note.setText(text);
        note.setTextSize(13);
        note.setTextColor(color(R.color.on_surface_variant));
        note.setLineSpacing(0, 1.3f);
        note.setPadding(dp(18), dp(10), dp(18), dp(6));
        list.addView(note, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void sheetRow(LinearLayout list, final GlassSheet dialog, String text,
                          int textColor, Runnable action) {
        TextView row = new TextView(this);
        row.setText(text);
        row.setTextSize(16);
        row.setTextColor(textColor);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinHeight(dp(52));
        row.setPadding(dp(18), dp(12), dp(18), dp(12));
        row.setBackground(selectableBackground());
        row.setOnClickListener(v -> {
            dialog.dismiss();
            action.run();
        });
        list.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void sheetChoice(LinearLayout list, final GlassSheet dialog, String title,
                             String[] options, int selected,
                             java.util.function.IntConsumer change) {
        sheetTitle(list, title, null);
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(52));
            row.setPadding(dp(18), dp(10), dp(18), dp(10));
            row.setBackground(selectableBackground());
            TextView label = new TextView(this);
            label.setText(options[i]);
            label.setTextSize(16);
            label.setTextColor(color(index == selected ? R.color.primary : R.color.on_surface));
            row.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView check = new TextView(this);
            check.setText("✓");
            check.setTextSize(16);
            check.setTextColor(color(R.color.primary));
            check.setVisibility(index == selected ? View.VISIBLE : View.INVISIBLE);
            row.addView(check);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                change.accept(index);
            });
            list.addView(row);
        }
    }

    private void showTabs() {
        if (barHidden) {
            barHidden = false;
            updateBottomBarLift();
        }
        prepareThumbs();
        final GlassSheet dialog = newSheet();
        List<TabPanel.Entry> entries = new ArrayList<>();
        for (int i = 0; i < tabs.size(); i++) {
            Tab tab = tabs.get(i);
            entries.add(new TabPanel.Entry(i, tab.title, tab.url, tab.incognito, i == current,
                    tab.thumb));
        }
        List<TabPanel.Closed> closed = new ArrayList<>();
        for (ClosedTab item : CLOSED) {
            closed.add(new TabPanel.Closed(item.title, item.url));
        }
        TabPanel.show(dialog, entries, closed, Prefs.tabsGrid(), new TabPanel.Callbacks() {
            @Override
            public void onSelect(int index) {
                Haptics.tap(dialog.sheetView());
                selectTab(index);
                dialog.dismiss();
            }

            @Override
            public void onClose(int index) {
                closeTab(index, true, true);
                dialog.dismiss();
            }

            @Override
            public void onLongPress(int index) {
                tabMenu(dialog, index);
            }

            @Override
            public void onNewTab() {
                newTab(Prefs.homepage(), false);
                dialog.dismiss();
            }

            @Override
            public void onRestore(int closedIndex) {
                dialog.dismiss();
                restoreClosed(closedIndex);
            }
        });
    }

    /** 长按标签：复制网址 / 置顶 / 关闭其他。 */
    private void tabMenu(GlassSheet parent, final int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        parent.dismiss();
        Haptics.longPress(root);
        final Tab tab = tabs.get(index);
        final String url = tab.url == null ? "" : tab.url;
        GlassSheet sheet = newSheet();
        LinearLayout list = sheet.content();
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        TextView title = new TextView(this);
        title.setText(tab.title == null || tab.title.isEmpty() ? url : tab.title);
        title.setTextSize(14);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextColor(color(R.color.on_surface_variant));
        title.setPadding(dp(14), dp(10), dp(14), dp(10));
        list.addView(title);
        item(list, sheet, R.drawable.ic_share, "复制网址", () -> copy(url));
        item(list, sheet, R.drawable.ic_star, "置顶标签", () -> pinTab(index));
        item(list, sheet, R.drawable.ic_close, "关闭其他标签", () -> closeOtherTabs(index));
        sheet.setPaneTitle("标签操作");
        sheet.show();
    }

    private boolean showLinkMenu(final WebView web) {
        WebView.HitTestResult result = web.getHitTestResult();
        if (result == null) {
            return false;
        }
        int type = result.getType();
        String extra = result.getExtra();
        if (extra == null) {
            return false;
        }
        String link = null;
        String image = null;
        if (type == WebView.HitTestResult.SRC_ANCHOR_TYPE
                || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                || type == WebView.HitTestResult.IMAGE_ANCHOR_TYPE) {
            link = extra;
        } else if (type == WebView.HitTestResult.IMAGE_TYPE) {
            image = extra;
        }
        if (link == null && image == null) {
            return false;
        }
        final String flink = link;
        final String fimage = image;
        Tab tab = currentTab();
        String host = tab == null ? "" : UrlUtils.host(tab.url);
        float scale = web.getScale();
        if (!(scale > 0.05f)) {
            scale = 1f;
        }
        final float x = web instanceof ScrollWebView ? ((ScrollWebView) web).getTouchX() / scale : -1f;
        final float y = web instanceof ScrollWebView ? ((ScrollWebView) web).getTouchY() / scale : -1f;
        if (host.isEmpty() || UrlUtils.isInternal(tab.url) || x < 0f) {
            showLinkSheet(flink, fimage);
            return true;
        }
        final String fhost = host;
        String probe = "(function(){try{var t=" + JSONObject.quote(link == null ? "" : link)
                + ",s=" + JSONObject.quote(image == null ? "" : image) + ",el=null;"
                + "if(t){var as=document.querySelectorAll('a');for(var i=0;i<as.length;i++){"
                + "if(as[i].href===t){el=as[i];break;}}}"
                + "if(!el&&s){var im=document.querySelectorAll('img');for(var j=0;j<im.length;j++){"
                + "if(im[j].src===s){el=im[j];break;}}}"
                + (x >= 0f ? "if(!el){el=document.elementFromPoint(" + x + "," + y + ");}" : "")
                + "return el&&window.__hAdSel?window.__hAdSel(el):'';"
                + "}catch(e){return '';}})()";
        web.evaluateJavascript(probe, value ->
                showLinkSheet(flink, fimage, fhost, jsonUnquote(value)));
        return true;
    }

    public void showLinkSheet(final String link, final String image) {
        showLinkSheet(link, image, null, null);
    }

    /** 页面内长按（contextmenu）回调：附带元素选择器，可一键标记为本页广告规则。 */
    public void showLinkSheetFromPage(String link, String image, String selector) {
        Tab tab = currentTab();
        if (tab == null || tab.web == null || UrlUtils.isInternal(tab.url)) {
            return;
        }
        showLinkSheet(link, image, UrlUtils.host(tab.url), selector);
    }

    private void showLinkSheet(final String link, final String image,
                               final String adHost, final String selector) {
        if ((link == null || link.isEmpty()) && (image == null || image.isEmpty())) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastLinkSheetAt < 400) {
            return;
        }
        lastLinkSheetAt = now;
        final String target = link != null && !link.isEmpty() ? link : image;
        final GlassSheet dialog = newSheet();
        LinearLayout list = listOf(dialog);
        if (link != null && !link.isEmpty()) {
            item(list, dialog, R.drawable.ic_forward, "打开链接", () -> openUrl(link, false));
            item(list, dialog, R.drawable.ic_add, "在新标签打开", () -> openUrl(link, true));
        }
        item(list, dialog, R.drawable.ic_share, "复制链接", () -> copy(target));
        item(list, dialog, R.drawable.ic_download, "下载", () -> Downloader.enqueue(this, target,
                currentWeb() == null ? null : currentWeb().getSettings().getUserAgentString(), null, null));
        item(list, dialog, R.drawable.ic_share, "分享", () -> share(target));
        if (image != null && !image.isEmpty()) {
            item(list, dialog, R.drawable.ic_search, "以图搜图", () -> {
                try {
                    openUrl("https://lens.google.com/uploadbyurl?url="
                            + URLEncoder.encode(image, "UTF-8"), true);
                } catch (Throwable t) {
                    toast("无法打开图片搜索");
                }
            });
            item(list, dialog, R.drawable.ic_download, "保存图片", () -> Downloader.enqueue(this, image,
                    null, null, null));
        }
        if (adHost != null && !adHost.isEmpty() && selector != null
                && !selector.isEmpty() && selector.length() <= 240) {
            item(list, dialog, R.drawable.ic_block, "标记为广告（本站）", () -> {
                final WebView web = currentWeb();
                final String url = currentTab() == null ? null : currentTab().url;
                new Thread(() -> {
                    boolean ok = AdBlock.saveUserRule(this, adHost, selector);
                    runOnUiThread(() -> {
                        if (!ok) {
                            toast("规则无效或已达 500 条上限");
                            return;
                        }
                        toast("已添加本站规则");
                        if (web != null && url != null) {
                            web.evaluateJavascript(AdBlock.injectScript(url), null);
                        }
                    });
                }, "adblock-link-rule").start();
            });
        }
        if (Prefs.externalPlayer() && isMediaUrl(target)) {
            item(list, dialog, R.drawable.ic_forward, "用系统播放器打开",
                    () -> openExternalPlayer(target));
        }
        dialog.show();
    }

    private static boolean isMediaUrl(String url) {
        if (url == null) {
            return false;
        }
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        int query = lower.indexOf('?');
        String base = query >= 0 ? lower.substring(0, query) : lower;
        String[] suffixes = {".mp4", ".m3u8", ".mpd", ".webm", ".mkv", ".flv", ".mov",
                ".mp3", ".m4a", ".aac", ".ogg"};
        for (String suffix : suffixes) {
            if (base.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private void openExternalPlayer(String url) {
        String lower = url.toLowerCase(java.util.Locale.ROOT);
        String mime = lower.contains(".m3u8") ? "application/x-mpegURL"
                : lower.contains(".mpd") ? "application/dash+xml"
                : lower.contains(".mp3") || lower.contains(".m4a") || lower.contains(".aac")
                || lower.contains(".ogg") ? "audio/*" : "video/*";
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(url), mime);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            toast("没有可用的播放器");
        }
    }

    private ActionMode.Callback wrapTextMenuCallback(final ActionMode.Callback inner) {
        if (inner == null) {
            return null;
        }
        return new ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                boolean ok = inner.onCreateActionMode(mode, menu);
                if (!ok) {
                    return false;
                }
                MenuItem search = menu.add(Menu.NONE, 9101, Menu.NONE, "搜索");
                search.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                MenuItem translate = menu.add(Menu.NONE, 9102, Menu.NONE, "翻译");
                translate.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                mode.setTitleOptionalHint(true);
                return true;
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return inner.onPrepareActionMode(mode, menu);
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                int id = item.getItemId();
                if (id == 9101 || id == 9102) {
                    final boolean search = id == 9101;
                    WebView web = currentWeb();
                    if (web == null) {
                        return false;
                    }
                    web.evaluateJavascript("(function(){try{return String(window.getSelection()||'');}"
                            + "catch(e){return '';}})()", value -> {
                        String text = jsonUnquote(value).trim();
                        if (text.isEmpty()) {
                            mode.finish();
                            return;
                        }
                        try {
                            if (search) {
                                openUrl(Prefs.searchEngine().replace("%s",
                                        Uri.encode(text)), true);
                            } else {
                                openUrl("https://translate.google.com/?sl=auto&tl=zh-CN&text="
                                        + Uri.encode(text), true);
                            }
                        } catch (Throwable t) {
                            toast("无法打开页面");
                        }
                        mode.finish();
                    });
                    return true;
                }
                return inner.onActionItemClicked(mode, item);
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) {
                inner.onDestroyActionMode(mode);
            }
        };
    }

    private static String jsonUnquote(String value) {
        if (value == null) {
            return "";
        }
        if (value.length() >= 2 && value.startsWith("\"")) {
            try {
                return new org.json.JSONArray("[" + value + "]").getString(0);
            } catch (Throwable ignored) {
            }
        }
        if ("null".equals(value)) {
            return "";
        }
        return value;
    }

    private void showFindBar() {
        findBar.setVisibility(View.VISIBLE);
        findBar.setAlpha(0f);
        findBar.animate().alpha(1f)
                .setDuration(Motion.duration(this, Motion.FAST))
                .setInterpolator(Motion.enter()).start();
        setToolActive(findButton, true);
        updateBottomBarLift();
        findInput.requestFocus();
        String selected = "";
        WebView web = currentWeb();
        if (web != null) {
            showSoftInput(findInput);
        }
        if (!selected.isEmpty()) {
            findInput.setText(selected);
        }
    }

    private boolean isFindVisible() {
        return findBar != null && findBar.getVisibility() == View.VISIBLE;
    }

    private void hideFindBar() {
        findBar.setVisibility(View.GONE);
        setToolActive(findButton, false);
        updateBottomBarLift();
        findInput.setText("");
        findCount.setText("");
        WebView web = currentWeb();
        if (web != null) {
            web.clearMatches();
            web.requestFocus();
        }
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(findInput.getWindowToken(), 0);
        }
    }

    private void findStep(boolean forward) {
        WebView web = currentWeb();
        if (web == null || findInput.getText().toString().isEmpty()) {
            return;
        }
        web.findNext(forward);
    }

    private void showSoftInput(View view) {
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void showZoomDialog() {
        final int[] values = {80, 90, 100, 110, 125, 150, 175, 200};
        String[] labels = new String[values.length];
        int checked = 2;
        for (int i = 0; i < values.length; i++) {
            labels[i] = values[i] + "%" + (values[i] == 100 ? "（默认）" : "");
            if (values[i] == Prefs.fontZoom()) {
                checked = i;
            }
        }
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        final int[] valuesRef = values;
        final int selected = checked;
        sheetChoice(list, sheet, "网页缩放", labels, selected, which -> {
            Prefs.setFontZoom(valuesRef[which]);
            for (Tab tab : tabs) {
                if (tab.web != null) {
                    tab.web.getSettings().setTextZoom(valuesRef[which]);
                }
            }
            toast("已应用 " + valuesRef[which] + "%");
        });
        sheet.show();
    }

    private void copy(String text) {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("link", text));
            toast("已复制");
        }
    }

    /** 内页顶栏复制网址（NativeBridge 入口）。 */
    public void copyText(String text) {
        copy(text);
    }

    /** 内页顶栏返回：优先退浏览器历史，没有历史时回到主页。 */
    public void internalBack() {
        Tab tab = currentTab();
        if (tab == null || tab.web == null) {
            return;
        }
        if (tab.web.canGoBack()) {
            tab.web.goBack();
        } else {
            loadUrl(tab, "v://home");
        }
    }

    private void share(String text) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(intent, "分享"));
        } catch (Throwable ignored) {
        }
    }

    public void sharePage() {
        Tab tab = currentTab();
        if (tab != null) {
            share(tab.url);
        }
    }

    /**
     * 「添加书签」对话框：与 Via 一致的白卡、下划线输入行、分组行、复选行与右下文本按钮。
     * 已收藏的网址进入时预填原标题与分组，确定后覆盖原记录。
     */
    private void showAddBookmarkDialog() {
        final Tab tab = currentTab();
        if (tab == null || UrlUtils.isInternal(tab.url)) {
            toast("内部页面不能收藏");
            return;
        }
        final Db db = Db.get(this);
        final Db.Item existing = db.bookmarkByUrl(tab.url);
        final long[] folder = {existing != null && existing.folder > 0
                ? existing.folder : Db.ROOT_FOLDER};
        String startTitle = existing != null && existing.title != null && !existing.title.isEmpty()
                ? existing.title : tab.web.getTitle();
        if (startTitle == null || startTitle.isEmpty()) {
            startTitle = tab.url;
        }

        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(18), dp(24), dp(6));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(color(R.color.surface));
        cardBg.setCornerRadius(dp(16));
        card.setBackground(cardBg);

        TextView heading = new TextView(this);
        heading.setText(existing == null ? "添加书签" : "编辑书签");
        heading.setTextSize(17);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setTextColor(color(R.color.on_surface));
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.bottomMargin = dp(2);
        card.addView(heading, headingParams);

        final EditText titleInput = bookmarkField(card, startTitle);
        final EditText urlInput = bookmarkField(card, tab.url);

        // 分组：与 Via 相同的「根目录」行，点击在同一个卡片里改选分组
        final TextView folderRow = new TextView(this);
        folderRow.setTextSize(15);
        folderRow.setTextColor(color(R.color.on_surface));
        folderRow.setPadding(0, dp(16), 0, dp(16));
        folderRow.setText(bookmarkFolderName(db, folder[0]));
        card.addView(folderRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addBookmarkLine(card);
        folderRow.setOnClickListener(v -> chooseBookmarkFolder(folderRow, folder));

        final android.widget.CheckBox pinHome = new android.widget.CheckBox(this);
        pinHome.setText("添加到主页收藏");
        pinHome.setTextSize(15);
        pinHome.setTextColor(color(R.color.on_surface_variant));
        pinHome.setButtonDrawable(bookmarkCheckIcon());
        pinHome.setCompoundDrawablePadding(dp(10));
        pinHome.setPadding(0, dp(12), 0, dp(4));
        card.addView(pinHome, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setPadding(0, dp(2), 0, dp(2));
        TextView cancel = bookmarkAction("取消");
        cancel.setOnClickListener(v -> dialog.dismiss());
        TextView confirm = bookmarkAction("确定");
        confirm.setOnClickListener(v -> {
            String title = titleInput.getText().toString().trim();
            String url = urlInput.getText().toString().trim();
            if (url.isEmpty()) {
                toast("请输入网址");
                return;
            }
            if (!url.contains("://")) {
                url = "http://" + url;
            }
            String name = title.isEmpty() ? url : title;
            if (existing != null) {
                db.updateBookmark(existing.id, name, url);
            } else {
                db.addBookmark(name, url, folder[0]);
            }
            dialog.dismiss();
            if (pinHome.isChecked()) {
                pinHome(new HomeEntry(name, url, true));
            } else {
                toast(existing == null ? "已收藏" : "已更新书签");
            }
        });
        actions.addView(cancel);
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        confirmParams.leftMargin = dp(8);
        actions.addView(confirm, confirmParams);
        card.addView(actions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(card);
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    android.graphics.Color.TRANSPARENT));
            window.setLayout(Math.max(dp(240),
                            getResources().getDisplayMetrics().widthPixels - dp(64)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /** 对话框里的下划线输入行：无底色、15sp，下方一条细线。 */
    private EditText bookmarkField(LinearLayout card, String value) {
        EditText field = new EditText(this);
        field.setText(value == null ? "" : value);
        field.setTextSize(15);
        field.setSingleLine(true);
        field.setTextColor(color(R.color.on_surface));
        field.setHintTextColor(color(R.color.on_surface_variant));
        field.setBackground(null);
        field.setPadding(0, dp(16), 0, dp(16));
        card.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addBookmarkLine(card);
        return field;
    }

    private void addBookmarkLine(LinearLayout card) {
        View line = new View(this);
        line.setBackgroundColor(color(R.color.outline_variant));
        card.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
    }

    private TextView bookmarkAction(String label) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(15);
        view.setTextColor(color(R.color.primary));
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        return view;
    }

    private String bookmarkFolderName(Db db, long id) {
        // 根分组与 Via 一样写成「根目录」，其余分组显示自己的名字
        if (id == Db.ROOT_FOLDER) {
            return "根目录";
        }
        Db.Folder folder = db.folder(id);
        return folder == null || folder.name == null || folder.name.isEmpty()
                ? "根目录" : folder.name;
    }

    /** 圆形勾选框：未选是灰色圆环，选中是强调色圆点加白勾（与 Via 的同款）。 */
    private android.graphics.drawable.Drawable bookmarkCheckIcon() {
        int size = dp(18);
        GradientDrawable off = new GradientDrawable();
        off.setShape(GradientDrawable.OVAL);
        off.setStroke(Math.max(1, dp(1)), color(R.color.outline_variant));
        off.setColor(0);
        off.setSize(size, size);
        GradientDrawable on = new GradientDrawable();
        on.setShape(GradientDrawable.OVAL);
        on.setColor(color(R.color.primary));
        on.setSize(size, size);
        android.graphics.drawable.StateListDrawable states =
                new android.graphics.drawable.StateListDrawable();
        Drawable tick = ContextCompat.getDrawable(this, R.drawable.ic_check);
        if (tick != null) {
            tick = tick.mutate();
            tick.setColorFilter(color(R.color.on_primary), android.graphics.PorterDuff.Mode.SRC_IN);
            android.graphics.drawable.LayerDrawable layer =
                    new android.graphics.drawable.LayerDrawable(
                            new Drawable[]{on, tick});
            layer.setLayerInset(1, dp(3), dp(3), dp(3), dp(3));
            states.addState(new int[]{android.R.attr.state_checked}, layer);
        } else {
            states.addState(new int[]{android.R.attr.state_checked}, on);
        }
        states.addState(new int[]{}, off);
        return states;
    }

    /** 分组选择：同一套卡片里列出全部书签分组，点选后回填标题行。 */
    private void chooseBookmarkFolder(final TextView row, final long[] folder) {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(18), dp(24), dp(18));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(color(R.color.surface));
        cardBg.setCornerRadius(dp(16));
        card.setBackground(cardBg);
        TextView heading = new TextView(this);
        heading.setText("选择分组");
        heading.setTextSize(17);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setTextColor(color(R.color.on_surface));
        card.addView(heading);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, 0);
        for (final Db.Folder item : Db.get(this).folders()) {
            TextView entry = new TextView(this);
            entry.setText(bookmarkFolderName(Db.get(this), item.id));
            entry.setTextSize(15);
            entry.setTextColor(item.id == folder[0]
                    ? color(R.color.primary) : color(R.color.on_surface));
            entry.setPadding(0, dp(14), 0, dp(14));
            entry.setOnClickListener(v -> {
                folder[0] = item.id;
                row.setText(bookmarkFolderName(Db.get(this), item.id));
                dialog.dismiss();
            });
            list.addView(entry, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        scroll.addView(list);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(card);
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                    android.graphics.Color.TRANSPARENT));
            window.setLayout(Math.max(dp(240),
                            getResources().getDisplayMetrics().widthPixels - dp(64)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void evaluateText(final TextCallback callback) {
        WebView web = currentWeb();
        if (web == null) {
            callback.onText("");
            return;
        }
        web.evaluateJavascript("(function(){return document.body?document.body.innerText:'';})()", value -> {
            String text = decodeJsString(value);
            callback.onText(text == null ? "" : text);
        });
    }

    private interface TextCallback {
        void onText(String text);
    }

    private String decodeJsString(String value) {
        if (value == null) {
            return "";
        }
        try {
            Object parsed = new JSONTokener(value).nextValue();
            return parsed == null ? "" : String.valueOf(parsed);
        } catch (Throwable t) {
            return "";
        }
    }

    private void openReader() {
        final WebView web = currentWeb();
        if (web == null) {
            return;
        }
        String script = readAsset("extractor.js");
        web.evaluateJavascript(script, value -> {
            String json = decodeJsString(value);
            try {
                JSONObject object = new JSONObject(json);
                String title = object.optString("title");
                String html = object.optString("html");
                if ("too-short".equals(object.optString("error"))) {
                    toast("该页面无法提取正文");
                    return;
                }
                if (html == null || html.trim().isEmpty()) {
                    toast("没有提取到正文");
                    return;
                }
                Tab tab = currentTab();
                Intent intent = new Intent(this, ReaderActivity.class);
                intent.putExtra("title", title);
                intent.putExtra("html", html);
                intent.putExtra("url", tab == null ? "" : tab.url);
                intent.putExtra("headings", object.optString("headings", ""));
                startActivity(intent);
            } catch (Throwable t) {
                toast("正文提取失败");
            }
        });
    }

    public void readAloud() {
        evaluateText(text -> {
            if (text == null || text.trim().isEmpty()) {
                toast("没有可朗读的文字");
                return;
            }
            requestNotificationPermission();
            ReadAloudService.start(this, text.length() > 30000 ? text.substring(0, 30000) : text);
            toast("开始朗读");
        });
    }

    private void translateSelection() {
        WebView web = currentWeb();
        if (web == null) {
            return;
        }
        web.evaluateJavascript("(function(){return String(window.getSelection());})()", value -> {
            String selection = decodeJsString(value);
            if (selection != null && !selection.trim().isEmpty()) {
                translateDialog(selection);
            } else {
                evaluateText(text -> {
                    if (text.trim().isEmpty()) {
                        toast("没有可翻译的文字");
                    } else {
                        translateDialog(text.length() > 5000 ? text.substring(0, 5000) : text);
                    }
                });
            }
        });
    }

    private void pageTranslate() {
        final WebView web = currentWeb();
        if (web == null || !hasContentPage()) {
            toast("当前页面不支持整页翻译");
            return;
        }
        if (translateJob != null) {
            translateJob.cancelled = true;
            translateJob = null;
            toast("已停止翻译");
            return;
        }
        if (pageTranslated) {
            com.h.browser.translate.PageTranslator.restore(web);
            pageTranslated = false;
            toast("已恢复原文");
            return;
        }
        final String[] labels = {"中文", "English", "日本語"};
        final String[] codes = {"zh", "en", "ja"};
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetChoice(list, sheet, "整页翻译为", labels, -1, which -> {
            Tab tab = currentTab();
            String pageUrl = tab == null ? null : tab.url;
            if (com.h.browser.translate.PageTranslator.applyCached(web, pageUrl, codes[which])) {
                pageTranslated = true;
                toast("已套用缓存的译文");
                return;
            }
            toast("开始翻译…");
            translateJob = com.h.browser.translate.PageTranslator.translate(
                    web, this, codes[which], new com.h.browser.translate.PageTranslator.Listener() {
                        @Override
                        public void onProgress(final int done, final int total) {
                            runOnUiThread(() -> {
                                if (loadLine != null && total > 0) {
                                    // 翻译进度复用页面加载线，同屏只有一条进度
                                    loadLine.showProgress(0.08f
                                            + 0.84f * Math.max(0, done) / total);
                                }
                            });
                        }

                        @Override
                        public void onDone(final String message) {
                            runOnUiThread(() -> {
                                translateJob = null;
                                pageTranslated = true;
                                if (loadLine != null) {
                                    loadLine.finish();
                                }
                                toast(message);
                            });
                        }

                        @Override
                        public void onError(final String message) {
                            runOnUiThread(() -> {
                                translateJob = null;
                                if (loadLine != null) {
                                    loadLine.finish();
                                }
                                toast(message);
                            });
                        }
                    });
        });
        sheet.show();
    }

    private void translateDialog(final String text) {
        final String[] labels = {"中文", "English", "日本語"};
        final String[] codes = {"zh", "en", "ja"};
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetChoice(list, sheet, "翻译为", labels, -1, which -> {
            toast("翻译中…");
            Translator.translate(this, text, codes[which], new Translator.Callback() {
                @Override
                public void onSuccess(final String result) {
                    runOnUiThread(() -> showTranslateResult(result));
                }

                @Override
                public void onError(final String message) {
                    runOnUiThread(() -> toast(message));
                }
            });
        });
        sheet.show();
    }

    private void showTranslateResult(final String result) {
        final GlassSheet sheet = newSheet();
        LinearLayout list = listOf(sheet);
        sheetTitle(list, "翻译结果", null);
        sheetNote(list, result);
        sheetButtonRow(list, "复制", color(R.color.primary), () -> {
            sheet.dismiss();
            copy(result);
        });
        sheetButtonRow(list, "关闭", color(R.color.on_surface_variant), sheet::dismiss);
        sheet.show();
    }

    private void askAi() {
        evaluateText(text -> {
            Tab tab = currentTab();
            Intent intent = new Intent(this, AiChatActivity.class);
            intent.putExtra("text", text != null && text.length() > 8000 ? text.substring(0, 8000) : text);
            intent.putExtra("url", tab == null ? "" : tab.url);
            startActivity(intent);
        });
    }

    private void fillPassword() {
        String url = currentTab() == null ? "" : currentTab().url;
        Intent intent = new Intent(this, VaultActivity.class);
        intent.putExtra("fill", true);
        intent.putExtra("url", url);
        startActivityForResult(intent, REQ_FILL);
    }

    private void injectCredentials(String username, String password) {
        WebView web = currentWeb();
        if (web == null) {
            return;
        }
        String js = "(function(){var u=" + JSONObject.quote(username) + ",p=" + JSONObject.quote(password) + ";"
                + "var pws=document.querySelectorAll('input[type=password]');if(!pws.length)return;"
                + "var pw=pws[0];pw.value=p;pw.dispatchEvent(new Event('input',{bubbles:true}));"
                + "var f=pw.form||document;var us=f.querySelector('input[type=text],input[type=email],input[name=username],input[name=email]');"
                + "if(us){us.value=u;us.dispatchEvent(new Event('input',{bubbles:true}));}pw.focus();})();";
        web.evaluateJavascript(js, null);
        toast("已填充账号密码");
    }

    public void startScan() {
        if (Build.VERSION.SDK_INT >= 23
                && ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 2002);
            return;
        }
        startActivityForResult(new Intent(this, ScanActivity.class), REQ_SCAN);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 2002 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startActivityForResult(new Intent(this, ScanActivity.class), REQ_SCAN);
            return;
        }
        if (requestCode == REQ_PERM_MEDIA || requestCode == REQ_PERM_LOCATION) {
            boolean granted = grantResults.length > 0;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    granted = false;
                }
            }
            Runnable grant = pendingPermGrant;
            Runnable deny = pendingPermDeny;
            pendingPermGrant = null;
            pendingPermDeny = null;
            if (granted) {
                if (grant != null) {
                    grant.run();
                }
            } else if (deny != null) {
                deny.run();
            }
        }
    }

    public void openSettings() {
        Ui.start(this, new Intent(this, SettingsActivity.class));
    }

    public void openDownloads() {
        Ui.start(this, new Intent(this, DownloadActivity.class));
    }

    public void openVault() {
        Ui.start(this, new Intent(this, VaultActivity.class));
    }

    public void openSync() {
        Ui.start(this, new Intent(this, SyncActivity.class));
    }

    public void toast(String message) {
        // 提示条自动让开悬浮底栏，并与撤销条共用槽位
        ToastBar.show(this, com.h.browser.i18n.L.t(message), bottomBarHeight());
    }

    private void focusAddress() {
        beginEdit();
    }

    private void beginEdit() {
        if (address == null) {
            return;
        }
        editingAddress = true;
        updateBarMode();
        // 标题与输入框交叉淡入，避免「跳一下」
        Motion.crossFade(titleView, address, Motion.FAST);
        Tab tab = currentTab();
        String url = tab == null ? "" : tab.url;
        boolean home = tab == null || UrlUtils.isInternal(url);
        settingAddress = true;
        address.setText(home ? "" : url);
        address.setSelection(address.getText().length());
        settingAddress = false;
        address.requestFocus();
        showKeyboard();
        updateBottomBarLift();
        updateClearButton();
        // 剪贴板里是网址时，直接把「粘贴并打开」摆在建议首位
        String clip = clipboardUrl();
        if (clip != null) {
            suggestionAdapter.getFilter().filter("", count -> {
                sizeDropDown();
                address.post(address::showDropDown);
            });
        }
    }

    private void endEdit() {
        editingAddress = false;
        updateBarMode();
        hideKeyboard();
        Motion.crossFade(address, titleView, Motion.FAST);
        updateBottomBarLift();
        updateAddress();
    }

    /** 建议下拉按条数定高，避免先弹一行再撑开的跳动。 */
    private void sizeDropDown() {
        if (address == null) {
            return;
        }
        int count = Math.min(suggestionAdapter.getCount(), Prefs.searchSuggestCount());
        if (count <= 0) {
            return;
        }
        address.setDropDownHeight(count * dp(48) + dp(8));
        address.setDropDownVerticalOffset(dp(6));
    }

    private void showKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.showSoftInput(address, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(address.getWindowToken(), 0);
        }
    }

    private String readAsset(String name) {
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            in.close();
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "JSON.stringify({title:'',html:''})";
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        // 全屏视频手势优先旁听：点按放行，竖向拖动才接管
        if (customView != null && videoGesture != null && videoGesture.onTouch(event)) {
            return true;
        }
        if (editingAddress && bottomBar != null
                && event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            int[] loc = new int[2];
            bottomBar.getLocationOnScreen(loc);
            if (event.getRawY() < loc[1]) {
                hideKeyboard();
                endEdit();
            }
        }
        observeBarGesture(event);
        if (handleBarReveal(event)) {
            return true;
        }
        int mode = Prefs.edgeMode();
        if (mode == 0 || tabs.isEmpty()) {
            return super.dispatchTouchEvent(event);
        }
        int edge = dp(28);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = event.getX();
                touchStartY = event.getY();
                edgeStart = touchStartX < edge ? -1
                        : touchStartX > getWindow().getDecorView().getWidth() - edge ? 1 : 0;
                edgeHandled = false;
                break;
            case MotionEvent.ACTION_MOVE:
                // 从边缘向屏幕内侧划：左边缘 edgeStart=-1 时 dx>0，右边缘 edgeStart=1 时 dx<0
                if (!edgeHandled && edgeStart != 0) {
                    float dx = event.getX() - touchStartX;
                    float dy = event.getY() - touchStartY;
                    if (Math.abs(dx) > dp(64) && Math.abs(dy) < dp(72)
                            && dx * edgeStart < 0) {
                        if (mode == 2) {
                            int target = current + (edgeStart < 0 ? -1 : 1);
                            edgeHandled = true;
                            if (target >= 0 && target < tabs.size()) {
                                selectTab(target);
                                Haptics.tap(getWindow().getDecorView());
                            } else {
                                toast(edgeStart < 0 ? "已是第一个标签" : "已是最后一个标签");
                            }
                            return true;
                        }
                        WebView web = currentWeb();
                        if (web != null) {
                            if (edgeStart < 0 && !atHome() && web.canGoBack()) {
                                web.goBack();
                                edgeHandled = true;
                                Haptics.tap(getWindow().getDecorView());
                                return true;
                            }
                            if (edgeStart > 0 && web.canGoForward()) {
                                web.goForward();
                                edgeHandled = true;
                                Haptics.tap(getWindow().getDecorView());
                                return true;
                            }
                        }
                    }
                }
                break;
            default:
                edgeHandled = false;
                break;
        }
        return super.dispatchTouchEvent(event);
    }

    /**
     * 底栏自动隐藏后，在屏幕最底部 44dp 内上滑把它唤回来（配合滚动隐藏）。
     */
    private boolean handleBarReveal(MotionEvent event) {
        if (!barHidden || fullscreen || customView != null) {
            return false;
        }
        int height = getWindow().getDecorView().getHeight();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                barRevealStart = height > 0 && height - event.getY() <= dp(44);
                barRevealX = event.getX();
                barRevealY = event.getY();
                return false;
            case MotionEvent.ACTION_MOVE:
                if (barRevealStart && barRevealY - event.getY() > dp(24)
                        && Math.abs(event.getX() - barRevealX) < dp(60)) {
                    barRevealStart = false;
                    barHidden = false;
                    updateBottomBarLift();
                    Haptics.tap(bottomBar);
                    return true;
                }
                return false;
            default:
                barRevealStart = false;
                return false;
        }
    }

    /**
     * 底栏手势：双击地址标题回顶部；在工具栏/主页栏上滑打开菜单。
     * 只在派发前旁听，不影响子 View 的点击。
     */
    private void observeBarGesture(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                barDownX = event.getRawX();
                barDownY = event.getRawY();
                barTapMoved = false;
                barMenuSwipe = false;
                barLongPressed = false;
                // 上滑开菜单以「按下点是否落在工具栏上」为准，手指移出栏外也能继续生效
                barSwipeFromBar = within(toolbar, event) || within(homeBar, event);
                // 编辑态下建议列表是独立窗口，双击不再拦截
                barTapPending = !editingAddress && within(titleView, event);
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getRawX() - barDownX;
                float dy = event.getRawY() - barDownY;
                if (Math.abs(dx) > dp(10) || Math.abs(dy) > dp(10)) {
                    barTapMoved = true;
                }
                if (!barMenuSwipe && dy < -dp(20) && Math.abs(dx) < dp(32) && barSwipeFromBar) {
                    barMenuSwipe = true;
                    Haptics.tap(toolbar == null ? root : toolbar);
                    showMenu();
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                // 单击/双击完全由这里驱动：单击延迟 260ms 才进入编辑，双击则回顶部
                if (barTapPending && !barTapMoved && !barLongPressed) {
                    long now = SystemClock.elapsedRealtime();
                    if (now - lastBarTapAt < 400) {
                        // 命中双击：取消挂起的编辑，并保留时间戳以便连击三下也走双击
                        lastBarTapAt = now;
                        barHandler.removeCallbacks(pendingAddressEdit);
                        scrollPageTop();
                    } else {
                        lastBarTapAt = now;
                        barHandler.removeCallbacks(pendingAddressEdit);
                        barHandler.postDelayed(pendingAddressEdit, 260);
                    }
                }
                barTapPending = false;
                break;
            }
            default:
                barTapPending = false;
                break;
        }
    }

    private boolean within(View view, MotionEvent event) {
        if (view == null || view.getVisibility() != View.VISIBLE
                || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return false;
        }
        int[] loc = new int[2];
        view.getLocationOnScreen(loc);
        float x = event.getRawX();
        float y = event.getRawY();
        return x >= loc[0] && x <= loc[0] + view.getWidth()
                && y >= loc[1] && y <= loc[1] + view.getHeight();
    }

    /** 双击地址栏回顶部；主页无操作。 */
    private void scrollPageTop() {
        Tab tab = currentTab();
        if (tab == null || tab.web == null || UrlUtils.isInternal(tab.url)) {
            return;
        }
        WebView web = tab.web;
        if (!web.canScrollVertically(-1)) {
            return;
        }
        Haptics.tap(titleView);
        web.evaluateJavascript("(function(){try{window.scrollTo({top:0,behavior:'smooth'});}"
                + "catch(e){window.scrollTo(0,0);}})()", null);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
            return;
        }
        if (isFindVisible()) {
            hideFindBar();
            return;
        }
        if (fullscreen) {
            toggleFullscreen();
            return;
        }
        if (editingAddress) {
            hideKeyboard();
            endEdit();
            return;
        }
        WebView web = currentWeb();
        Tab tab = currentTab();
        // 主页是起点而不是历史里的一页：在这里按返回应该退出/关标签，
        // 否则会从 WebView 历史退回刚才的书签/历史内页，来来回回出不去
        if (!atHome() && web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        if (tab != null && UrlUtils.isInternal(tab.url) && !UrlUtils.isHome(tab.url)
                && !isDataPage(tab.url)) {
            // 内页（书签/历史等）没有独立返回键，返回上一级就是回到主页，而不是退出应用
            loadUrl(tab, "v://home");
            return;
        }
        if (tabs.size() > 1) {
            closeTab(current, true);
        } else if (Prefs.backTwiceExit()) {
            long now = SystemClock.elapsedRealtime();
            if (now - lastBackAt < 2000) {
                super.onBackPressed();
            } else {
                lastBackAt = now;
                toast("再按一次退出");
            }
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (bottomBarGlass != null) {
            bottomBarGlass.setWindowActive(false);
        }
        for (GlassDrawable g : homeBarGlass) {
            g.setWindowActive(false);
        }
        saveSession();
        WebView web = currentWeb();
        if (web != null && !pipPending) {
            web.onPause();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!pipSupported() || !isInPictureInPictureMode()) {
            pipPending = false;
        }
    }

    private void saveSession() {
        if (!Prefs.stateRestore()) {
            return;
        }
        try {
            JSONArray arr = new JSONArray();
            int cur = -1;
            for (int i = 0; i < tabs.size(); i++) {
                Tab tab = tabs.get(i);
                if (tab.incognito) {
                    continue;
                }
                String u = tab.url;
                if (u == null || u.isEmpty() || u.startsWith("about:")) {
                    continue;
                }
                if (u.startsWith("v://error")) {
                    u = tab.errorUrl != null && !tab.errorUrl.isEmpty()
                            ? tab.errorUrl : "v://home";
                }
                JSONObject o = new JSONObject();
                o.put("url", u);
                o.put("title", tab.title == null ? "" : tab.title);
                int scroll = 0;
                try {
                    if (tab.web != null) {
                        scroll = tab.web.getScrollY();
                    }
                } catch (Throwable ignored) {
                }
                o.put("scroll", scroll);
                if (i == current) {
                    cur = arr.length();
                }
                arr.put(o);
            }
            Prefs.get().edit()
                    .putString("tabs_json", arr.toString())
                    .putInt("tabs_current", Math.max(0, cur))
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    private boolean restoreSession() {
        String json = Prefs.get().getString("tabs_json", "");
        if (json.isEmpty()) {
            return false;
        }
        List<String> urls = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        List<Integer> scrolls = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String u = o.optString("url", "");
                if (u.isEmpty()) {
                    continue;
                }
                if (u.startsWith("v://error")) {
                    u = "v://home";
                }
                urls.add(u);
                titles.add(o.optString("title", ""));
                scrolls.add(o.optInt("scroll", 0));
            }
        } catch (Throwable t) {
            return false;
        }
        if (urls.isEmpty()) {
            return false;
        }
        suppressSelect = true;
        try {
            for (int i = 0; i < urls.size(); i++) {
                Tab tab = newEmptyTab(false);
                tab.url = urls.get(i);
                tab.title = titles.get(i).isEmpty() ? tab.url : titles.get(i);
                tab.needLoad = true;
            }
        } finally {
            suppressSelect = false;
        }
        if (tabs.isEmpty()) {
            return false;
        }
        int index = Math.max(0, Math.min(Prefs.get().getInt("tabs_current", 0), tabs.size() - 1));
        Tab target = tabs.get(index);
        target.needLoad = false;
        pendingScroll = index < scrolls.size() ? scrolls.get(index) : 0;
        selectTab(index);
        loadUrl(target, target.url);
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        int wantedOrientation = Prefs.requestedOrientation();
        if (getRequestedOrientation() != wantedOrientation) {
            setRequestedOrientation(wantedOrientation);
        }
        if (bottomBarGlass != null) {
            bottomBarGlass.setWindowActive(true);
            bottomBarGlass.refresh();
        }
        for (GlassDrawable g : homeBarGlass) {
            g.setWindowActive(true);
            g.refresh();
        }
        WebView web = currentWeb();
        if (web != null) {
            web.onResume();
        }
        if (toolbar != null && !Prefs.toolbarItems().equals(toolbarPref)) {
            buildToolbar();
        }
        if (refreshLayout != null) {
            refreshLayout.setEnabled(Prefs.pullRefresh());
        }
        boolean webDark = Prefs.webDarkFor(Glass.night(this));
        if (webDarkApplied == null) {
            webDarkApplied = webDark;
        } else if (webDarkApplied != webDark) {
            webDarkApplied = webDark;
            applyWebDarkToTabs(true);
        }
        applyToolbarStyle();
        String signature = (PrivacyPrefs.dnt() ? "1" : "0")
                + (PrivacyPrefs.blockWebRtc() ? "1" : "0")
                + (PrivacyPrefs.fingerprintMaster() ? "1" : "0")
                + (PrivacyPrefs.fingerprint("canvas") ? "1" : "0")
                + (PrivacyPrefs.fingerprint("webgl") ? "1" : "0")
                + (PrivacyPrefs.fingerprint("audio") ? "1" : "0")
                + (PrivacyPrefs.fingerprint("fonts") ? "1" : "0")
                + PrivacyPrefs.fingerprintExemptions().toString();
        if (privacySignature == null) {
            privacySignature = signature;
        } else if (!privacySignature.equals(signature)) {
            privacySignature = signature;
            for (Tab tab : tabs) {
                if (tab.web != null) {
                    Injection.install(tab.web, this);
                }
            }
        }
        if (userScriptGeneration != UserScripts.generation()) {
            userScriptGeneration = UserScripts.generation();
            for (Tab tab : tabs) {
                if (tab.web != null) {
                    UserScripts.installDocumentStart(tab.web);
                }
            }
        }
        if (extensionGeneration != ExtensionManager.generation()) {
            extensionGeneration = ExtensionManager.generation();
            for (Tab tab : tabs) {
                if (tab.web != null) {
                    ExtensionManager.installDocumentStart(tab.web, this);
                }
            }
        }
        if (themeGeneration != ThemeStore.generation()) {
            themeGeneration = ThemeStore.generation();
            // 主题包新增/删除/编辑后，回到浏览器自动刷新当前网页，直接看到效果
            Tab current = currentTab();
            if (current != null && current.web != null && !UrlUtils.isInternal(current.url)) {
                current.web.reload();
            }
        }
        updateHomeOverlay();
        int homeLayout = Prefs.get().getInt("home_layout_version", 0);
        if (homeLayoutVersionCache >= 0 && homeLayout != homeLayoutVersionCache) {
            // 主页列数/最近数/Logo/联想变化后，网页主页需重载一次才能看到新布局
            refreshHomePage();
        }
        homeLayoutVersionCache = homeLayout;
        updateBarMode();
        updateUi();
    }

    /** 退出清理：删除缓存目录里的临时文件（保留 Cookie 与历史）。 */
    private void clearCacheDir() {
        File[] files = getCacheDir() == null ? null : getCacheDir().listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            deleteRecursive(file);
        }
    }

    private void deleteRecursive(File file) {
        if (file == null) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    @Override
    protected void onDestroy() {
        // 退出清理按「Cookie / 缓存 / 历史」三项独立生效
        boolean clearCookies = !isChangingConfigurations() && Prefs.clearCookiesOnExit();
        boolean clearCache = !isChangingConfigurations() && Prefs.clearCacheOnExit();
        boolean clearHistory = !isChangingConfigurations() && Prefs.clearHistoryOnExit();
        boolean clearOnExit = clearCookies || clearCache || clearHistory;
        if (clearOnExit) {
            for (Tab tab : tabs) {
                if (tab.web == null) {
                    continue;
                }
                try {
                    if (clearHistory) {
                        tab.web.clearHistory();
                    }
                    if (clearCache) {
                        tab.web.clearCache(true);
                    }
                    if (clearCookies) {
                        tab.web.clearFormData();
                    }
                } catch (Throwable ignored) {
                }
            }
            if (clearCookies) {
                try {
                    CookieManager cm = CookieManager.getInstance();
                    cm.removeAllCookies(null);
                    cm.flush();
                    WebStorage.getInstance().deleteAllData();
                    WebViewDatabase db = WebViewDatabase.getInstance(this);
                    db.clearHttpAuthUsernamePassword();
                    db.clearUsernamePassword();
                    db.clearFormData();
                    WebView.clearClientCertPreferences(null);
                } catch (Throwable ignored) {
                }
                MediaSniffer.clear();
            }
            if (clearHistory) {
                try {
                    Db.get(this).clearHistory();
                } catch (Throwable ignored) {
                }
            }
            if (clearCookies || clearHistory) {
                Prefs.get().edit().remove("tabs_json").remove("tabs_current").apply();
            }
            if (clearCache) {
                try {
                    clearCacheDir();
                } catch (Throwable ignored) {
                }
            }
            if (incognitoProfileSupported()) {
                try {
                    androidx.webkit.ProfileStore.getInstance()
                            .deleteProfile(INCOGNITO_PROFILE);
                } catch (Throwable ignored) {
                }
            }
        }
        if (bottomBarGlass != null) {
            bottomBarGlass.release();
            bottomBarGlass = null;
        }
        for (Tab tab : tabs) {
            if (tab.web != null) {
                tab.web.destroy();
            }
        }
        tabs.clear();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        String[] urls = new String[tabs.size()];
        boolean[] incognito = new boolean[tabs.size()];
        int[] scrolls = new int[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) {
            urls[i] = tabs.get(i).url;
            incognito[i] = tabs.get(i).incognito;
            try {
                if (tabs.get(i).web != null) {
                    scrolls[i] = tabs.get(i).web.getScrollY();
                }
            } catch (Throwable ignored) {
            }
        }
        outState.putStringArray("urls", urls);
        outState.putBooleanArray("incognito", incognito);
        outState.putIntArray("scrolls", scrolls);
        outState.putInt("current", current);
    }

    private void restoreState(Bundle state) {
        String[] urls = state.getStringArray("urls");
        boolean[] incognito = state.getBooleanArray("incognito");
        if (urls == null || urls.length == 0) {
            return;
        }
        for (int i = 0; i < urls.length; i++) {
            newTab(urls[i], incognito != null && incognito.length > i && incognito[i]);
        }
        int index = state.getInt("current", 0);
        selectTab(Math.max(0, Math.min(index, tabs.size() - 1)));
        // 主题/语言重建后回到原滚动位置，避免「回顶 + 重载」双跳
        int[] scrolls = state.getIntArray("scrolls");
        if (scrolls != null && index >= 0 && index < scrolls.length && scrolls[index] > 0) {
            pendingScroll = scrolls[index];
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_WELCOME) {
            // 引导里改过皮肤或地址栏位置，回到浏览器后立即生效
            applySkin();
            if (data != null && data.getBooleanExtra("address_top_changed", false)) {
                recreate();
            }
            return;
        }
        if (requestCode == REQ_FILE) {
            Uri uri = resultCode == Activity.RESULT_OK && data != null ? data.getData() : null;
            if (legacyFileCallback != null) {
                legacyFileCallback.onReceiveValue(uri);
                legacyFileCallback = null;
            }
        } else if (requestCode == REQ_FILE_PICK) {
            Uri[] uris = null;
            if (resultCode == Activity.RESULT_OK && data != null) {
                ClipData clip = data.getClipData();
                if (clip != null && clip.getItemCount() > 0) {
                    uris = new Uri[clip.getItemCount()];
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        uris[i] = clip.getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    uris = new Uri[]{data.getData()};
                }
            }
            if (pendingFileCallback != null) {
                pendingFileCallback.onReceiveValue(uris);
                pendingFileCallback = null;
            }
        } else if (requestCode == REQ_SCAN) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                String url = data.getStringExtra("url");
                if (url != null && !url.isEmpty()) {
                    openUrl(UrlUtils.toUrl(url), false);
                }
            }
        } else if (requestCode == REQ_FILL) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                injectCredentials(data.getStringExtra("username"), data.getStringExtra("password"));
            }
        } else if (requestCode == REQ_IMPORT_BM) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                final Uri uri = data.getData();
                new Thread(() -> {
                    int count = 0;
                    String error = null;
                    try (InputStream in = getContentResolver().openInputStream(uri)) {
                        if (in != null) {
                            count = Backup.importBookmarks(this, in);
                        }
                    } catch (Throwable t) {
                        error = t.getMessage();
                    }
                    final int imported = count;
                    final String failure = error;
                    runOnUiThread(() -> toast(failure == null
                            ? "已导入 " + imported + " 个书签" : "导入失败：" + failure));
                }, "bookmark-import").start();
            }
        } else if (requestCode == REQ_EXPORT_BM || requestCode == REQ_EXPORT_HISTORY) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                final Uri uri = data.getData();
                final boolean history = requestCode == REQ_EXPORT_HISTORY;
                new Thread(() -> {
                    String error = null;
                    try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                        if (out != null) {
                            if (history) {
                                Backup.exportHistory(this, out);
                            } else {
                                Backup.exportBookmarks(this, out);
                            }
                        }
                    } catch (Throwable t) {
                        error = t.getMessage();
                    }
                    final String failure = error;
                    runOnUiThread(() -> toast(failure == null ? "已导出"
                            : "导出失败：" + failure));
                }, "backup-export").start();
            }
        }
    }

    public void importBookmarksFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT_BM);
        } catch (Throwable t) {
            toast("没有可用的文件选择器");
        }
    }

    public void exportBookmarksFile() {
        createDocument("氢·书签.html", REQ_EXPORT_BM);
    }

    public void exportHistoryFile() {
        createDocument("氢·历史.html", REQ_EXPORT_HISTORY);
    }

    private void createDocument(String name, int request) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/html");
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(intent, request);
        } catch (Throwable t) {
            toast("没有可用的保存位置");
        }
    }

    private final class ScrollBridge {
        @android.webkit.JavascriptInterface
        public void onScroll(int y) {
            if (y < 0 || y > 20000000) {
                return;
            }
            runOnUiThread(() -> handlePageScroll(y));
        }
    }

    private class HClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleNavigation(view, url);
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            Tab tab = tabFor(view);
            if (tab == null) {
                return;
            }
            applySiteSettings(view, url);
            applyPageTextZoom(view, url);
            assignPageUrl(tab, url);
            tab.thumbStale = true;
            UserScripts.clearCommands();
            if (url != null && !url.startsWith("v://error")
                    && !url.startsWith("data:") && !url.startsWith("about:")) {
                tab.errorPage = false;
            }
            injectCosmetic(view, url);
            CustomTheme.inject(view, url);
            ThemeStore.inject(view, url);
            if (tab == currentTab()) {
                setPageLoading(true);
                startLoadingLine(url);
                if (errorOverlay != null && !tab.errorPage && !errorRetrying) {
                    errorOverlay.setVisibility(View.GONE);
                }
                updateAddress();
                lastScrollY = 0;
                if (barHidden) {
                    barHidden = false;
                    updateBottomBarLift();
                }
            }
        }

        @Override
        public void onPageCommitVisible(WebView view, String url) {
            Tab tab = tabFor(view);
            if (tab == null) {
                return;
            }
            injectCosmetic(view, url);
            CustomTheme.inject(view, url);
            ThemeStore.inject(view, url);
            if (!UrlUtils.isInternal(url)) {
                view.evaluateJavascript(SCROLL_JS, null);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            Tab tab = tabFor(view);
            if (tab == null) {
                return;
            }
            assignPageUrl(tab, url);
            if (!tab.errorPage) {
                tab.httpsFrom = null;
            }
            String title = view.getTitle();
            if (title != null && !"about:blank".equals(title)) {
                tab.title = title;
            }
            if (!tab.errorPage && (url == null || url.startsWith("about:") || url.startsWith("data:"))) {
                String mapped = internalFromTitle(title);
                if (mapped != null) {
                    tab.url = mapped;
                }
            }
            if (!UrlUtils.isInternal(tab.url) && !tab.incognito) {
                Db.get(BrowserActivity.this).addHistory(title, url);
            }
            boolean home = UrlUtils.isInternal(tab.url);
            if (home) {
                scheduleRepaint(view);
            }
            if (!home) {
                injectCosmetic(view, url);
                UserScripts.inject(view, url);
                ExtensionManager.injectLate(view, BrowserActivity.this);
                CustomTheme.inject(view, url);
                ThemeStore.inject(view, url);
                view.evaluateJavascript(adPickScript() + "\n" + LINK_JS, null);
                view.evaluateJavascript(SCROLL_JS, null);
            }
            if (tab == currentTab()) {
                if (!tab.errorPage) {
                    errorRetrying = false;
                    if (errorOverlay != null) {
                        errorOverlay.setVisibility(View.GONE);
                    }
                }
                finishLoadingLine(url);
                refreshLayout.setRefreshing(false);
                setPageLoading(false);
                updateUi();
                if (bottomBarGlass != null && bottomBar != null
                        && bottomBar.getVisibility() == View.VISIBLE) {
                    bottomBarGlass.refresh();
                }
            }
            if (tab == currentTab() && pendingScroll > 0) {
                final int targetY = pendingScroll;
                pendingScroll = 0;
                view.postDelayed(() -> {
                    try {
                        view.scrollTo(0, targetY);
                    } catch (Throwable ignored) {
                    }
                }, 300);
            }
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
            return intercept(view, url, false);
        }

        @Override
        public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
            if (errorCode == WebViewClient.ERROR_UNKNOWN && failingUrl != null
                    && failingUrl.startsWith("v://")) {
                return;
            }
            Tab tab = tabFor(view);
            if (tab != null && tab == currentTab() && failingUrl != null
                    && !failingUrl.startsWith("v://")) {
                showError(failingUrl, errorCode);
                stopLoadingLine();
            }
        }

        @Override
        public void onReceivedSslError(WebView view, final SslErrorHandler handler, final SslError error) {
            final String host = UrlUtils.host(error.getUrl());
            Tab tab = tabFor(view);
            final boolean incognito = tab != null && tab.incognito;
            if (SslExceptionStore.allows(host, error, incognito)) {
                handler.proceed();
                return;
            }
            if (sslDialogShowing) {
                handler.cancel();
                return;
            }
            sslDialogShowing = true;
            String fingerprint = SslExceptionStore.fingerprint(error);
            String shown = fingerprint.isEmpty() ? "无法读取"
                    : fingerprint.length() > 48 ? fingerprint.substring(0, 48) + "…" : fingerprint;
            final boolean[] answered = {false};
            final GlassSheet sheet = newSheet();
            LinearLayout list = listOf(sheet);
            sheetTitle(list, "安全警告", host.isEmpty() ? "无法验证此网站的身份" : host);
            sheetNote(list, "问题：" + SslExceptionStore.errorName(error.getPrimaryError())
                    + "\n证书 SHA-256：" + shown
                    + "\n\n继续访问可能导致密码或数据被窃取。放行只对相同证书生效，"
                    + (incognito ? "无痕模式下关闭标签即失效。" : "可在「隐私 → 证书例外」中移除。"));
            sheetButtonRow(list, "返回（推荐）", color(R.color.primary), () -> {
                answered[0] = true;
                sheet.dismiss();
                handler.cancel();
            });
            sheetButtonRow(list, "仍要继续", color(R.color.error), () -> {
                answered[0] = true;
                sheet.dismiss();
                SslExceptionStore.remember(host, error, incognito);
                handler.proceed();
            });
            sheet.setCancelable(false);
            sheet.setOnDismissListener(d -> {
                sslDialogShowing = false;
                if (!answered[0]) {
                    handler.cancel();
                }
            });
            sheet.show();
        }

        @Override
        public void onReceivedHttpAuthRequest(WebView view, HttpAuthHandler handler,
                                              String host, String realm) {
            if (WebViewProxy.shouldAutoAuth(host)) {
                handler.proceed(WebViewProxy.authUser(), WebViewProxy.authPass());
                return;
            }
            super.onReceivedHttpAuthRequest(view, handler, host, realm);
        }

        boolean handleNavigation(WebView view, String url) {
            if (url == null) {
                return false;
            }
            if (url.startsWith("v://")) {
                Tab tab = tabFor(view);
                if (tab != null) {
                    handleInternal(tab, url);
                }
                return true;
            }
            String scheme = null;
            try {
                scheme = Uri.parse(url).getScheme();
            } catch (Throwable ignored) {
            }
            if ("http".equals(scheme) || "https".equals(scheme) || "about".equals(scheme)
                    || "blob".equals(scheme) || "data".equals(scheme)
                    || "javascript".equals(scheme)) {
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    if (maybeOfferUserScript(url)) {
                        return true;
                    }
                    String target = PrivacyNav.upgrade(PrivacyNav.strip(url));
                    if (!target.equals(url)) {
                        Tab tab = tabFor(view);
                        if (tab != null && target.startsWith("https://")
                                && url.startsWith("http://")) {
                            tab.httpsFrom = url;
                        }
                        view.loadUrl(target, PrivacyNav.headers());
                        return true;
                    }
                    applySiteSettings(view, url);
                }
                return false;
            }
            if ("mailto".equals(scheme) || "tel".equals(scheme) || "sms".equals(scheme)) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (Throwable ignored) {
                }
            }
            return true;
        }
    }

    private class HClient21 extends HClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return handleNavigation(view, request.getUrl().toString());
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return intercept(view, request.getUrl().toString(), request.isForMainFrame());
        }
    }

    @android.annotation.TargetApi(26)
    private class HClient26 extends HClient21 {
        @Override
        public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            Tab tab = tabFor(view);
            if (tab == null) {
                return false;
            }
            String url = tab.url;
            boolean active = tab == currentTab();
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            try {
                view.destroy();
            } catch (Throwable ignored) {
            }
            WebView fresh = createWebView(tab);
            tab.web = fresh;
            if (active) {
                pageHost.removeAllViews();
                pageHost.addView(fresh, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            if (url != null && !url.isEmpty() && !UrlUtils.isInternal(url)) {
                fresh.loadUrl(url);
            } else if (url != null) {
                handleInternal(tab, url);
            }
            toast("页面渲染进程已重启");
            return true;
        }
    }

    private void hideCustomView() {
        if (customView == null) {
            return;
        }
        customView = null;
        if (videoGesture != null) {
            videoGesture.detach();
        }
        if (fullscreenHost != null) {
            fullscreenHost.removeAllViews();
            fullscreenHost.setVisibility(View.GONE);
        }
        if (refreshLayout != null) {
            refreshLayout.setEnabled(Prefs.pullRefresh());
        }
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        applySystemBars();
        if (customViewCallback != null) {
            WebChromeClient.CustomViewCallback callback = customViewCallback;
            customViewCallback = null;
            try {
                callback.onCustomViewHidden();
            } catch (Throwable ignored) {
            }
        }
        updateBarMode();
        updateUi();
    }

    private String mimeForAccept(String accept) {
        if (accept == null) {
            return null;
        }
        String value = accept.trim().toLowerCase(java.util.Locale.ROOT);
        if (value.isEmpty() || "*/*".equals(value)) {
            return null;
        }
        if (value.contains("/")) {
            return value;
        }
        if (value.startsWith(".")) {
            value = value.substring(1);
        }
        switch (value) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "gif":
                return "image/gif";
            case "webp":
                return "image/webp";
            case "pdf":
                return "application/pdf";
            case "txt":
                return "text/plain";
            case "mp4":
                return "video/mp4";
            case "mp3":
                return "audio/mpeg";
            default:
                return null;
        }
    }

    private WebResourceResponse intercept(WebView view, String url, boolean mainFrame) {
        if (url == null || url.startsWith("v://")) {
            return null;
        }
        if (UrlUtils.isMedia(url) && Prefs.get().getBoolean("auto_sniff", true)) {
            MediaSniffer.add(url);
        }
        Tab tab = tabFor(view);
        String pageUrl = tab != null && tab.url != null ? tab.url : view.getUrl();
        boolean incognito = tab != null && tab.incognito;
        if (!mainFrame && siteAdAllowed(pageUrl)
                && AdBlock.shouldBlock(url, pageUrl, false, incognito)) {
            return blockedResponse(url);
        }
        return null;
    }

    private WebResourceResponse blockedResponse(String url) {
        String type = com.h.browser.adblock.Rules.requestType(url);
        String mime;
        switch (type) {
            case "image":
                mime = "image/png";
                break;
            case "script":
                mime = "application/javascript";
                break;
            case "stylesheet":
                mime = "text/css";
                break;
            case "media":
                mime = "video/mp4";
                break;
            case "font":
                mime = "font/woff2";
                break;
            default:
                mime = "text/plain";
                break;
        }
        return new WebResourceResponse(mime, "utf-8",
                new ByteArrayInputStream(new byte[0]));
    }

    private class HChrome extends WebChromeClient {
        final WebView hostView;

        HChrome(WebView view) {
            hostView = view;
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(final String origin,
                                                       final GeolocationPermissions.Callback callback) {
            final String host = UrlUtils.host(origin);
            if (host.isEmpty()) {
                callback.invoke(origin, false, false);
                return;
            }
            int mode = PermissionStore.mode(BrowserActivity.this, "geolocation", host);
            if (mode == PermissionStore.ALLOW) {
                grantLocation(origin, callback, null);
                return;
            }
            if (mode == PermissionStore.DENY) {
                callback.invoke(origin, false, false);
                return;
            }
            final boolean[] answered = {false};
            final GlassSheet sheet = newSheet();
            LinearLayout list = listOf(sheet);
            sheetTitle(list, "位置权限", host + " 想要获取你的位置");
            sheetButtonRow(list, "仅本次", color(R.color.primary), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, "geolocation", "once");
                grantLocation(origin, callback, null);
            });
            sheetButtonRow(list, "始终允许", color(R.color.primary), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, "geolocation", "allow");
                grantLocation(origin, callback,
                        () -> PermissionStore.set(BrowserActivity.this,
                                "geolocation", host, PermissionStore.ALLOW));
            });
            sheetButtonRow(list, "拒绝", color(R.color.error), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, "geolocation", "deny");
                PermissionStore.set(BrowserActivity.this, "geolocation", host,
                        PermissionStore.DENY);
                callback.invoke(origin, false, false);
            });
            sheet.setOnDismissListener(d -> {
                if (!answered[0]) {
                    callback.invoke(origin, false, false);
                }
            });
            sheet.show();
        }

        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            // 进度线由 start/finish 驱动，这里不再处理，避免上一页的迟到回调打断新页面
        }

        @Override
        public void onReceivedTitle(WebView view, String title) {
            Tab tab = tabFor(view);
            if (tab != null && title != null && !"about:blank".equals(title)) {
                tab.title = title;
                if (tab == currentTab()) {
                    updateAddress();
                }
            }
        }

        public void openFileChooser(ValueCallback<Uri> uploadMsg) {
            legacyFileCallback = uploadMsg;
            startActivityForResult(Intent.createChooser(fileIntent(), "选择文件"), REQ_FILE);
        }

        public void openFileChooser(ValueCallback<Uri> uploadMsg, String acceptType) {
            openFileChooser(uploadMsg);
        }

        public void openFileChooser(ValueCallback<Uri> uploadMsg, String acceptType, String capture) {
            openFileChooser(uploadMsg);
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (customView != null) {
                callback.onCustomViewHidden();
                return;
            }
            if (fullscreenHost == null) {
                callback.onCustomViewHidden();
                return;
            }
            customView = view;
            customViewCallback = callback;
            fullscreenHost.removeAllViews();
            fullscreenHost.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            fullscreenHost.setVisibility(View.VISIBLE);
            if (videoGesture == null) {
                videoGesture = new VideoGestureOverlay(BrowserActivity.this, fullscreenHost);
            }
            videoGesture.attach();
            if (bottomBar != null) {
                bottomBar.setVisibility(View.GONE);
            }
            if (homeBar != null) {
                homeBar.setVisibility(View.GONE);
            }
            if (refreshLayout != null) {
                refreshLayout.setEnabled(false);
            }
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }

        @Override
        public void onHideCustomView() {
            hideCustomView();
        }

        @Override
        public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
            new MaterialAlertDialogBuilder(BrowserActivity.this)
                    .setTitle(UrlUtils.host(url))
                    .setMessage(message)
                    .setPositiveButton("确定", (d, w) -> result.confirm())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
            return true;
        }

        @Override
        public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
            new MaterialAlertDialogBuilder(BrowserActivity.this)
                    .setTitle(UrlUtils.host(url))
                    .setMessage(message)
                    .setPositiveButton("确定", (d, w) -> result.confirm())
                    .setNegativeButton("取消", (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
            return true;
        }

        @Override
        public boolean onJsPrompt(WebView view, String url, String message, String defaultValue,
                                  final JsPromptResult result) {
            final EditText input = new EditText(BrowserActivity.this);
            input.setText(defaultValue == null ? "" : defaultValue);
            input.setSingleLine(false);
            input.setPadding(dp(20), dp(8), dp(20), dp(8));
            new MaterialAlertDialogBuilder(BrowserActivity.this)
                    .setTitle(message == null || message.isEmpty()
                            ? UrlUtils.host(url) : message)
                    .setView(input)
                    .setPositiveButton("确定", (d, w) -> result.confirm(input.getText().toString()))
                    .setNegativeButton("取消", (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel())
                    .show();
            return true;
        }
    }

    @android.annotation.TargetApi(21)
    private class HChrome21 extends HChrome {
        HChrome21(WebView view) {
            super(view);
        }

        @Override
        public void onPermissionRequest(final PermissionRequest request) {
            Uri originUri = request.getOrigin();
            final String host = originUri == null ? "" : UrlUtils.host(originUri.toString());
            String[] resources = request.getResources();
            boolean video = false;
            boolean audio = false;
            for (String resource : resources) {
                if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) {
                    video = true;
                } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) {
                    audio = true;
                }
            }
            if (host.isEmpty() || (!video && !audio)) {
                denyPermissionRequest(request);
                return;
            }
            final boolean wantsVideo = video;
            final boolean wantsAudio = audio;
            final String type = video && audio ? "camera-microphone"
                    : video ? "camera" : "microphone";
            int mode = PermissionStore.mode(BrowserActivity.this, type, host);
            if (mode == PermissionStore.ALLOW) {
                grantMediaPermission(request, host, type, wantsVideo, wantsAudio, null);
                return;
            }
            if (mode == PermissionStore.DENY) {
                denyPermissionRequest(request);
                return;
            }
            String label = video && audio ? "相机和麦克风" : video ? "相机" : "麦克风";
            final boolean[] answered = {false};
            final GlassSheet sheet = newSheet();
            LinearLayout list = listOf(sheet);
            sheetTitle(list, label + "权限", host + " 想要使用你的" + label);
            sheetButtonRow(list, "仅本次", color(R.color.primary), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, type, "once");
                grantMediaPermission(request, host, type, wantsVideo, wantsAudio, null);
            });
            sheetButtonRow(list, "始终允许", color(R.color.primary), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, type, "allow");
                grantMediaPermission(request, host, type, wantsVideo, wantsAudio,
                        () -> PermissionStore.set(BrowserActivity.this, type, host,
                                PermissionStore.ALLOW));
            });
            sheetButtonRow(list, "拒绝", color(R.color.error), () -> {
                answered[0] = true;
                sheet.dismiss();
                recordSitePermission(hostView, host, type, "deny");
                PermissionStore.set(BrowserActivity.this, type, host, PermissionStore.DENY);
                denyPermissionRequest(request);
            });
            sheet.setOnDismissListener(d -> {
                if (!answered[0]) {
                    denyPermissionRequest(request);
                }
            });
            sheet.show();
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                         FileChooserParams params) {
            if (pendingFileCallback != null) {
                pendingFileCallback.onReceiveValue(null);
            }
            pendingFileCallback = callback;
            try {
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                List<String> mimes = new ArrayList<>();
                if (params != null) {
                    String[] accepts = params.getAcceptTypes();
                    if (accepts != null) {
                        for (String accept : accepts) {
                            String mime = mimeForAccept(accept);
                            if (mime != null && !mimes.contains(mime)) {
                                mimes.add(mime);
                            }
                        }
                    }
                }
                if (mimes.isEmpty()) {
                    intent.setType("*/*");
                } else if (mimes.size() == 1) {
                    intent.setType(mimes.get(0));
                } else {
                    intent.setType("*/*");
                    intent.putExtra(Intent.EXTRA_MIME_TYPES, mimes.toArray(new String[0]));
                }
                if (params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                startActivityForResult(Intent.createChooser(intent, "选择文件"), REQ_FILE_PICK);
                return true;
            } catch (Throwable t) {
                pendingFileCallback = null;
                callback.onReceiveValue(null);
                return false;
            }
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                      Message resultMsg) {
            if (!isDialog && !isUserGesture) {
                return false;
            }
            if (resultMsg == null) {
                return false;
            }
            Tab opener = tabFor(view);
            Tab tab = newEmptyTab(opener != null && opener.incognito);
            if (tab == null || tab.web == null) {
                return false;
            }
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(tab.web);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView window) {
            for (int i = 0; i < tabs.size(); i++) {
                if (tabs.get(i).web == window) {
                    closeTab(i, true);
                    return;
                }
            }
        }
    }

    private void grantLocation(final String origin,
                               final GeolocationPermissions.Callback callback,
                               final Runnable persist) {
        Runnable grant = () -> {
            if (persist != null) {
                persist.run();
            }
            try {
                callback.invoke(origin, true, false);
            } catch (Throwable ignored) {
            }
        };
        if (Build.VERSION.SDK_INT < 23
                || hasRuntimePermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            grant.run();
            return;
        }
        pendingPermGrant = grant;
        pendingPermDeny = () -> {
            try {
                callback.invoke(origin, false, false);
            } catch (Throwable ignored) {
            }
        };
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_PERM_LOCATION);
    }

    private void grantMediaPermission(final PermissionRequest request, final String host,
                                      final String type, final boolean video, final boolean audio,
                                      final Runnable persist) {
        Runnable grant = () -> {
            if (persist != null) {
                persist.run();
            }
            try {
                request.grant(request.getResources());
            } catch (Throwable ignored) {
            }
        };
        List<String> missing = new ArrayList<>();
        if (video && !hasRuntimePermission(Manifest.permission.CAMERA)) {
            missing.add(Manifest.permission.CAMERA);
        }
        if (audio && !hasRuntimePermission(Manifest.permission.RECORD_AUDIO)) {
            missing.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT < 23 || missing.isEmpty()) {
            grant.run();
            return;
        }
        pendingPermGrant = grant;
        pendingPermDeny = () -> denyPermissionRequest(request);
        requestPermissions(missing.toArray(new String[0]), REQ_PERM_MEDIA);
    }

    private void denyPermissionRequest(PermissionRequest request) {
        try {
            request.deny();
        } catch (Throwable ignored) {
        }
    }

    private boolean hasRuntimePermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void recordSitePermission(WebView view, String host, String type, String decision) {
        Tab tab = view == null ? null : tabFor(view);
        if (tab != null && tab.incognito) {
            return;
        }
        PrivacyStats.recordPermission(host, type, decision);
    }

    private Intent fileIntent() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        return intent;
    }
}
