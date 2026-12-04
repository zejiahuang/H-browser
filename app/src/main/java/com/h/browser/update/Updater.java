package com.h.browser.update;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.BuildConfig;
import com.h.browser.data.Prefs;
import com.h.browser.download.DownloadActivity;
import com.h.browser.download.Downloader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 应用内更新：读取 GitHub Releases 的最新版本，与当前版本比较，
 * 有新版本时弹出更新对话框并交给下载管理器下载安装包。
 */
public final class Updater {

    private static final String API =
            "https://api.github.com/repos/zejiahuang/H-browser/releases/latest";
    private static final String RELEASES =
            "https://github.com/zejiahuang/H-browser/releases/latest";
    /**
     * 依次尝试的接口地址：{代理前缀, 地址}。
     * GitHub 域名在部分网络下不可达，失败时改走公共加速代理。
     */
    private static final String[][] SOURCES = {
            {"", API},
            {"https://gh-proxy.com/", API},
            {"https://ghproxy.net/", API}
    };
    private static final String APK_MIME = "application/vnd.android.package-archive";
    /** 自动检查节流：24 小时。 */
    private static final long CHECK_INTERVAL = 24L * 60 * 60 * 1000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean checking;
    private static boolean dialogShowing;

    private Updater() {
    }

    /** 一条更新信息。 */
    public static final class Update {
        public final String version;
        public final String notes;
        public final String apkUrl;
        public final String pageUrl;

        Update(String version, String notes, String apkUrl, String pageUrl) {
            this.version = version;
            this.notes = notes;
            this.apkUrl = apkUrl;
            this.pageUrl = pageUrl;
        }
    }

    /** 当前安装的版本号。 */
    public static String currentVersion() {
        String name = BuildConfig.VERSION_NAME;
        return name == null || name.isEmpty() ? "0" : name;
    }

    /** 启动后的自动检查：受开关、「本次跳过」与 24 小时节流约束。 */
    public static void autoCheck(Activity activity) {
        if (activity == null || activity.isFinishing() || !Prefs.updateAuto()) {
            return;
        }
        if (System.currentTimeMillis() - Prefs.updateLastCheck() < CHECK_INTERVAL) {
            return;
        }
        check(activity, false);
    }

