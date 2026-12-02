package com.h.browser.core;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bing 搜索联想：调用 osjson 接口取关键词建议。
 * 只在后台线程执行，结果由调用方切回主线程；失败时返回空列表，不影响本地建议。
 */
public final class SearchSuggest {

    /** 单次最多返回的联想词条数。 */
    private static final int MAX_ITEMS = 8;
    private static final String[] ENDPOINTS = {
            "https://api.bing.com/osjson.aspx?query=",
            "https://www.bing.com/osjson.aspx?query="
    };
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "h-suggest");
        thread.setDaemon(true);
        return thread;
    });

    /** 结果回调：items 不为 null，失败时为空列表。 */
    public interface Callback {
        void onResult(String query, List<String> items);
    }

    private SearchSuggest() {
    }

    public static void fetch(final String query, final Callback callback) {
        if (query == null || query.trim().isEmpty() || callback == null) {
            return;
        }
        final String key = query.trim();
        POOL.execute(() -> callback.onResult(key, request(key)));
    }

    private static List<String> request(String query) {
        List<String> out = new ArrayList<>();
        String encoded;
        try {
            encoded = URLEncoder.encode(query, "UTF-8");
        } catch (Exception e) {
            return out;
        }
        for (String endpoint : ENDPOINTS) {
            if (parse(get(endpoint + encoded + "&market=zh-CN"), out)) {
                break;
            }
            out.clear();
        }
        return out;
    }

    /** 解析 ["query",["a","b"]]；返回是否解析成功。 */
    private static boolean parse(String body, List<String> out) {
        if (body == null || body.trim().isEmpty()) {
            return false;
        }
        try {
            JSONArray list = new JSONArray(body).optJSONArray(1);
            if (list == null) {
                return false;
            }
            for (int i = 0; i < list.length() && out.size() < MAX_ITEMS; i++) {
                String term = list.optString(i, "").trim();
                if (!term.isEmpty() && !out.contains(term)) {
                    out.add(term);
                }
            }
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String get(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) "
                    + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36");
            conn.setRequestProperty("Accept", "application/json,text/javascript,*/*");
            if (conn.getResponseCode() / 100 != 2) {
                return null;
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) {
                buffer.write(chunk, 0, n);
                if (buffer.size() > 65536) {
                    break;
                }
            }
            in.close();
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable e) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
