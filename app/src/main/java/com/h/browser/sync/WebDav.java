package com.h.browser.sync;

import android.content.Context;
import android.util.Base64;

import com.h.browser.data.BackupArchive;
import com.h.browser.data.BackupCrypto;
import com.h.browser.data.Prefs;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class WebDav {

    public interface Callback {
        void done(boolean ok, String message);
    }

    /** 上传前下载的远端副本，便于人工对比与抢救。 */
    private static final String REMOTE_COPY = "dav-last.json";

    private WebDav() {
    }

    private static String endpoint() {
        String url = Prefs.davUrl().trim();
        if (url.isEmpty()) {
            return null;
        }
        if (url.endsWith("/")) {
            url = url + "h-browser-backup.json";
        }
        return url;
    }

    private static void auth(HttpURLConnection connection) {
        String user = Prefs.davUser();
        String pass = Prefs.davPass();
        if (user == null || user.isEmpty()) {
            return;
        }
        String token = Base64.encodeToString((user + ":" + pass).getBytes(StandardCharsets.UTF_8),
                Base64.NO_WRAP);
        connection.setRequestProperty("Authorization", "Basic " + token);
    }

    /** GET 远端文本；404 返回 null。 */
    private static String fetch(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setRequestMethod("GET");
            auth(connection);
            int code = connection.getResponseCode();
            if (code == 404) {
                return null;
            }
            if (code >= 400) {
                throw new IllegalStateException("HTTP " + code);
            }
            InputStream in = connection.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            in.close();
            return new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
        } finally {
            connection.disconnect();
        }
    }

    private static int countBookmarks(String text) {
        if (text == null || text.isEmpty() || BackupCrypto.isEncrypted(text)) {
            return -1;
        }
        try {
            JSONObject root = new JSONObject(text);
            return root.optJSONArray("bookmarks") == null
                    ? 0 : root.optJSONArray("bookmarks").length();
        } catch (Throwable t) {
            return -1;
        }
    }

    private static void keepRemoteCopy(Context context, String text) {
        try {
            File dir = new File(context.getCacheDir(), "dav");
            if (!dir.exists() && !dir.mkdirs()) {
                return;
            }
            FileOutputStream out = new FileOutputStream(new File(dir, REMOTE_COPY));
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Throwable ignored) {
        }
    }

    public static void backup(final Context context, final Callback callback) {
        final String url = endpoint();
        if (url == null) {
            callback.done(false, "请先填写 WebDAV 地址");
            return;
        }
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                JSONObject root = BackupArchive.encode(app);
                int bookmarkCount = root.optJSONArray("bookmarks") == null
                        ? 0 : root.optJSONArray("bookmarks").length();

                String previous = null;
                try {
                    previous = fetch(url);
                } catch (Throwable ignored) {
                }
                int remoteCount = countBookmarks(previous);
                if (previous != null && !previous.isEmpty()) {
                    keepRemoteCopy(app, previous);
                }

                String json = root.toString();
                String pass = Prefs.davBackupPass();
                boolean encrypted = pass != null && !pass.isEmpty();
                byte[] body = (encrypted ? BackupCrypto.encrypt(json, pass) : json)
                        .getBytes(StandardCharsets.UTF_8);

                HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
                try {
                    connection.setConnectTimeout(20000);
                    connection.setReadTimeout(30000);
                    connection.setRequestMethod("PUT");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type",
                            encrypted ? "text/plain; charset=utf-8" : "application/json; charset=utf-8");
                    auth(connection);
                    OutputStream out = connection.getOutputStream();
                    out.write(body);
                    out.close();
                    int code = connection.getResponseCode();
                    if (code < 200 || code >= 300) {
                        callback.done(false, "备份失败：HTTP " + code);
                        return;
                    }
                } finally {
                    connection.disconnect();
                }

                boolean verified;
                try {
                    String after = fetch(url);
                    verified = after != null
                            && after.getBytes(StandardCharsets.UTF_8).length == body.length;
                } catch (Throwable t) {
                    verified = false;
                }

                StringBuilder message = new StringBuilder("备份完成（本地 ").append(bookmarkCount)
                        .append(" 个书签");
                if (remoteCount >= 0) {
                    message.append("，覆盖云端 ").append(remoteCount).append(" 个");
                } else if (previous != null && !previous.isEmpty()) {
                    message.append("，覆盖云端已加密备份");
                }
                if (encrypted) {
                    message.append("，已加密");
                }
                message.append(verified ? "，已校验" : "，未能校验");
                message.append("）");
                callback.done(true, message.toString());
            } catch (Throwable t) {
                callback.done(false, "备份失败：" + describe(t));
            }
        }, "dav-backup").start();
    }

    public static void restore(final Context context, final Callback callback) {
        final String url = endpoint();
        if (url == null) {
            callback.done(false, "请先填写 WebDAV 地址");
            return;
        }
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                String text = fetch(url);
                if (text == null) {
                    callback.done(false, "云端还没有备份文件");
                    return;
                }
                if (text.isEmpty()) {
                    callback.done(false, "云端备份为空");
                    return;
                }
                if (BackupCrypto.isEncrypted(text)) {
                    String pass = Prefs.davBackupPass();
                    if (pass == null || pass.isEmpty()) {
                        callback.done(false, "该备份已加密，请填写备份口令后重试");
                        return;
                    }
                    try {
                        text = BackupCrypto.decrypt(text, pass);
                    } catch (Throwable t) {
                        callback.done(false, "解密失败：口令错误或文件已损坏");
                        return;
                    }
                }
                keepRemoteCopy(app, text);
                BackupArchive.Summary summary = BackupArchive.restore(app, new JSONObject(text));
                callback.done(true, "恢复完成（" + summary.message() + "）");
            } catch (Throwable t) {
                callback.done(false, "恢复失败：" + describe(t));
            }
        }, "dav-restore").start();
    }

    private static String describe(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isEmpty() ? t.toString() : message;
    }
}
