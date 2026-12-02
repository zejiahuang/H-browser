package com.h.browser.theme;

import android.net.Uri;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 一个 CSS / JS 主题包的元数据与站点匹配规则。 */
public final class ThemePack {

    public String id;
    public String name = "";
    public String version = "";
    public String author = "";
    /** start 或 domready */
    public String runAt = "domready";
    public List<String> matches = new ArrayList<>();
    public List<String> exclude = new ArrayList<>();
    /** 本机全局自定义 CSS/JS（存储沿用 CustomTheme） */
    public boolean local;
    public boolean enabled = true;
    public boolean hasCss;
    public boolean hasJs;

    /** 生效范围说明，用于管理列表。 */
    public String scopeLabel() {
        if (matches.isEmpty()) {
            return exclude.isEmpty() ? "全部站点" : "全部站点 · 排除 " + exclude.size() + " 个";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < matches.size() && i < 3; i++) {
            if (i > 0) {
                out.append("、");
            }
            out.append(matches.get(i));
        }
        if (matches.size() > 3) {
            out.append(" 等 ").append(matches.size()).append(" 个");
        }
        return out.toString();
    }

    public String versionLabel() {
        return version == null || version.trim().isEmpty() ? "未标注版本" : "v" + version.trim();
    }

    public String authorLabel() {
        return author == null || author.trim().isEmpty() ? "未知作者" : author.trim();
    }

    /** 页面是否命中本包（matches 为空表示全部站点）。 */
    public boolean appliesTo(String url) {
        if (url == null) {
            return false;
        }
        String host = hostOf(url);
        if (host.isEmpty()) {
            return false;
        }
        for (String pattern : exclude) {
            if (hostHit(pattern, host)) {
                return false;
            }
        }
        if (matches.isEmpty()) {
            return true;
        }
        for (String pattern : matches) {
            if (hostHit(pattern, host)) {
                return true;
            }
        }
        return false;
    }

    public static String hostOf(String url) {
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (Throwable t) {
            return "";
        }
    }

    /** 支持 example.com（含子域）、*.example.com、* 三种写法。 */
    private static boolean hostHit(String pattern, String host) {
        if (pattern == null) {
            return false;
        }
        String value = pattern.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return false;
        }
        if (value.contains("://")) {
            value = hostOf(value);
            if (value.isEmpty()) {
                return false;
            }
        }
        int slash = value.indexOf('/');
        if (slash >= 0) {
            value = value.substring(0, slash);
        }
        if ("*".equals(value) || "*.*".equals(value)) {
            return true;
        }
        if (value.startsWith("*.")) {
            value = value.substring(2);
        }
        return host.equals(value) || host.endsWith("." + value);
    }
}
