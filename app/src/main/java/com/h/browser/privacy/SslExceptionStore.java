package com.h.browser.privacy;

import android.net.http.SslCertificate;
import android.net.http.SslError;

import org.json.JSONObject;

import com.h.browser.data.Prefs;

import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SslExceptionStore {

    private static final String KEY = "ssl_exceptions";

    private static final Map<String, Entry> NORMAL = new HashMap<>();
    private static final Map<String, Entry> INCOGNITO = new HashMap<>();
    private static boolean loaded;

    private SslExceptionStore() {
    }

    private static final class Entry {
        final String fingerprint;
        final int errorMask;

        Entry(String fingerprint, int errorMask) {
            this.fingerprint = fingerprint;
            this.errorMask = errorMask;
        }
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Prefs.get() == null) {
                return;
            }
            String raw = Prefs.get().getString(KEY, "");
            if (raw == null || raw.isEmpty()) {
                return;
            }
            JSONObject root = new JSONObject(raw);
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String host = keys.next();
                JSONObject value = root.optJSONObject(host);
                if (value != null) {
                    NORMAL.put(host, new Entry(value.optString("fp", ""), value.optInt("mask", 0)));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void persist() {
        try {
            if (Prefs.get() == null) {
                return;
            }
            JSONObject root = new JSONObject();
            for (Map.Entry<String, Entry> item : NORMAL.entrySet()) {
                JSONObject value = new JSONObject();
                value.put("fp", item.getValue().fingerprint);
                value.put("mask", item.getValue().errorMask);
                root.put(item.getKey(), value);
            }
            Prefs.get().edit().putString(KEY, root.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean allows(String host, SslError error, boolean incognito) {
        if (host == null || host.isEmpty() || error == null) {
            return false;
        }
        ensureLoaded();
        Entry entry = (incognito ? INCOGNITO : NORMAL).get(host);
        if (entry == null) {
            return false;
        }
        String fingerprint = fingerprint(error);
        int bit = 1 << error.getPrimaryError();
        // 证书指纹读不出来时不能靠空指纹放行，否则任何证书都会被当成已知例外
        return !entry.fingerprint.isEmpty() && !fingerprint.isEmpty()
                && entry.fingerprint.equals(fingerprint) && (entry.errorMask & bit) != 0;
    }

    public static void remember(String host, SslError error, boolean incognito) {
        if (host == null || host.isEmpty() || error == null) {
            return;
        }
        String fingerprint = fingerprint(error);
        if (fingerprint.isEmpty()) {
            return;
        }
        ensureLoaded();
        if (incognito) {
            INCOGNITO.put(host, new Entry(fingerprint, 1 << error.getPrimaryError()));
            return;
        }
        NORMAL.put(host, new Entry(fingerprint, 1 << error.getPrimaryError()));
        persist();
    }

    public static List<String> hosts() {
        ensureLoaded();
        List<String> result = new ArrayList<>(NORMAL.keySet());
        Collections.sort(result);
        return result;
    }

    public static void remove(String host) {
        ensureLoaded();
        if (NORMAL.remove(host) != null) {
            persist();
        }
    }

    public static void clearAll() {
        ensureLoaded();
        NORMAL.clear();
        persist();
    }

    public static String fingerprint(SslError error) {
        try {
            SslCertificate certificate = error.getCertificate();
            X509Certificate x509 = certificate == null ? null : certificate.getX509Certificate();
            if (x509 != null) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] hash = digest.digest(x509.getEncoded());
                StringBuilder sb = new StringBuilder(hash.length * 2);
                for (byte b : hash) {
                    sb.append(String.format(Locale.US, "%02X", b));
                }
                return sb.toString();
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    public static String errorName(int code) {
        switch (code) {
            case SslError.SSL_NOTYETVALID:
                return "证书尚未生效";
            case SslError.SSL_EXPIRED:
                return "证书已过期";
            case SslError.SSL_IDMISMATCH:
                return "证书与域名不匹配";
            case SslError.SSL_UNTRUSTED:
                return "证书颁发机构不受信任";
            case SslError.SSL_DATE_INVALID:
                return "证书日期无效";
            case SslError.SSL_INVALID:
                return "证书无效";
            case SslError.SSL_MAX_ERROR:
                return "证书错误";
            default:
                return "未知证书错误（" + code + "）";
        }
    }
}
