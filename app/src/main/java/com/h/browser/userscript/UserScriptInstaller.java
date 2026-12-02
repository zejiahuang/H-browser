package com.h.browser.userscript;

import android.content.Context;

import com.h.browser.data.Prefs;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * 用户脚本安装支持：识别 .user.js 链接、拉取源码、解析元数据预览、安装。
 * 只读取元数据与源码文本，不执行脚本内容。
 */
public final class UserScriptInstaller {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    /** 拉取结果：error 为 0 表示成功。 */
    public static final class Fetched {
        public final String source;
        public final int error;

        private Fetched(String source, int error) {
            this.source = source;
            this.error = error;
        }
    }

    public static final int ERROR_NONE = 0;
    public static final int ERROR_NETWORK = 1;
    public static final int ERROR_TOO_LARGE = 2;

    private static final String DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36 H/0.1";

    private UserScriptInstaller() {
    }

    /** 去掉 query/hash 后以 .user.js 结尾（忽略大小写）。 */
    public static boolean isUserScriptUrl(String url) {
        if (url == null) {
            return false;
        }
        String clean = url.trim();
        int cut = clean.length();
        int query = clean.indexOf('?');
        int hash = clean.indexOf('#');
        if (query >= 0) {
            cut = Math.min(cut, query);
        }
        if (hash >= 0) {
            cut = Math.min(cut, hash);
        }
        return clean.substring(0, cut).toLowerCase(Locale.ROOT).endsWith(".user.js");
    }

    /** 后台线程拉取脚本源码，失败按错误码返回。 */
    public static Fetched fetch(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            String ua = userAgent();
            if (ua != null) {
                conn.setRequestProperty("User-Agent", ua);
            }
            if (conn.getResponseCode() / 100 != 2) {
                return new Fetched(null, ERROR_NETWORK);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            InputStream in = conn.getInputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_BYTES) {
                    in.close();
                    return new Fetched(null, ERROR_TOO_LARGE);
                }
            }
            in.close();
            return new Fetched(new String(out.toByteArray(), StandardCharsets.UTF_8), ERROR_NONE);
        } catch (Throwable t) {
            return new Fetched(null, ERROR_NETWORK);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static boolean looksLikeUserScript(String source) {
        return source != null && source.contains("==UserScript==")
                && source.contains("==/UserScript==");
    }

    public static UserScripts.Script previewSource(String source) {
        return UserScripts.preview(source);
    }

    /** 按安装地址查已安装脚本，用于显示「更新」。 */
    public static UserScripts.Script installedByUrl(String url) {
        if (url == null) {
            return null;
        }
        List<UserScripts.Script> scripts = UserScripts.list();
        for (UserScripts.Script script : scripts) {
            if (url.equals(script.installUrl)) {
                return script;
            }
        }
        return null;
    }

    /** 安装并记录来源，随后异步拉取 @require/@resource。 */
    public static UserScripts.Script install(Context context, String url, String source)
            throws Exception {
        UserScripts.Script script = UserScripts.install(context.getApplicationContext(), source);
        UserScripts.updateMeta(script.id, url, url);
        script.installUrl = url;
        final Context app = context.getApplicationContext();
        final UserScripts.Script target = script;
        new Thread(() -> UserScripts.downloadDependencies(app, target), "us-require").start();
        return script;
    }

    private static String userAgent() {
        int mode = Prefs.uaMode();
        if (mode == 1) {
            return DESKTOP_UA;
        }
        if (mode == 2 && !Prefs.customUa().isEmpty()) {
            return Prefs.customUa();
        }
        return null;
    }
}
