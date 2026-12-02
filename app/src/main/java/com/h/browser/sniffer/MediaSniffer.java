package com.h.browser.sniffer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public final class MediaSniffer {

    private static final LinkedHashSet<String> URLS = new LinkedHashSet<>();
    private static final int CAPACITY = 200;

    private MediaSniffer() {
    }

    public static synchronized void add(String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        String key = pathOf(url);
        String duplicate = null;
        for (String existing : URLS) {
            if (pathOf(existing).equals(key)) {
                duplicate = existing;
                break;
            }
        }
        if (duplicate != null) {
            URLS.remove(duplicate);
        }
        URLS.add(url);
        while (URLS.size() > CAPACITY) {
            String first = URLS.iterator().next();
            URLS.remove(first);
        }
    }

    private static String pathOf(String url) {
        int cut = url.length();
        int question = url.indexOf('?');
        if (question >= 0) {
            cut = question;
        }
        int hash = url.indexOf('#');
        if (hash >= 0 && hash < cut) {
            cut = hash;
        }
        return url.substring(0, cut);
    }

    public static synchronized List<String> list() {
        return new ArrayList<>(URLS);
    }

    public static synchronized void clear() {
        URLS.clear();
    }
}
