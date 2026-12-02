package com.h.browser.ext;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.JavascriptInterface;

import com.h.browser.core.BrowserActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Map;

public class ExtensionBridge {

    private final Context context;

    public ExtensionBridge(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences sp(String id) {
        return context.getSharedPreferences("h_ext_store_" + id, Context.MODE_PRIVATE);
    }

    @JavascriptInterface
    public String storageGet(String id, String keysJson) {
        JSONObject out = new JSONObject();
        try {
            SharedPreferences preferences = sp(id);
            if (keysJson == null || "null".equals(keysJson)) {
                for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
                    out.put(entry.getKey(), String.valueOf(entry.getValue()));
                }
            } else {
                JSONArray keys = new JSONArray(keysJson);
                for (int i = 0; i < keys.length(); i++) {
                    String key = keys.optString(i);
                    if (preferences.contains(key)) {
                        out.put(key, preferences.getString(key, ""));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out.toString();
    }

    @JavascriptInterface
    public void storageSet(String id, String valuesJson) {
        try {
            JSONObject values = new JSONObject(valuesJson);
            SharedPreferences.Editor editor = sp(id).edit();
            java.util.Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                editor.putString(key, values.optString(key));
            }
            editor.apply();
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void storageRemove(String id, String keysJson) {
        try {
            JSONArray keys = new JSONArray(keysJson);
            SharedPreferences.Editor editor = sp(id).edit();
            for (int i = 0; i < keys.length(); i++) {
                editor.remove(keys.optString(i));
            }
            editor.apply();
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void openTab(String url) {
        // 只允许打开真正的网页地址，挡住 javascript:/file:/intent: 这类投递
        String scheme = url == null ? "" : Uri.parse(url).getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return;
        }
        try {
            Intent intent = new Intent(context, BrowserActivity.class);
            intent.setAction(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            intent.putExtra("new_tab", true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    @JavascriptInterface
    public void openOptions(String id) {
        openPage(id, false);
    }

    @JavascriptInterface
    public void openPopup(String id) {
        openPage(id, true);
    }

    private void openPage(String id, boolean popup) {
        try {
            Intent intent = new Intent(context, PopupActivity.class);
            intent.putExtra("ext_id", id);
            intent.putExtra("popup", popup);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }
}
