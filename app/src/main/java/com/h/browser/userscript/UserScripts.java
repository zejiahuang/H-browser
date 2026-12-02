package com.h.browser.userscript;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.WebView;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.ScriptHandler;

import com.h.browser.data.Prefs;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

public final class UserScripts {

    public static final class Script {
        public String id;
        public String name;
        public String namespace = "";
        public String version = "";
        public String description = "";
        public String icon = "";
        public String runAt = "document-start";
        public String source = "";
        public String installUrl = "";
        public String updateUrl = "";
        public List<String> matches = new ArrayList<>();
        public List<String> includes = new ArrayList<>();
        public List<String> excludes = new ArrayList<>();
        public List<String> grants = new ArrayList<>();
        public List<String> requires = new ArrayList<>();
        public final List<String[]> resources = new ArrayList<>();
    }

    private static File dir;
    private static final WeakHashMap<WebView, ScriptHandler> HANDLERS = new WeakHashMap<>();
    private static final Map<String, Map<String, String>> COMMANDS = new HashMap<>();
    private static volatile int generation;

    private UserScripts() {
    }

    public static void init(Context context) {
        dir = new File(context.getApplicationContext().getFilesDir(), "userscripts");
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

    public static synchronized List<Script> list() {
        List<Script> scripts = new ArrayList<>();
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) {
            return scripts;
        }
        for (File file : files) {
            if (!file.getName().endsWith(".js")) {
                continue;
            }
            try {
                String source = read(file);
                Script script = parse(file.getName().substring(0, file.getName().length() - 3), source);
                readSidecar(script);
                scripts.add(script);
            } catch (Throwable ignored) {
            }
        }
        Collections.sort(scripts, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return scripts;
    }

    public static synchronized Script install(Context context, String source) throws Exception {
        init(context);
        Script script = parse("pending", source);
        String id = "u" + System.currentTimeMillis()
                + Integer.toHexString((int) (Math.random() * 0xFFFF));
        script.id = id;
        writeFile(new File(dir, id + ".js"), source);
        writeSidecar(script);
        bumpGeneration();
        return script;
    }

    public static synchronized void delete(String id) {
        if (dir == null) {
            return;
        }
        deleteRecursive(new File(dir, id + ".js"));
        deleteRecursive(new File(dir, id + ".json"));
        deleteRecursive(new File(dir, "res/" + id));
        COMMANDS.remove(id);
        bumpGeneration();
    }

    public static void updateMeta(String id, String installUrl, String updateUrl) {
        if (dir == null) {
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("installUrl", installUrl == null ? "" : installUrl);
            o.put("updateUrl", updateUrl == null ? "" : updateUrl);
            o.put("lastCheck", System.currentTimeMillis());
            writeFile(new File(dir, id + ".json"), o.toString());
        } catch (Throwable ignored) {
        }
    }

    public static String readSource(String id) {
        if (dir == null) {
            return "";
        }
        try {
            return read(new File(dir, id + ".js"));
        } catch (Throwable t) {
            return "";
        }
    }

    public static void writeSource(String id, String source) throws Exception {
        if (dir == null) {
            return;
        }
        writeFile(new File(dir, id + ".js"), source);
        bumpGeneration();
    }

    /** 仅供安装确认弹窗预览元数据，不落盘。 */
    public static Script preview(String source) {
        return parse("preview", source == null ? "" : source);
    }

    /** 读取已安装脚本记录的安装地址（侧车文件），没有则返回空串。 */
    public static String installUrl(String id) {
        if (dir == null || id == null) {
            return "";
        }
        File file = new File(dir, id + ".json");
        if (!file.isFile()) {
            return "";
        }
        try {
            return new JSONObject(read(file)).optString("installUrl", "");
        } catch (Throwable t) {
            return "";
        }
    }

    private static Script parse(String id, String source) {
        Script script = new Script();
        script.id = id;
        script.source = source;
        String name = id;
        boolean meta = false;
        String[] lines = source.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.contains("==UserScript==")) {
                meta = true;
                continue;
            }
            if (line.contains("==/UserScript==")) {
                meta = false;
                continue;
            }
            if (!meta) {
                continue;
            }
            // 元数据行通常写成 "// @name xxx"，先去掉注释前缀
            if (line.startsWith("//")) {
                line = line.substring(2).trim();
            } else if (line.startsWith("/*")) {
                line = line.substring(2).trim();
            } else if (line.startsWith("*")) {
                line = line.substring(1).trim();
            }
            if (line.startsWith("@name")) {
                if ("@name".equals(field(line))) {
                    name = valueOf(line);
                }
            } else if ("@namespace".equals(field(line))) {
                script.namespace = valueOf(line);
            } else if ("@version".equals(field(line))) {
                script.version = valueOf(line);
            } else if ("@description".equals(field(line))) {
                script.description = valueOf(line);
            } else if ("@icon".equals(field(line))) {
                script.icon = valueOf(line);
            } else if ("@match".equals(field(line))) {
                script.matches.add(valueOf(line));
            } else if ("@include".equals(field(line))) {
                script.includes.add(valueOf(line));
            } else if ("@exclude".equals(field(line))) {
                script.excludes.add(valueOf(line));
            } else if ("@grant".equals(field(line))) {
                script.grants.add(valueOf(line));
            } else if ("@require".equals(field(line))) {
                script.requires.add(valueOf(line));
            } else if ("@resource".equals(field(line))) {
                String[] parts = valueOf(line).split("\\s+", 2);
                if (parts.length == 2) {
                    script.resources.add(new String[]{parts[0], parts[1]});
                }
            } else if ("@run-at".equals(field(line))) {
                String run = valueOf(line).toLowerCase(Locale.ROOT);
                if (run.contains("document-end")) {
                    script.runAt = "document-end";
                } else if (run.contains("document-idle")) {
                    script.runAt = "document-idle";
                } else {
                    script.runAt = "document-start";
                }
            }
        }
        if (name == null || name.trim().isEmpty()) {
            name = id;
        }
        script.name = name.trim();
        return script;
    }

    private static String field(String line) {
        int space = line.indexOf(' ');
        String head = space > 0 ? line.substring(0, space) : line;
        int colon = head.indexOf(':');
        if (colon > 0) {
            head = head.substring(0, colon);
        }
        return head;
    }

    private static String valueOf(String line) {
        int space = line.indexOf(' ');
        return space > 0 ? line.substring(space + 1).trim() : "";
    }

    public static boolean matches(Script script, String url) {
        if (url == null) {
            return false;
        }
        for (String pattern : script.excludes) {
            if (matchPattern(pattern, url)) {
                return false;
            }
        }
        if (script.matches.isEmpty() && script.includes.isEmpty()) {
            return true;
        }
        for (String pattern : script.matches) {
            if (matchPattern(pattern, url)) {
                return true;
            }
        }
        for (String pattern : script.includes) {
            if (matchPattern(pattern, url)) {
                return true;
            }
        }
        return false;
    }

    public static boolean matchPattern(String pattern, String url) {
        if (pattern == null || pattern.isEmpty() || url == null) {
            return false;
        }
        if ("<all_urls>".equals(pattern)) {
            return url.startsWith("http://") || url.startsWith("https://")
                    || url.startsWith("file://") || url.startsWith("ftp://");
        }
        if (pattern.startsWith("/") && pattern.endsWith("/") && pattern.length() > 2) {
            try {
                return Pattern.compile(pattern.substring(1, pattern.length() - 1))
                        .matcher(url).find();
            } catch (Throwable t) {
                return false;
            }
        }
        if (!pattern.contains("://")) {
            return glob(pattern, url);
        }
        int sep = pattern.indexOf("://");
        String scheme = pattern.substring(0, sep);
        String rest = pattern.substring(sep + 3);
        int slash = rest.indexOf('/');
        String host = slash < 0 ? rest : rest.substring(0, slash);
        String path = slash < 0 ? "/*" : rest.substring(slash);
        StringBuilder regex = new StringBuilder("^");
        if ("*".equals(scheme)) {
            regex.append("(https?|ftp|file)");
        } else {
            regex.append(Pattern.quote(scheme));
        }
        regex.append("://");
        if ("*".equals(host)) {
            regex.append("[^/]+");
        } else if (host.startsWith("*.")) {
            regex.append("([^/]+\\.)?").append(Pattern.quote(host.substring(2)));
        } else {
            regex.append(Pattern.quote(host));
        }
        regex.append(globRegex(path)).append('$');
        try {
            return Pattern.compile(regex.toString(),
                    Pattern.CASE_INSENSITIVE | Pattern.DOTALL).matcher(url).matches();
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean glob(String pattern, String value) {
        try {
            return Pattern.compile(globRegex(pattern), Pattern.DOTALL)
                    .matcher(value).matches();
        } catch (Throwable t) {
            return false;
        }
    }

    private static String globRegex(String pattern) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '*') {
                out.append(".*");
            } else {
                out.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return out.toString();
    }

    public static boolean isEnabled(String id) {
        return !Prefs.get().getStringSet("userscript_disabled",
                Collections.emptySet()).contains(id);
    }

    public static void setEnabled(String id, boolean enabled) {
        Set<String> set = new HashSet<>(
                Prefs.get().getStringSet("userscript_disabled", Collections.emptySet()));
        if (enabled) {
            set.remove(id);
        } else {
            set.add(id);
        }
        Prefs.get().edit().putStringSet("userscript_disabled", set).apply();
        bumpGeneration();
    }

    /**
     * 安装一个 document-start 脚本包（所有启用且匹配由脚本内部判断）。
     */
    public static void installDocumentStart(WebView webView) {
        if (webView == null) {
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
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            return;
        }
        String bundle = documentStartBundle();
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

    private static String documentStartBundle() {
        StringBuilder out = new StringBuilder();
        out.append("(function(){try{var href=location.href;")
                .append("var Q=function(s){return s.replace(/[.*+?^${}()|[\\]\\\\]/g,'\\\\$&');};")
                .append("window.__hM=function(p,u){if(!p)return false;")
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
        List<Script> scripts = list();
        for (Script script : scripts) {
            if (!"document-start".equals(script.runAt) || !isEnabled(script.id)) {
                continue;
            }
            out.append("if(").append(matchJs(script)).append("(href)){try{(function(){")
                    .append(bootstrap(script))
                    .append(requireCode(script))
                    .append(script.source)
                    .append("\n})();}catch(e){console.error('[H]',e);}}");
        }
        out.append("}catch(e){}})();");
        return scripts.isEmpty() ? "" : out.toString();
    }

    /**
     * 注入 document-end / document-idle 脚本。
     */
    public static void inject(WebView webView, String url) {
        if (webView == null || url == null) {
            return;
        }
        for (Script script : list()) {
            if (!matches(script, url) || !isEnabled(script.id)
                    || "document-start".equals(script.runAt)) {
                continue;
            }
            String js = "(function(){var ran=window.__hRan=window.__hRan||{};if(ran["
                    + JSONObject.quote(script.id) + "])return;ran[" + JSONObject.quote(script.id)
                    + "]=1;try{" + bootstrap(script) + requireCode(script) + script.source
                    + "\n}catch(e){console.error('[H]',e);}})();";
            webView.evaluateJavascript(js, null);
        }
    }

    private static String matchJs(Script script) {
        StringBuilder fn = new StringBuilder("function(u){");
        if (!script.excludes.isEmpty()) {
            fn.append("if(");
            for (int i = 0; i < script.excludes.size(); i++) {
                if (i > 0) {
                    fn.append("||");
                }
                fn.append("window.__hM(").append(JSONObject.quote(script.excludes.get(i)))
                        .append(",u)");
            }
            fn.append(")return false;");
        }
        if (script.matches.isEmpty() && script.includes.isEmpty()) {
            fn.append("return true;");
        } else {
            fn.append("return ");
            boolean first = true;
            for (String pattern : script.matches) {
                if (!first) {
                    fn.append("||");
                }
                first = false;
                fn.append("window.__hM(").append(JSONObject.quote(pattern)).append(",u)");
            }
            for (String pattern : script.includes) {
                if (!first) {
                    fn.append("||");
                }
                first = false;
                fn.append("window.__hM(").append(JSONObject.quote(pattern)).append(",u)");
            }
            fn.append(';');
        }
        fn.append('}');
        return fn.toString();
    }

    private static String bootstrap(Script script) {
        return "var __sid=" + JSONObject.quote(script.id) + ";"
                + "window.unsafeWindow=window;"
                + "window.__hRan=window.__hRan||{};"
                + "window.__hMenuCmds=window.__hMenuCmds||{};"
                + "window.__hMenuCmd=window.__hMenuCmd||function(id){var f=window.__hMenuCmds[id];"
                + "if(typeof f==='function'){try{f();}catch(e){}}};"
                + "var GM_info={script:{name:" + JSONObject.quote(script.name)
                + ",version:" + JSONObject.quote(script.version)
                + ",description:" + JSONObject.quote(script.description) + "},scriptHandler:'H'};"
                + "window.GM_info=GM_info;"
                + "window.GM_getValue=function(k,d){var v=HGM.getValue(__sid,k);"
                + "return v===null||v===undefined?d:v;};"
                + "window.GM_setValue=function(k,v){HGM.setValue(__sid,k,String(v));};"
                + "window.GM_deleteValue=function(k){HGM.deleteValue(__sid,k);};"
                + "window.GM_listValues=function(){try{return JSON.parse(HGM.listValues(__sid));}"
                + "catch(e){return [];}};"
                + "window.GM_addStyle=function(css){HGM.addStyle(__sid,css);};"
                + "window.GM_notification=function(o){o=o||{};HGM.notify(__sid,o.title||'',"
                + "o.text||'',o.url||'');};"
                + "window.GM_openInTab=function(url,opt){HGM.openTab(__sid,String(url),"
                + "!(opt&&opt.active===false));};"
                + "window.GM_download=function(o){o=o||{};HGM.download(__sid,o.url||'',o.name||'');};"
                + "window.GM_setClipboard=function(t){HGM.copy(__sid,String(t));};"
                + "window.GM_registerMenuCommand=function(label,fn){var cid='c'+Date.now()"
                + "+Math.floor(Math.random()*1000);window.__hMenuCmds[cid]=fn;"
                + "HGM.menuRegister(__sid,cid,String(label));return cid;};"
                + "window.GM_unregisterMenuCommand=function(cid){delete window.__hMenuCmds[cid];"
                + "HGM.menuUnregister(__sid,cid);};"
                + "window.GM_getResourceText=function(n){return HGM.resourceText(__sid,n);};"
                + "window.GM_getResourceURL=function(n){return HGM.resourceUrl(__sid,n);};"
                + "window.GM_xmlhttpRequest=function(o){o=o||{};var rid='r'+Date.now()"
                + "+Math.floor(Math.random()*10000);window.__HGM_CB=window.__HGM_CB||{};"
                + "window.__HGM_CB[rid]=function(status,text){try{if(status>=200&&status<400){"
                + "o.onload&&o.onload({status:status,responseText:text,readyState:4});}"
                + "else{o.onerror&&o.onerror({status:status,responseText:text});}}catch(e){}};"
                + "HGM.xhr(__sid,rid,o.method||'GET',o.url,"
                + "JSON.stringify(o.headers||{}),o.data||'',o.timeout||15000);};"
                + "window.GM=window.GM||{};window.GM.info=GM_info;"
                + "window.GM.getValue=window.GM_getValue;window.GM.setValue=window.GM_setValue;"
                + "window.GM.xmlHttpRequest=window.GM_xmlhttpRequest;"
                + "window.GM_addElement=function(tag,attrs){var el=document.createElement(tag);"
                + "if(attrs){for(var k in attrs){try{el.setAttribute(k,attrs[k]);}catch(e){}}}"
                + "(document.head||document.documentElement).appendChild(el);return el;};";
    }

    private static String requireCode(Script script) {
        if (script.requires.isEmpty() || dir == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String url : script.requires) {
            File file = new File(dir, "cache/" + sha1(url) + ".js");
            if (file.isFile()) {
                try {
                    out.append(read(file)).append('\n');
                } catch (Throwable ignored) {
                }
            }
        }
        return out.toString();
    }

    public static void downloadDependencies(Context context, Script script) {
        init(context);
        for (String url : script.requires) {
            fetchTo(new File(dir, "cache/" + sha1(url) + ".js"), url);
        }
        for (String[] resource : script.resources) {
            File target = new File(dir, "res/" + script.id + "/" + safeName(resource[0]));
            fetchTo(target, resource[1]);
        }
    }

    private static void fetchTo(File target, String url) {
        try {
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            if (conn.getResponseCode() / 100 != 2) {
                return;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            java.io.InputStream in = conn.getInputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                if (out.size() > 2 * 1024 * 1024) {
                    break;
                }
            }
            in.close();
            writeFile(target, new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        }
    }

    public static File resourceFile(String id, String name) {
        return dir == null ? null : new File(dir, "res/" + id + "/" + safeName(name));
    }

    private static String safeName(String name) {
        return name == null ? "file" : name.replaceAll("[^a-zA-Z0-9._-]", "_");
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

    public static void registerCommand(String scriptId, String cmdId, String label) {
        Map<String, String> map = COMMANDS.get(scriptId);
        if (map == null) {
            map = new HashMap<>();
            COMMANDS.put(scriptId, map);
        }
        map.put(cmdId, label);
    }

    public static void unregisterCommand(String scriptId, String cmdId) {
        Map<String, String> map = COMMANDS.get(scriptId);
        if (map != null) {
            map.remove(cmdId);
        }
    }

    public static void clearCommands() {
        COMMANDS.clear();
    }

    public static boolean hasCommands() {
        for (Map<String, String> map : COMMANDS.values()) {
            if (!map.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static List<String[]> commands() {
        List<String[]> out = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> entry : COMMANDS.entrySet()) {
            for (Map.Entry<String, String> command : entry.getValue().entrySet()) {
                out.add(new String[]{entry.getKey(), command.getKey(), command.getValue()});
            }
        }
        return out;
    }

    private static void readSidecar(Script script) {
        if (dir == null) {
            return;
        }
        File file = new File(dir, script.id + ".json");
        if (!file.isFile()) {
            return;
        }
        try {
            JSONObject o = new JSONObject(read(file));
            script.installUrl = o.optString("installUrl", "");
            script.updateUrl = o.optString("updateUrl", "");
        } catch (Throwable ignored) {
        }
    }

    private static void writeSidecar(Script script) {
        if (dir == null) {
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("installUrl", script.installUrl == null ? "" : script.installUrl);
            o.put("updateUrl", script.updateUrl == null ? "" : script.updateUrl);
            o.put("lastCheck", System.currentTimeMillis());
            writeFile(new File(dir, script.id + ".json"), o.toString());
        } catch (Throwable ignored) {
        }
    }

    private static void writeFile(File file, String content) throws Exception {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        FileOutputStream out = new FileOutputStream(file);
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.close();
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

    static SharedPreferences storage(Context context, String id) {
        return context.getApplicationContext().getSharedPreferences("gm_" + id, Context.MODE_PRIVATE);
    }
}
