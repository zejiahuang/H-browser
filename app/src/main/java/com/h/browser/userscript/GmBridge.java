package com.h.browser.userscript;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.core.app.NotificationCompat;

import com.h.browser.core.BrowserActivity;
import com.h.browser.download.Downloader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class GmBridge {

    private static final String CHANNEL = "userscript";

    private final Context context;
    private final WebView webView;
    private String allowedUrl;
    private java.util.Set<String> allowedIds = java.util.Collections.emptySet();

    public GmBridge(Context context, WebView webView) {
        this.context = context.getApplicationContext();
        this.webView = webView;
    }

    /**
     * HGM 是所有网页都能调用的 JS 接口，必须确认当前页面确实被某个已启用脚本匹配，
     * 否则任意站点都能借它发跨站请求、写存储或伪造通知。
     */
    private synchronized boolean allowed(String id) {
        if (id == null || webView == null) {
            return false;
        }
        String url = webView.getUrl();
        if (url == null) {
            return false;
        }
        if (!url.equals(allowedUrl)) {
            java.util.Set<String> ids = new java.util.HashSet<>();
            try {
                for (UserScripts.Script script : UserScripts.list()) {
                    if (UserScripts.isEnabled(script.id) && UserScripts.matches(script, url)) {
                        ids.add(script.id);
                    }
                }
            } catch (Throwable ignored) {
            }
            allowedIds = ids;
            allowedUrl = url;
        }
        return allowedIds.contains(id);
    }

    @JavascriptInterface
    public void setValue(String id, String key, String value) {
        if (!allowed(id)) {
            return;
        }
        UserScripts.storage(context, id).edit().putString(key, value).apply();
    }

    @JavascriptInterface
    public String getValue(String id, String key) {
        if (!allowed(id)) {
            return null;
        }
        return UserScripts.storage(context, id).getString(key, null);
    }

    @JavascriptInterface
    public void deleteValue(String id, String key) {
        if (!allowed(id)) {
            return;
        }
        UserScripts.storage(context, id).edit().remove(key).apply();
    }

    @JavascriptInterface
    public String listValues(String id) {
        if (!allowed(id)) {
            return "[]";
        }
        JSONArray out = new JSONArray();
        for (String key : UserScripts.storage(context, id).getAll().keySet()) {
            out.put(key);
        }
        return out.toString();
    }

    @JavascriptInterface
    public void addStyle(String id, final String css) {
        if (!allowed(id)) {
            return;
        }
        final String js = "(function(){var s=document.createElement('style');s.textContent="
                + JSONObject.quote(css) + ";(document.head||document.documentElement).appendChild(s);})();";
        webView.post(() -> webView.evaluateJavascript(js, null));
    }

    @JavascriptInterface
    public void xhr(final String id, final String rid, final String method, final String url,
                    final String headersJson, final String data, final int timeout) {
        if (!allowed(id)) {
            return;
        }
        // 只允许 http/https，避免把 file:/content: 交给网络栈
        String scheme = url == null ? "" : Uri.parse(url).getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return;
        }
        new Thread(() -> {
            int status = 0;
            String text = "";
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(Math.max(1000, timeout));
                conn.setReadTimeout(Math.max(1000, timeout * 2));
                conn.setRequestMethod(method == null || method.isEmpty() ? "GET" : method);
                try {
                    JSONObject headers = new JSONObject(headersJson == null ? "{}" : headersJson);
                    java.util.Iterator<String> keys = headers.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        conn.setRequestProperty(key, headers.optString(key));
                    }
                } catch (Throwable ignored) {
                }
                if (data != null && !data.isEmpty() && !"GET".equalsIgnoreCase(method)) {
                    conn.setDoOutput(true);
                    conn.getOutputStream().write(data.getBytes(StandardCharsets.UTF_8));
                }
                status = conn.getResponseCode();
                InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (in != null) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        out.write(buffer, 0, n);
                        if (out.size() > 4 * 1024 * 1024) {
                            break;
                        }
                    }
                    in.close();
                    text = new String(out.toByteArray(), StandardCharsets.UTF_8);
                }
            } catch (Throwable t) {
                text = "error: " + t.getMessage();
            }
            final int finalStatus = status;
            final String finalText = text;
            final String js = "(function(){var f=(window.__HGM_CB||{})[" + JSONObject.quote(rid) + "];if(f){f("
                    + finalStatus + "," + JSONObject.quote(finalText) + ");delete window.__HGM_CB["
                    + JSONObject.quote(rid) + "];}})();";
            webView.post(() -> webView.evaluateJavascript(js, null));
        }, "gm-xhr").start();
    }

    @JavascriptInterface
    public void notify(String id, String title, String text, String url) {
        if (!allowed(id)) {
            return;
        }
        try {
            NotificationManager manager = (NotificationManager) context.getSystemService(
                    Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                return;
            }
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                        "用户脚本", NotificationManager.IMPORTANCE_DEFAULT));
            }
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title == null || title.isEmpty() ? "用户脚本" : title)
                    .setContentText(text == null ? "" : text)
                    .setAutoCancel(true);
            if (url != null && !url.isEmpty()) {
                Intent intent = new Intent(context, BrowserActivity.class);
                intent.setAction(Intent.ACTION_VIEW);
                intent.setData(Uri.parse(url));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 23) {
                    flags |= PendingIntent.FLAG_IMMUTABLE;
                }
                builder.setContentIntent(PendingIntent.getActivity(context, 0, intent, flags));
            }
            manager.notify(Math.abs((id + title).hashCode()), builder.build());
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void openTab(String id, String url, boolean active) {
        if (!allowed(id)) {
            return;
        }
        // 与扩展桥保持一致：只允许打开真正的网页地址
        String scheme = url == null ? "" : Uri.parse(url).getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return;
        }
        try {
            Intent intent = new Intent(context, BrowserActivity.class);
            intent.setAction(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            intent.putExtra("new_tab", active);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void download(String id, String url, String name) {
        if (!allowed(id)) {
            return;
        }
        try {
            Downloader.enqueue(context, url, null,
                    name == null || name.isEmpty() ? "" : "attachment; filename=\"" + name + "\"",
                    "");
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void copy(String id, String text) {
        if (!allowed(id)) {
            return;
        }
        try {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(
                    Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("userscript", text));
            }
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void menuRegister(String id, String cmdId, String label) {
        if (!allowed(id)) {
            return;
        }
        UserScripts.registerCommand(id, cmdId, label);
    }

    @JavascriptInterface
    public void menuUnregister(String id, String cmdId) {
        if (!allowed(id)) {
            return;
        }
        UserScripts.unregisterCommand(id, cmdId);
    }

    @JavascriptInterface
    public String resourceText(String id, String name) {
        if (!allowed(id)) {
            return "";
        }
        File file = UserScripts.resourceFile(id, name);
        if (file == null || !file.isFile()) {
            return "";
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            java.io.FileInputStream in = new java.io.FileInputStream(file);
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            in.close();
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    @JavascriptInterface
    public String resourceUrl(String id, String name) {
        if (!allowed(id)) {
            return "";
        }
        File file = UserScripts.resourceFile(id, name);
        if (file == null || !file.isFile()) {
            return "";
        }
        try {
            byte[] bytes = new byte[(int) file.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(file);
            int read = in.read(bytes);
            in.close();
            String mime = guessMime(name);
            return "data:" + mime + ";base64,"
                    + Base64.encodeToString(bytes, 0, Math.max(0, read), Base64.NO_WRAP);
        } catch (Throwable t) {
            return "";
        }
    }

    private static String guessMime(String name) {
        String lower = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".gif")) {
            return "image/gif";
        }
        if (lower.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (lower.endsWith(".css")) {
            return "text/css";
        }
        if (lower.endsWith(".js")) {
            return "application/javascript";
        }
        return "text/plain";
    }
}
