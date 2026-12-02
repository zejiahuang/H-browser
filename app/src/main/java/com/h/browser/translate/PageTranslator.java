package com.h.browser.translate;

import android.content.Context;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 整页翻译：JS 收集正文文本节点，Java 分批调用 Translator，再回填 nodeValue。
 * 原文保存在 window.__hOrig，可一键恢复。
 */
public final class PageTranslator {

    public interface Listener {
        void onProgress(int done, int total);

        void onDone(String message);

        void onError(String message);
    }

    /** 可取消的任务句柄。 */
    public static final class Job {
        public volatile boolean cancelled;
    }

    private static final int CHUNK_CHARS = 1500;
    private static final int CHUNK_NODES = 20;
    private static final Map<String, String> CACHE =
            new LinkedHashMap<String, String>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > 10;
                }
            };

    private static final String COLLECT_JS = "(function(){try{"
            + "var skip={SCRIPT:1,STYLE:1,CODE:1,PRE:1,TEXTAREA:1,NOSCRIPT:1};"
            + "var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);"
            + "window.__hTrNodes=[];window.__hOrig=[];var out=[];var n;var i=0;"
            + "while((n=w.nextNode())){"
            + "var p=n.parentNode;if(!p||skip[p.nodeName])continue;"
            + "if(p.closest&&p.closest('[translate=no],.notranslate'))continue;"
            + "var s=null;try{s=window.getComputedStyle(p);}catch(e){}"
            + "if(s&&(s.display==='none'||s.visibility==='hidden'))continue;"
            + "var t=n.nodeValue;if(!t||t.trim().length<2)continue;"
            + "window.__hTrNodes.push(n);window.__hOrig.push(t);"
            + "out.push({i:i,text:t.trim()});i++;if(out.length>=500)break;}"
            + "return JSON.stringify(out);"
            + "}catch(e){return '[]'}})()";

    private PageTranslator() {
    }

    public static Job translate(final WebView web, final Context context, final String target,
                                final Listener listener) {
        final Job job = new Job();
        if (web == null) {
            listener.onError("没有可翻译的页面");
            return job;
        }
        web.evaluateJavascript(COLLECT_JS, value -> {
            JSONArray nodes = parseArray(value);
            if (nodes == null || nodes.length() == 0) {
                listener.onError("没有找到可翻译的正文");
                return;
            }
            final List<int[]> indices = new ArrayList<>();
            final List<String> texts = new ArrayList<>();
            for (int i = 0; i < nodes.length(); i++) {
                JSONObject node = nodes.optJSONObject(i);
                if (node == null) {
                    continue;
                }
                indices.add(new int[]{node.optInt("i", i)});
                texts.add(node.optString("text", ""));
            }
            final List<List<Integer>> chunks = chunk(texts);
            new Thread(() -> runChunks(web, context, target, job, texts, indices, chunks,
                    listener), "page-translate").start();
        });
        return job;
    }

    private static void runChunks(WebView web, Context context, String target, Job job,
                                  List<String> texts, List<int[]> indices,
                                  List<List<Integer>> chunks, Listener listener) {
        JSONArray applied = new JSONArray();
        int total = chunks.size();
        for (int c = 0; c < total; c++) {
            if (job.cancelled) {
                listener.onError("已停止翻译");
                return;
            }
            List<Integer> chunk = chunks.get(c);
            StringBuilder joined = new StringBuilder();
            for (int k = 0; k < chunk.size(); k++) {
                if (k > 0) {
                    joined.append('\n');
                }
                joined.append(texts.get(chunk.get(k)));
            }
            final String[] result = new String[1];
            final CountDownLatch latch = new CountDownLatch(1);
            Translator.translate(context, joined.toString(), target, new Translator.Callback() {
                @Override
                public void onSuccess(String value) {
                    result[0] = value;
                    latch.countDown();
                }

                @Override
                public void onError(String message) {
                    result[0] = null;
                    latch.countDown();
                }
            });
            try {
                if (!latch.await(60, TimeUnit.SECONDS)) {
                    listener.onError("翻译超时");
                    return;
                }
            } catch (InterruptedException e) {
                listener.onError("已停止翻译");
                return;
            }
            if (result[0] == null) {
                listener.onError("翻译接口返回失败");
                return;
            }
            String[] lines = result[0].split("\n");
            for (int k = 0; k < chunk.size(); k++) {
                String translated = k < lines.length ? lines[k].trim() : "";
                if (translated.isEmpty()) {
                    translated = k == 0 ? result[0].trim() : texts.get(chunk.get(k));
                }
                try {
                    JSONObject item = new JSONObject();
                    item.put("i", indices.get(chunk.get(k))[0]);
                    item.put("text", translated);
                    applied.put(item);
                } catch (Throwable ignored) {
                }
            }
            final int done = c + 1;
            listener.onProgress(done, total);
        }
        if (job.cancelled) {
            listener.onError("已停止翻译");
            return;
        }
        final String payload = applied.toString();
        web.post(() -> web.evaluateJavascript(applyScript(payload), null));
        try {
            CACHE.put(web.getUrl() + "|" + target, payload);
        } catch (Throwable ignored) {
        }
        listener.onDone("已翻译 " + applied.length() + " 段");
    }

    private static List<List<Integer>> chunk(List<String> texts) {
        List<List<Integer>> chunks = new ArrayList<>();
        List<Integer> current = new ArrayList<>();
        int chars = 0;
        for (int i = 0; i < texts.size(); i++) {
            int length = texts.get(i).length();
            if (!current.isEmpty() && (chars + length > CHUNK_CHARS
                    || current.size() >= CHUNK_NODES)) {
                chunks.add(current);
                current = new ArrayList<>();
                chars = 0;
            }
            current.add(i);
            chars += length + 1;
        }
        if (!current.isEmpty()) {
            chunks.add(current);
        }
        return chunks;
    }

    private static String applyScript(String payload) {
        return "(function(d){try{var n=window.__hTrNodes||[];var a=JSON.parse(d);"
                + "for(var i=0;i<a.length;i++){var x=a[i];if(n[x.i])n[x.i].nodeValue=x.text;}"
                + "return '1'}catch(e){return '0'}})(" + JSONObject.quote(payload) + ")";
    }

    public static void restore(WebView web) {
        if (web == null) {
            return;
        }
        web.evaluateJavascript("(function(){try{"
                + "var n=window.__hTrNodes||[];var o=window.__hOrig||[];"
                + "for(var i=0;i<n.length;i++){if(n[i]&&o[i]!=null)n[i].nodeValue=o[i];}"
                + "return '1'}catch(e){return '0'}})()", null);
    }

    /** 重新打开同一页面时套用内存缓存（最多 10 页）。 */
    public static boolean applyCached(WebView web, String url, String target) {
        if (web == null || url == null) {
            return false;
        }
        final String payload;
        synchronized (CACHE) {
            payload = CACHE.get(url + "|" + target);
        }
        if (payload == null) {
            return false;
        }
        web.evaluateJavascript("(function(d){try{"
                + "var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);"
                + "var skip={SCRIPT:1,STYLE:1,CODE:1,PRE:1,TEXTAREA:1,NOSCRIPT:1};"
                + "var nodes=[];var orig=[];var n;"
                + "while((n=w.nextNode())){var p=n.parentNode;if(!p||skip[p.nodeName])continue;"
                + "var t=n.nodeValue;if(!t||t.trim().length<2)continue;"
                + "nodes.push(n);orig.push(t);}"
                + "window.__hTrNodes=nodes;window.__hOrig=orig;"
                + "var a=JSON.parse(d);"
                + "for(var i=0;i<a.length;i++){var x=a[i];if(nodes[x.i])nodes[x.i].nodeValue=x.text;}"
                + "return '1'}catch(e){return '0'}})(" + JSONObject.quote(payload) + ")", null);
        return true;
    }

    private static JSONArray parseArray(String js) {
        if (js == null || js.isEmpty() || "null".equals(js)) {
            return null;
        }
        try {
            String text = js;
            if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
                text = new JSONArray("[" + text + "]").optString(0, "");
            }
            return new JSONArray(text);
        } catch (Throwable t) {
            return null;
        }
    }
}
