package com.h.browser.ext;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.WebView;

import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ExtensionManager {

    private static File root;
    private static final WeakHashMap<WebView, ScriptHandler> HANDLERS = new WeakHashMap<>();
    private static volatile int generation;

    private ExtensionManager() {
    }

    public static void init(Context context) {
        root = new File(context.getApplicationContext().getFilesDir(), "extensions");
        if (!root.exists()) {
            root.mkdirs();
        }
    }

    public static int generation() {
        return generation;
    }

    public static void bumpGeneration() {
        generation++;
    }

    public static List<Extension> list(Context context) {
        init(context);
        List<Extension> out = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) {
            return out;
        }
        Set<String> disabled = context.getSharedPreferences("h_ext", Context.MODE_PRIVATE)
                .getStringSet("disabled", Collections.emptySet());
        for (File dir : dirs) {
            File manifest = new File(dir, "manifest.json");
            if (!manifest.isFile()) {
                continue;
            }
            try {
                JSONObject json = new JSONObject(read(manifest));
                Extension ext = parse(dir.getName(), dir, json);
                ext.enabled = !disabled.contains(ext.id);
                out.add(ext);
            } catch (Throwable ignored) {
            }
        }
        Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    public static boolean hasAny(Context context) {
        return !list(context).isEmpty();
    }

    public static Extension get(Context context, String id) {
        for (Extension ext : list(context)) {
            if (ext.id.equals(id)) {
                return ext;
            }
        }
        return null;
    }

    public static void setEnabled(Context context, String id, boolean enabled) {
        SharedPreferences sp = context.getSharedPreferences("h_ext", Context.MODE_PRIVATE);
        Set<String> disabled = new HashSet<>(sp.getStringSet("disabled", Collections.emptySet()));
        if (enabled) {
            disabled.remove(id);
        } else {
            disabled.add(id);
        }
        sp.edit().putStringSet("disabled", disabled).apply();
        bumpGeneration();
    }

    public static void uninstall(Context context, String id) {
        init(context);
        deleteRecursive(new File(root, id));
        context.getSharedPreferences("h_ext_store_" + id, Context.MODE_PRIVATE)
                .edit().clear().apply();
        bumpGeneration();
    }

    public static Extension install(Context context, Uri uri) throws Exception {
        init(context);
        File tmp = new File(context.getCacheDir(), "ext_tmp_" + System.currentTimeMillis());
        tmp.mkdirs();
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new Exception("无法读取文件");
        }
        unzip(in, tmp);
        File base = findManifestDir(tmp);
        if (base == null) {
            deleteRecursive(tmp);
            throw new Exception("压缩包内没有 manifest.json");
        }
        JSONObject manifest = new JSONObject(read(new File(base, "manifest.json")));
        String name = manifest.optString("name", "扩展");
        String version = manifest.optString("version", "");
        String id = manifest.optString("id", "");
        if (id.isEmpty()) {
            id = "e" + sha1(name + "|" + version).substring(0, 10);
        }
        File target = new File(root, id);
        deleteRecursive(target);
        boolean moved;
        if (base.equals(tmp)) {
            moved = tmp.renameTo(target);
        } else {
            moved = base.renameTo(target);
        }
        if (!moved) {
            copyDir(base, target);
        }
        deleteRecursive(tmp);
        bumpGeneration();
        return get(context, id);
    }

    private static Extension parse(String id, File dir, JSONObject manifest) {
        Extension ext = new Extension();
        ext.id = id;
        ext.dir = dir.getAbsolutePath();
        ext.manifest = manifest;
        ext.name = manifest.optString("name", id);
        ext.version = manifest.optString("version", "");
        ext.description = manifest.optString("description", "");
        JSONObject action = manifest.optJSONObject("action");
        if (action == null) {
            action = manifest.optJSONObject("browser_action");
        }
        if (action != null) {
            ext.popup = action.optString("default_popup", "");
            if (ext.name == null || ext.name.isEmpty()) {
                ext.name = action.optString("default_title", id);
            }
        }
        JSONObject optionsUi = manifest.optJSONObject("options_ui");
        ext.options = manifest.optString("options_page", "");
        if (ext.options.isEmpty() && optionsUi != null) {
            ext.options = optionsUi.optString("page", "");
        }
        JSONArray scripts = manifest.optJSONArray("content_scripts");
        if (scripts != null) {
            for (int i = 0; i < scripts.length(); i++) {
                JSONObject object = scripts.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                Extension.ContentScript cs = new Extension.ContentScript();
                addAll(cs.matches, object.optJSONArray("matches"));
                addAll(cs.excludes, object.optJSONArray("exclude_matches"));
                addAll(cs.js, object.optJSONArray("js"));
                addAll(cs.css, object.optJSONArray("css"));
                String run = object.optString("run_at", "document_start");
                if (run.contains("document_end")) {
                    cs.runAt = "document-end";
                } else if (run.contains("document_idle")) {
                    cs.runAt = "document-idle";
                } else {
                    cs.runAt = "document-start";
                }
                ext.contentScripts.add(cs);
            }
        }
        return ext;
    }

    private static void addAll(List<String> target, JSONArray array) {
        if (array == null) {
            return;
        }
        for (int i = 0; i < array.length(); i++) {
            String value = array.optString(i, "");
            if (!value.isEmpty()) {
                target.add(value);
            }
        }
    }

    public static void installDocumentStart(WebView webView, Context context) {
        if (webView == null || !WebViewFeature.isFeatureSupported(
                WebViewFeature.DOCUMENT_START_SCRIPT)) {
            return;
        }
        ScriptHandler old;
        synchronized (HANDLERS) {
            old = HANDLERS.remove(webView);
        }
        if (old != null) {
            try {
                old.remove();
            } catch (Throwable ignored) {
            }
        }
        String bundle = buildBundle(context, false);
        if (bundle.isEmpty()) {
            return;
        }
        try {
            ScriptHandler handler = WebViewCompat.addDocumentStartJavaScript(
                    webView, bundle, Collections.singleton("*"));
            synchronized (HANDLERS) {
                HANDLERS.put(webView, handler);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void injectLate(WebView webView, Context context) {
        if (webView == null) {
            return;
        }
        String bundle = buildBundle(context, true);
        if (!bundle.isEmpty()) {
            webView.evaluateJavascript(bundle, null);
        }
    }

    private static String buildBundle(Context context, boolean late) {
        StringBuilder out = new StringBuilder("(function(){try{var href=location.href;");
        appendMatcher(out);
        boolean any = false;
        int index = 0;
        for (Extension ext : list(context)) {
            if (!ext.enabled) {
                continue;
            }
            for (Extension.ContentScript cs : ext.contentScripts) {
                boolean isLate = !"document-start".equals(cs.runAt);
                if (isLate != late) {
                    continue;
                }
                if (cs.matches.isEmpty()) {
                    continue;
                }
                any = true;
                String marker = ext.id + "_" + (index++);
                out.append("try{if(!(window.__hExtRan=window.__hExtRan||{})[")
                        .append(JSONObject.quote(marker)).append("]&&")
                        .append(condition(cs)).append("){window.__hExtRan[")
                        .append(JSONObject.quote(marker)).append("]=1;");
                for (String cssPath : cs.css) {
                    String css = asset(ext, cssPath);
                    if (!css.isEmpty()) {
                        out.append("try{var st=document.createElement('style');st.textContent=")
                                .append(JSONObject.quote(css))
                                .append(";(document.head||document.documentElement).appendChild(st);}")
                                .append("catch(x){}");
                    }
                }
                out.append("try{(function(){").append(runtime(ext));
                for (String jsPath : cs.js) {
                    out.append(asset(ext, jsPath)).append('\n');
                }
                out.append("\n})();}catch(x){console.error('[H ext]',x);}");
                out.append("}}catch(x){}");
            }
        }
        out.append("}catch(e){}})();");
        return any ? out.toString() : "";
    }

    private static String condition(Extension.ContentScript cs) {
        StringBuilder out = new StringBuilder("(");
        boolean first = true;
        for (String pattern : cs.matches) {
            if (!first) {
                out.append("||");
            }
            first = false;
            out.append("window.__heM(").append(JSONObject.quote(pattern)).append(",href)");
        }
        if (first) {
            out.append("false");
        }
        out.append(')');
        for (String pattern : cs.excludes) {
            out.append("&&!window.__heM(").append(JSONObject.quote(pattern)).append(",href)");
        }
        return out.toString();
    }

    private static void appendMatcher(StringBuilder out) {
        out.append("var Q=function(s){return s.replace(/[.*+?^${}()|[\\]\\\\]/g,'\\\\$&');};")
                .append("window.__heM=function(p,u){if(!p)return false;")
                .append("if(p==='<all_urls>')return /^(https?|ftp|file):\\/\\//.test(u);")
                .append("if(p.length>2&&p.charAt(0)==='/'&&p.charAt(p.length-1)==='/'){")
                .append("try{return new RegExp(p.slice(1,-1)).test(u);}catch(e){return false;}}")
                .append("if(p.indexOf('://')<0){try{return new RegExp('^'+p.split('*').map(Q)")
                .append(".join('.*')+'$').test(u);}catch(e){return false;}}")
                .append("var i=p.indexOf('://'),sch=p.slice(0,i),rest=p.slice(i+3),")
                .append("sl=rest.indexOf('/'),host=sl<0?rest:rest.slice(0,sl),")
                .append("path=sl<0?'/*':rest.slice(sl);")
                .append("var r='^'+(sch==='*'?'(https?|ftp|file)':Q(sch))+'://';")
                .append("if(host==='*')r+='[^/]+';")
                .append("else if(host.slice(0,2)==='*.')r+='([^/]+\\\\.)?'+Q(host.slice(2));")
                .append("else r+=Q(host);")
                .append("r+=path.split('*').map(Q).join('.*')+'$';")
                .append("try{return new RegExp(r,'i').test(u);}catch(e){return false;}};");
    }

    static String runtime(Extension ext) {
        String id = JSONObject.quote(ext.id);
        String base = "https://appassets.androidplatform.net/ext/" + ext.id + "/";
        return "window.chrome=window.chrome||{};"
                + "window.chrome.runtime={id:" + id
                + ",getManifest:function(){return " + (ext.manifest == null ? "{}" : ext.manifest)
                + ";},getURL:function(p){return " + JSONObject.quote(base) + "+(p||'');},"
                + "openOptionsPage:function(){HChrome.openOptions(" + id + ");},"
                + "sendMessage:function(){},onMessage:{addListener:function(){}}};"
                + "var __get=function(keys,cb){var raw;try{raw=HChrome.storageGet(" + id
                + ",keys?JSON.stringify(keys):'null');}catch(e){raw='{}';}"
                + "var v={};try{v=JSON.parse(raw);}catch(e){}"
                + "if(typeof keys==='string'){var one={};if(v[keys]!==undefined)one[keys]=v[keys];v=one;}"
                + "if(cb)setTimeout(function(){cb(v);},0);return v;};"
                + "window.chrome.storage={local:{get:__get,"
                + "set:function(o,cb){try{HChrome.storageSet(" + id + ",JSON.stringify(o||{}));}"
                + "catch(e){}if(cb)setTimeout(cb,0);},"
                + "remove:function(k,cb){try{HChrome.storageRemove(" + id
                + ",JSON.stringify(k||[]));}catch(e){}if(cb)setTimeout(cb,0);}}};"
                + "window.chrome.tabs={create:function(o){HChrome.openTab((o&&o.url)||'');}};"
                + "window.chrome.i18n={getMessage:function(k){return k;}};";
    }

    private static String asset(Extension ext, String path) {
        try {
            if (path == null || path.isEmpty()) {
                return "";
            }
            String clean = path.startsWith("/") ? path.substring(1) : path;
            File base = new File(ext.dir).getCanonicalFile();
            File file = new File(base, clean).getCanonicalFile();
            if (!file.getPath().startsWith(base.getPath() + File.separator)) {
                return "";
            }
            if (!file.isFile() || file.length() > 2 * 1024 * 1024) {
                return "";
            }
            return read(file);
        } catch (Throwable t) {
            return "";
        }
    }

    private static void unzip(InputStream in, File target) throws Exception {
        ZipInputStream zip = new ZipInputStream(in);
        long total = 0;
        int count = 0;
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            count++;
            if (count > 400) {
                break;
            }
            String name = entry.getName().replace('\\', '/');
            if (name.startsWith("/") || name.contains("../")) {
                continue;
            }
            File file = new File(target, name);
            if (entry.isDirectory()) {
                file.mkdirs();
                continue;
            }
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            FileOutputStream out = new FileOutputStream(file);
            byte[] buffer = new byte[8192];
            int n;
            long size = 0;
            while ((n = zip.read(buffer)) > 0) {
                size += n;
                total += n;
                if (size > 2 * 1024 * 1024 || total > 8 * 1024 * 1024) {
                    break;
                }
                out.write(buffer, 0, n);
            }
            out.close();
        }
        zip.close();
        in.close();
    }

    private static File findManifestDir(File dir) {
        if (new File(dir, "manifest.json").isFile()) {
            return dir;
        }
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory() && new File(child, "manifest.json").isFile()) {
                    return child;
                }
            }
        }
        return null;
    }

    private static void copyDir(File from, File to) {
        if (from.isDirectory()) {
            to.mkdirs();
            File[] children = from.listFiles();
            if (children != null) {
                for (File child : children) {
                    copyDir(child, new File(to, child.getName()));
                }
            }
        } else {
            try {
                File parent = to.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
                FileInputStream in = new FileInputStream(from);
                FileOutputStream out = new FileOutputStream(to);
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    out.write(buffer, 0, n);
                }
                in.close();
                out.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        file.delete();
    }

    private static String read(File file) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FileInputStream in = new FileInputStream(file);
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String sha1(String value) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] bytes = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : bytes) {
                out.append(String.format("%02x", b));
            }
            return out.toString();
        } catch (Throwable t) {
            return String.valueOf(value.hashCode());
        }
    }
}