    /** 检查更新；manual 为 true 时会提示「正在检查」与「已是最新」。 */
    public static void check(final Activity activity, final boolean manual) {
        if (activity == null || activity.isFinishing() || checking) {
            return;
        }
        checking = true;
        if (manual) {
            Toast.makeText(activity, "正在检查更新…", Toast.LENGTH_SHORT).show();
        }
        new Thread(() -> {
            Update found = null;
            String error = null;
            try {
                String[] hit = fetchLatest();
                JSONObject json = new JSONObject(hit[1]);
                String version = normalize(json.optString("tag_name", ""));
                if (version.isEmpty()) {
                    throw new IllegalStateException("缺少版本号");
                }
                if (compare(version, currentVersion()) > 0) {
                    found = new Update(version, json.optString("body", ""),
                            apkUrl(json, hit[0]), hit[0] + RELEASES);
                }
            } catch (Throwable t) {
                error = t.getMessage() == null ? "网络不可用" : t.getMessage();
            }
            Prefs.setUpdateLastCheck(System.currentTimeMillis());
            final Update result = found;
            final String message = error;
            MAIN.post(() -> {
                checking = false;
                if (activity.isFinishing()) {
                    return;
                }
                if (message != null) {
                    if (manual) {
                        Toast.makeText(activity, "检查更新失败：" + message,
                                Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (result == null) {
                    if (manual) {
                        Toast.makeText(activity, "已是最新版本 " + currentVersion(),
                                Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (!manual && result.version.equals(Prefs.updateSkipVersion())) {
                    return;
                }
                showDialog(activity, result, !manual);
            });
        }, "update-check").start();
    }

    /** 更新对话框：白卡样式，含更新说明与「去下载」。 */
    private static void showDialog(final Activity activity, final Update update,
                                   final boolean auto) {
        if (dialogShowing || activity.isFinishing()) {
            return;
        }
        StringBuilder body = new StringBuilder();
        body.append("当前版本 ").append(currentVersion())
                .append(" → 最新版本 ").append(update.version);
        String notes = update.notes == null ? "" : update.notes.trim();
        if (!notes.isEmpty()) {
            if (notes.length() > 1500) {
                notes = notes.substring(0, 1500) + "…";
            }
            body.append("\n\n").append(notes);
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle("发现新版本 " + update.version)
                .setMessage(body.toString())
                .setPositiveButton("去下载", (dialog, which) -> download(activity, update))
                .setNegativeButton("取消", null);
        if (auto) {
            builder.setNeutralButton("本次跳过",
                    (dialog, which) -> Prefs.setUpdateSkipVersion(update.version));
        }
        AlertDialog dialog = builder.create();
        dialogShowing = true;
        dialog.setOnDismissListener(d -> dialogShowing = false);
        dialog.show();
    }

    /** 交给下载管理器下载 APK，并打开下载页方便安装。 */
    private static void download(Activity activity, Update update) {
        if (update.apkUrl == null || update.apkUrl.isEmpty()) {
            openPage(activity, update.pageUrl);
            return;
        }
        String name = "H-browser-" + update.version + ".apk";
        long id = Downloader.enqueue(activity, update.apkUrl, null,
                "attachment; filename=\"" + name + "\"", APK_MIME);
        if (id <= 0) {
            openPage(activity, update.pageUrl);
            return;
        }
        try {
            activity.startActivity(new Intent(activity, DownloadActivity.class));
        } catch (Throwable ignored) {
        }
    }

    private static void openPage(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Toast.makeText(activity, "打开发布页失败，请手动访问 " + RELEASES,
                    Toast.LENGTH_LONG).show();
        }
    }

    /** 从发布资产里挑出 APK 链接；走代理时把下载地址也加前缀。 */
    private static String apkUrl(JSONObject release, String proxy) {
        JSONArray assets = release.optJSONArray("assets");
        if (assets == null) {
            return "";
        }
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            String name = asset.optString("name", "");
            String url = asset.optString("browser_download_url", "");
            if (name.endsWith(".apk") && !url.isEmpty()) {
                return proxy.isEmpty() ? url : proxy + url;
            }
        }
        return "";
    }

    /** 按顺序请求接口，返回 {代理前缀, JSON}。 */
    private static String[] fetchLatest() throws Exception {
        Exception last = null;
        for (String[] source : SOURCES) {
            String url = source[0] + source[1];
            try {
                String body = fetch(url);
                return new String[]{source[0], body};
            } catch (Exception e) {
                last = e;
            }
        }
        throw last == null ? new IllegalStateException("网络不可用") : last;
    }

    /** 版本号比较：按点分段取数字，缺失位补 0。 */
    static int compare(String left, String right) {
        String[] a = normalize(left).split("\\.");
        String[] b = normalize(right).split("\\.");
        int size = Math.max(a.length, b.length);
        for (int i = 0; i < size; i++) {
            int x = i < a.length ? number(a[i]) : 0;
            int y = i < b.length ? number(b[i]) : 0;
            if (x != y) {
                return x > y ? 1 : -1;
            }
        }
        return 0;
    }

    private static String normalize(String version) {
        String value = version == null ? "" : version.trim();
        while (value.startsWith("v") || value.startsWith("V")) {
            value = value.substring(1);
        }
        return value;
    }

    private static int number(String part) {
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else {
                break;
            }
        }
        if (digits.length() == 0) {
            return 0;
        }
        try {
            return Integer.parseInt(digits.toString());
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "H-browser/" + currentVersion());
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            int code = conn.getResponseCode();
            if (code / 100 != 2) {
                throw new IllegalStateException("HTTP " + code);
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) {
                buffer.write(chunk, 0, n);
                if (buffer.size() > 512 * 1024) {
                    break;
                }
            }
            in.close();
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
