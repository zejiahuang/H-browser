package com.h.browser.i18n;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Build;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.h.browser.data.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 运行时词典：中文原文 -> 英文。语言为英文时把界面上的静态文案就地替换，
 * 未命中词条时回退中文，不需要逐条改造硬编码字符串。
 */
public final class L {

    private static final String ASSET = "i18n/en.json";

    private static Map<String, String> strings = new LinkedHashMap<>();
    private static List<String[]> fragments = new ArrayList<>();
    private static boolean english;
    private static boolean loaded;

    private L() {
    }

    public static void init(Context context) {
        english = pickEnglish(context);
        if (english && !loaded) {
            load(context.getApplicationContext());
        }
    }

    /** 切换语言后刷新内存状态。 */
    public static void refresh(Context context) {
        loaded = false;
        strings = new LinkedHashMap<>();
        fragments = new ArrayList<>();
        init(context);
    }

    public static boolean isEnglish() {
        return english;
    }

    private static boolean pickEnglish(Context context) {
        String language = Prefs.get().getString("language", "system");
        if ("en".equals(language)) {
            return true;
        }
        if ("zh".equals(language)) {
            return false;
        }
        Locale locale = localeOf(context);
        return locale != null && !"zh".equals(locale.getLanguage());
    }

    private static Locale localeOf(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return context.getResources().getConfiguration().getLocales().get(0);
        }
        return context.getResources().getConfiguration().locale;
    }

    private static synchronized void load(Context context) {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            AssetManager assets = context.getAssets();
            InputStream in = assets.open(ASSET);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            in.close();
            JSONObject root = new JSONObject(new String(out.toByteArray(), "UTF-8"));
            JSONObject table = root.optJSONObject("strings");
            if (table != null) {
                java.util.Iterator<String> keys = table.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    strings.put(key, table.optString(key, key));
                }
            }
            JSONArray pairs = root.optJSONArray("fragments");
            if (pairs != null) {
                for (int i = 0; i < pairs.length(); i++) {
                    JSONArray pair = pairs.optJSONArray(i);
                    if (pair == null || pair.length() < 2) {
                        continue;
                    }
                    String from = pair.optString(0, "");
                    String to = pair.optString(1, "");
                    if (!from.isEmpty()) {
                        fragments.add(new String[]{from, to});
                    }
                }
                Collections.sort(fragments, new Comparator<String[]>() {
                    @Override
                    public int compare(String[] a, String[] b) {
                        return b[0].length() - a[0].length();
                    }
                });
            }
        } catch (Exception ignored) {
            // 词典缺失时保持中文原文。
        }
    }

    public static String t(String zh) {
        if (zh == null || zh.isEmpty() || !english || !loaded) {
            return zh;
        }
        String hit = strings.get(zh);
        if (hit != null) {
            return hit;
        }
        if (fragments.isEmpty() || !containsChinese(zh)) {
            return zh;
        }
        String result = zh;
        for (String[] pair : fragments) {
            if (result.contains(pair[0])) {
                result = result.replace(pair[0], pair[1]);
            }
        }
        return result;
    }

    public static String t(String zh, Object... args) {
        String text = t(zh);
        if (text == null || args == null || args.length == 0) {
            return text;
        }
        try {
            return String.format(Locale.getDefault(), text, args);
        } catch (Exception ignored) {
            return text;
        }
    }

    public static String[] tAll(String[] values) {
        if (values == null) {
            return null;
        }
        for (int i = 0; i < values.length; i++) {
            values[i] = t(values[i]);
        }
        return values;
    }

    private static boolean containsChinese(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) {
                return true;
            }
        }
        return false;
    }

    /** 递归翻译 View 树中的静态文本、提示与无障碍描述。 */
    public static void localize(View view) {
        if (!english || view == null) {
            return;
        }
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            CharSequence value = text.getText();
            if (!TextUtils.isEmpty(value) && !(view instanceof android.widget.EditText)) {
                String translated = t(value.toString());
                if (!translated.contentEquals(value)) {
                    text.setText(translated);
                }
            }
            CharSequence hint = text.getHint();
            if (!TextUtils.isEmpty(hint)) {
                String translated = t(hint.toString());
                if (!translated.contentEquals(hint)) {
                    text.setHint(translated);
                }
            }
            CharSequence description = text.getContentDescription();
            if (!TextUtils.isEmpty(description)) {
                String translated = t(description.toString());
                if (!translated.contentEquals(description)) {
                    text.setContentDescription(translated);
                }
            }
        } else {
            CharSequence description = view.getContentDescription();
            if (!TextUtils.isEmpty(description)) {
                String translated = t(description.toString());
                if (!translated.contentEquals(description)) {
                    view.setContentDescription(translated);
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                localize(group.getChildAt(i));
            }
        }
    }

    public static void localize(Menu menu) {
        if (menu == null) {
            return;
        }
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            CharSequence title = item.getTitle();
            if (!TextUtils.isEmpty(title)) {
                String translated = t(title.toString());
                if (!translated.contentEquals(title)) {
                    item.setTitle(translated);
                }
            }
        }
    }
}
