package com.h.browser.theme;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebView;

import com.h.browser.data.Prefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * CSS / JS 主题包存储：解压校验、列表管理、按站点注入。
 * 目录结构：files/themes/&lt;id&gt;/manifest.json + theme.css + theme.js
 */
public final class ThemeStore {

    /** 解压后总大小上限 500KB，条目数上限 32。 */
    public static final long MAX_BYTES = 500 * 1024L;
    public static final int MAX_ENTRIES = 32;
    /** 编辑器单文件字数上限，与 CustomTheme 保持一致。 */
    public static final int MAX_CHARS = 200000;

    private static File dir;
    private static volatile int generation;

    private ThemeStore() {
    }

    public static void init(Context context) {
        dir = new File(context.getApplicationContext().getFilesDir(), "themes");
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    public static int generation() {
        return generation;
    }

    public static void bumpGeneration() {
        generation++;
    }

    /** 全部已安装主题包（不含本机全局自定义 CSS/JS）。 */
    public static List<ThemePack> list() {
        List<ThemePack> packs = new ArrayList<>();
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) {
            return packs;
        }
        Set<String> disabled = disabledIds();
        for (File file : files) {
            if (!file.isDirectory()) {
                continue;
            }
            ThemePack pack = readManifest(file);
            if (pack == null) {
                continue;
            }
            pack.id = file.getName();
            pack.enabled = !disabled.contains(pack.id);
            packs.add(pack);
        }
        Collections.sort(packs, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return packs;
    }

    public static ThemePack load(String id) {
        if (dir == null || id == null) {
            return null;
        }
        File file = new File(dir, id);
        if (!file.isDirectory()) {
            return null;
        }
        ThemePack pack = readManifest(file);
        if (pack != null) {
            pack.id = id;
            pack.enabled = !disabledIds().contains(id);
        }
        return pack;
    }

    public static String css(String id) {
        return readFile(new File(new File(dir, id), "theme.css"));
    }

    public static String js(String id) {
        return readFile(new File(new File(dir, id), "theme.js"));
    }

    public static boolean writeCss(String id, String source) {
        if (dir == null || id == null) {
            return false;
        }
        return writeFile(new File(new File(dir, id), "theme.css"), source);
    }

    public static boolean writeJs(String id, String source) {
        if (dir == null || id == null) {
            return false;
        }
        return writeFile(new File(new File(dir, id), "theme.js"), source);
    }

    public static boolean hasFile(String id, String name) {
        return new File(new File(dir, id), name).isFile();
    }

    public static void delete(String id) {
        if (dir == null || id == null) {
            return;
        }
        deleteRecursive(new File(dir, id));
        Set<String> disabled = disabledIds();
        if (disabled.remove(id)) {
            Prefs.get().edit().putStringSet("theme_packs_disabled", disabled).apply();
        }
        bumpGeneration();
    }

    public static boolean isEnabled(String id) {
        return !disabledIds().contains(id);
    }

    public static void setEnabled(String id, boolean enabled) {
        if (id == null) {
            return;
        }
        Set<String> disabled = disabledIds();
        if (enabled) {
            disabled.remove(id);
        } else {
            disabled.add(id);
        }
        Prefs.get().edit().putStringSet("theme_packs_disabled", disabled).apply();
        bumpGeneration();
    }

    private static Set<String> disabledIds() {
        return new HashSet<>(Prefs.get().getStringSet(
                "theme_packs_disabled", Collections.emptySet()));
    }

    /** 导入 zip 主题包；失败抛出带中文原因的异常。 */
    public static ThemePack installZip(Context context, Uri uri) throws Exception {
        init(context);
        Map<String, byte[]> entries = new LinkedHashMap<>();
        int count = 0;
        long total = 0;
        InputStream raw = null;
        ZipInputStream zip = null;
        try {
            raw = context.getContentResolver().openInputStream(uri);
            if (raw == null) {
                throw new IllegalArgumentException("无法读取压缩包");
            }
            zip = new ZipInputStream(new BufferedInputStream(raw));
            byte[] buffer = new byte[8192];
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = normalizeName(entry.getName());
                if (name.isEmpty()) {
                    continue;
                }
                count++;
                if (count > MAX_ENTRIES) {
                    throw new IllegalArgumentException("压缩包条目过多（上限 " + MAX_ENTRIES + " 个）");
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int n;
                while ((n = zip.read(buffer)) > 0) {
                    total += n;
                    if (total > MAX_BYTES) {
                        throw new IllegalArgumentException("解压后超过 500KB 限制");
                    }
                    out.write(buffer, 0, n);
                }
                entries.put(name, out.toByteArray());
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalArgumentException("压缩包格式错误");
        } finally {
            closeQuietly(zip);
            closeQuietly(raw);
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("压缩包是空的");
        }
        String base = "";
        boolean found = entries.containsKey("manifest.json");
        if (!found) {
            for (String name : entries.keySet()) {
                if (name.endsWith("/manifest.json")) {
                    base = name.substring(0, name.length() - "manifest.json".length());
                    found = true;
                    break;
                }
            }
        }
        if (!found) {
            throw new IllegalArgumentException("缺少 manifest.json");
        }
        JSONObject manifest;
        try {
            manifest = new JSONObject(new String(entries.get(base + "manifest.json"),
                    StandardCharsets.UTF_8));
        } catch (Throwable t) {
            throw new IllegalArgumentException("manifest.json 格式错误");
        }
        String cssName = manifest.optString("css", "theme.css").trim();
        String jsName = manifest.optString("js", "theme.js").trim();
        byte[] css = pick(entries, base, cssName);
        byte[] js = pick(entries, base, jsName);
        return save(manifest, css, js);
    }

    /** 导入单个 .css / .js，生成一个单文件主题包。 */
    public static ThemePack installFile(Context context, Uri uri, String displayName) throws Exception {
        init(context);
        String name = displayName == null ? "" : displayName.trim();
        String lower = name.toLowerCase(Locale.ROOT);
        boolean css;
        if (lower.endsWith(".css")) {
            css = true;
        } else if (lower.endsWith(".js")) {
            css = false;
        } else {
            throw new IllegalArgumentException("只支持 .zip / .css / .js 文件");
        }
        byte[] data = readLimited(context, uri);
        String title = name.substring(0, name.lastIndexOf('.'));
        JSONObject manifest = new JSONObject();
        manifest.put("name", title);
        manifest.put("version", "1.0");
        manifest.put("author", "本地导入");
        manifest.put("runAt", "domready");
        manifest.put("matches", new JSONArray());
        manifest.put("exclude", new JSONArray());
        return save(manifest, css ? data : null, css ? null : data);
    }

    private static byte[] readLimited(Context context, Uri uri) throws Exception {
        InputStream raw = null;
        try {
            raw = context.getContentResolver().openInputStream(uri);
            if (raw == null) {
                throw new IllegalArgumentException("无法读取文件");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = raw.read(buffer)) > 0) {
                if (out.size() + n > MAX_BYTES) {
                    throw new IllegalArgumentException("文件超过 500KB 限制");
                }
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } finally {
            closeQuietly(raw);
        }
    }

    private static ThemePack save(JSONObject manifest, byte[] css, byte[] js) throws Exception {
        String name = manifest.optString("name", "").trim();
        if (name.isEmpty()) {
            name = "未命名主题";
        }
        String version = manifest.optString("version", "").trim();
        String author = manifest.optString("author", "").trim();
        String runAt = "start".equalsIgnoreCase(manifest.optString("runAt", ""))
                ? "start" : "domready";
        List<String> matches = readArray(manifest.optJSONArray("matches"));
        List<String> exclude = readArray(manifest.optJSONArray("exclude"));

        String id = "t" + sha1(name + "|" + version + "|"
                + (css == null ? 0 : css.length) + "|" + (js == null ? 0 : js.length)).substring(0, 10);
        File target = new File(dir, id);
        deleteRecursive(target);
        if (!target.mkdirs() && !target.isDirectory()) {
            throw new IllegalStateException("无法创建主题目录");
        }
        JSONObject stored = new JSONObject();
        stored.put("name", name);
        stored.put("version", version);
        stored.put("author", author);
        stored.put("runAt", runAt);
        stored.put("css", css == null ? "" : "theme.css");
        stored.put("js", js == null ? "" : "theme.js");
        stored.put("matches", new JSONArray(matches));
        stored.put("exclude", new JSONArray(exclude));
        writeFile(new File(target, "manifest.json"), stored.toString());
        if (css != null) {
            writeFile(new File(target, "theme.css"), new String(css, StandardCharsets.UTF_8));
        }
        if (js != null) {
            writeFile(new File(target, "theme.js"), new String(js, StandardCharsets.UTF_8));
        }
        ThemePack pack = readManifest(target);
        if (pack == null) {
            throw new IllegalStateException("主题包写入失败");
        }
        pack.id = id;
        pack.enabled = !disabledIds().contains(id);
        bumpGeneration();
        return pack;
    }

    /** 把启用且匹配当前网址的主题包合并成一段脚本注入页面。 */
    public static void inject(WebView web, String url) {
        if (web == null || url == null) {
            return;
        }
        if (url.startsWith("v://")) {
            if (!url.startsWith("v://home")) {
                return;
            }
        } else if (url.startsWith("data:") || url.startsWith("about:")) {
            return;
        }
        StringBuilder script = new StringBuilder("(function(){");
        boolean any = false;
        for (ThemePack pack : list()) {
            if (!pack.enabled || !pack.appliesTo(url)) {
                continue;
            }
            String packCss = pack.hasCss ? css(pack.id) : "";
            String packJs = pack.hasJs ? js(pack.id) : "";
            boolean cssEmpty = packCss.trim().isEmpty();
            boolean jsEmpty = packJs.trim().isEmpty();
            if (cssEmpty && jsEmpty) {
                continue;
            }
            any = true;
            if (!cssEmpty) {
                script.append("try{var d=document,s=d.getElementById('h_pack_")
                        .append(pack.id).append("');if(!s){s=d.createElement('style');s.id='h_pack_")
                        .append(pack.id).append("';(d.head||d.documentElement).appendChild(s);}")
                        .append("s.textContent=").append(JSONObject.quote(packCss))
                        .append(";}catch(e){}");
            }
            if (!jsEmpty) {
                script.append("try{window.__hPack=window.__hPack||{};")
                        .append("if(!window.__hPack['").append(pack.id).append("']){")
                        .append("var run_").append(pack.id).append("=function(){")
                        .append("if(window.__hPack['").append(pack.id).append("'])return;")
                        .append("window.__hPack['").append(pack.id).append("']=1;try{\n")
                        .append(packJs)
                        .append("\n}catch(e){try{console.error('H theme pack',e);}catch(_){}}};");
                if ("start".equals(pack.runAt)) {
                    script.append("run_").append(pack.id).append("();");
                } else {
                    script.append("if(document.readyState==='loading'){")
                            .append("document.addEventListener('DOMContentLoaded',run_")
                            .append(pack.id).append(",{once:true});}else{run_")
                            .append(pack.id).append("();}");
                }
                script.append("}}catch(e){}");
            }
        }
        if (!any) {
            return;
        }
        script.append("})();");
        web.evaluateJavascript(script.toString(), null);
    }

    private static String normalizeName(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.replace('\\', '/').trim();
        while (name.startsWith("./")) {
            name = name.substring(2);
        }
        if (name.startsWith("/") || name.contains(":")) {
            throw new IllegalArgumentException("压缩包包含不安全路径");
        }
        for (String part : name.split("/")) {
            if ("..".equals(part)) {
                throw new IllegalArgumentException("压缩包包含不安全路径");
            }
        }
        return name;
    }

    private static byte[] pick(Map<String, byte[]> entries, String base, String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        String key = base + name.replace('\\', '/');
        return entries.get(key);
    }

    private static List<String> readArray(JSONArray array) {
        List<String> values = new ArrayList<>();
        if (array == null) {
            return values;
        }
        for (int i = 0; i < array.length(); i++) {
            String value = array.optString(i, "").trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return values;
    }

    private static ThemePack readManifest(File folder) {
        File file = new File(folder, "manifest.json");
        if (!file.isFile()) {
            return null;
        }
        try {
            JSONObject o = new JSONObject(readFile(file));
            ThemePack pack = new ThemePack();
            pack.name = o.optString("name", folder.getName()).trim();
            if (pack.name.isEmpty()) {
                pack.name = folder.getName();
            }
            pack.version = o.optString("version", "").trim();
            pack.author = o.optString("author", "").trim();
            pack.runAt = "start".equalsIgnoreCase(o.optString("runAt", "")) ? "start" : "domready";
            pack.matches = readArray(o.optJSONArray("matches"));
            pack.exclude = readArray(o.optJSONArray("exclude"));
            pack.hasCss = new File(folder, "theme.css").isFile();
            pack.hasJs = new File(folder, "theme.js").isFile();
            return pack;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readFile(File file) {
        if (file == null || !file.isFile()) {
            return "";
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            FileInputStream in = new FileInputStream(file);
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

    private static boolean writeFile(File file, String content) {
        if (file == null) {
            return false;
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            FileOutputStream out = new FileOutputStream(file);
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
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

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Throwable ignored) {
        }
    }
}
