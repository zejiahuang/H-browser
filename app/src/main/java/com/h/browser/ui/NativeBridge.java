package com.h.browser.ui;

import android.webkit.JavascriptInterface;

import androidx.appcompat.app.AppCompatDelegate;

import com.h.browser.adblock.AdBlock;
import com.h.browser.core.BrowserActivity;
import com.h.browser.data.Db;
import com.h.browser.data.Prefs;
import com.h.browser.widget.BaseSearchWidget;
public class NativeBridge {

    private final BrowserActivity activity;

    public NativeBridge(BrowserActivity activity) {
        this.activity = activity;
    }

    private boolean trusted() {
        return activity.currentPageInternal();
    }

    @JavascriptInterface
    public void search(final String query) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.search(query));
    }

    @JavascriptInterface
    public void openUrl(final String url) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.openUrl(url, false));
    }

    @JavascriptInterface
    public void newTab(final String url) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.openUrl(url, true));
    }

    @JavascriptInterface
    public void deleteBookmark(final long id) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db db = Db.get(activity);
            final Db.Item item = db.bookmark(id);
            db.removeBookmark(id);
            if (item == null) {
                return;
            }
            activity.runOnUiThread(() -> UndoBar.show(activity,
                    "已删除书签「" + label(item) + "」", "撤销", () -> new Thread(() -> {
                        Db.get(activity).addBookmark(item.title, item.url, item.folder);
                        activity.runOnUiThread(activity::reloadInternal);
                    }).start()));
        }).start();
    }

    @JavascriptInterface
    public void deleteHistory(final long id) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db db = Db.get(activity);
            final Db.Item item = db.historyItem(id);
            db.removeHistory(id);
            activity.runOnUiThread(activity::reloadInternal);
            if (item == null) {
                return;
            }
            activity.runOnUiThread(() -> UndoBar.show(activity,
                    "已删除浏览记录", "撤销", () -> new Thread(() -> {
                        Db.get(activity).addHistoryAt(item.title, item.url, item.time);
                        activity.runOnUiThread(activity::reloadInternal);
                    }).start()));
        }).start();
    }

    private static String label(Db.Item item) {
        return item.title == null || item.title.isEmpty() ? item.url : item.title;
    }

    @JavascriptInterface
    public void addFolder(final String name, final long parent) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db.get(activity).addFolder(name, parent);
            activity.runOnUiThread(activity::reloadInternal);
        }).start();
    }

    @JavascriptInterface
    public void renameFolder(final long id, final String name) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db.get(activity).renameFolder(id, name);
            activity.runOnUiThread(activity::reloadInternal);
        }).start();
    }

    @JavascriptInterface
    public void deleteFolder(final long id) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db.get(activity).deleteFolder(id);
            activity.runOnUiThread(activity::reloadInternal);
        }).start();
    }

    @JavascriptInterface
    public void moveBookmark(final long id, final long folder) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db.get(activity).moveBookmark(id, folder);
            activity.runOnUiThread(activity::reloadInternal);
        }).start();
    }

    @JavascriptInterface
    public void renameBookmark(final long id, final String title) {
        if (!trusted()) {
            return;
        }
        new Thread(() -> {
            Db.get(activity).renameBookmark(id, title);
            activity.runOnUiThread(activity::reloadInternal);
        }).start();
    }

    @JavascriptInterface
    public void setSkin(final String id) {
        if (!trusted()) {
            return;
        }
        Prefs.setSkinId(id);
        activity.applySkin();
    }

    @JavascriptInterface
    public void clearHistory() {
        if (!trusted()) {
            return;
        }
        new Thread(() -> Db.get(activity).clearHistory()).start();
    }

    @JavascriptInterface
    public void clearLog() {
        if (!trusted()) {
            return;
        }
        AdBlock.clearLog();
    }

    @JavascriptInterface
    public void updateAdblock() {
        if (!trusted()) {
            return;
        }
        AdBlock.updateAll(activity, (ok, message) -> activity.runOnUiThread(() -> {
            activity.toast(message);
            activity.reloadInternal();
        }));
    }

    @JavascriptInterface
    public void saveAdRule(final String host, final String selector) {
        activity.runOnUiThread(() -> activity.saveAdRule(host, selector));
    }

    @JavascriptInterface
    public void showLinkMenu(final String link, final String image, final String selector) {
        activity.runOnUiThread(() -> activity.showLinkSheetFromPage(link, image, selector));
    }

    @JavascriptInterface
    public void setThemeMode(final int mode) {
        if (!trusted()) {
            return;
        }
        Prefs.get().edit().putInt("theme_mode", mode).apply();
        BaseSearchWidget.refresh(activity);
        activity.runOnUiThread(() -> {
            AppCompatDelegate.setDefaultNightMode(mode == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                    : mode == 2 ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
            activity.recreate();
        });
    }

    @JavascriptInterface
    public void setSearchEngine(final String template) {
        if (!trusted()) {
            return;
        }
        if (template != null && template.contains("%s")) {
            Prefs.setSearchEngine(template);
        }
    }

    @JavascriptInterface
    public void pickBookmarkFile() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::importBookmarksFile);
    }

    @JavascriptInterface
    public void exportBookmarks() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::exportBookmarksFile);
    }

    @JavascriptInterface
    public void exportHistory() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::exportHistoryFile);
    }

    @JavascriptInterface
    public void openSettings() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::openSettings);
    }

    @JavascriptInterface
    public void openDownloads() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::openDownloads);
    }

    /** 内页「离线页面」列表：按文件名打开保存在本地的离线网页。 */
    @JavascriptInterface
    public void openOffline(final String name) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.openOffline(name));
    }

    /** 内页「离线页面」编辑态：删除一个保存的离线网页。 */
    @JavascriptInterface
    public void deleteOffline(final String name) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.deleteOffline(name));
    }

    @JavascriptInterface
    public void openVault() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::openVault);
    }

    @JavascriptInterface
    public void openSync() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::openSync);
    }

    @JavascriptInterface
    public void startScan() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::startScan);
    }

    @JavascriptInterface
    public void readAloud() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::readAloud);
    }

    @JavascriptInterface
    public void reloadPage() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::reloadInternal);
    }

    /** 内页顶栏返回：退浏览器历史，没有历史时回主页。 */
    @JavascriptInterface
    public void back() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(activity::internalBack);
    }

    /** 内页「复制网址」。 */
    @JavascriptInterface
    public void copy(final String text) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.copyText(text));
    }

    /** 内页长按的轻触感。 */
    @JavascriptInterface
    public void haptic() {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> Haptics.tap(activity.getWindow().getDecorView()));
    }

    /** 主页：打开浏览器菜单 / 标签页。 */
    @JavascriptInterface
    public void openMenu() {
        if (!trusted()) {
            return;
        }
        activity.openPageMenu();
    }

    @JavascriptInterface
    public void openTabs() {
        if (!trusted()) {
            return;
        }
        activity.openPageTabs();
    }

    /** 主页长按宫格：原生快捷站点面板（新标签/无痕/固定/移除）。 */
    @JavascriptInterface
    public void siteMenu(final String url, final String title, final boolean pinned) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.showHomeSiteMenu(url, title, pinned));
    }

    @JavascriptInterface
    public void pinSite(final String url, final String title) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.pinHomeSite(url, title));
    }

    @JavascriptInterface
    public void removePin(final String url) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.removeHomeSite(url));
    }

    /** 主页搜索框联想：结果通过网页里的 window.__hSuggest 回传。 */
    @JavascriptInterface
    public void homeSuggest(final String query) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.homeSuggest(query));
    }

    /** 主页轻提示（编辑态点到非固定项时用）。 */
    @JavascriptInterface
    public void hint(final String text) {
        if (!trusted()) {
            return;
        }
        activity.runOnUiThread(() -> activity.toast(text));
    }
}
