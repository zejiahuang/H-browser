package com.h.browser.ui;

import android.content.Context;

import com.h.browser.BuildConfig;
import com.h.browser.adblock.AdBlock;
import com.h.browser.core.UrlUtils;
import com.h.browser.data.Db;
import com.h.browser.data.Prefs;
import com.h.browser.i18n.L;
import com.h.browser.privacy.PrivacyPrefs;
import com.h.browser.privacy.PrivacyStats;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class InternalPages {

    /**
     * 内页样式：配色与圆角跟随皮肤和「界面圆角」，与原生设置、菜单保持同一套设计语言。
     * 深浅两种模式的取值同样由皮肤给出，因此不再单独写 prefers-color-scheme 分支。
     */
    private static String css(Context context) {
        Skins.Skin skin = Skins.current();
        int bg = skin.background(context);
        int fg = skin.foreground(context);
        int primary = skin.accent(context);
        int muted = blend(fg, bg, 0.58f);
        // 卡片/描边是背景上叠一点点前景色，比例必须很小；反了会在深色皮肤下出浅色卡片
        int card = blend(fg, bg, 0.06f);
        int outline = blend(fg, bg, 0.18f);
        return "<style>"
                + ":root{--bg:" + hex(bg) + ";--fg:" + hex(fg) + ";--muted:" + hex(muted)
                + ";--card:" + hex(card) + ";--primary:" + hex(primary)
                + ";--outline:" + hex(outline) + "}"
                + "*{box-sizing:border-box}html,body{margin:0;background:var(--bg);color:var(--fg)}"
                + "body{font-family:system-ui,-apple-system,'Noto Sans SC',sans-serif;line-height:1.5}"
                // 与原生二级页同一套排版：内容左右 18dp、分组标题缩进到 26dp、底部留白 32dp
                + ".wrap{padding:0 18px 32px;max-width:760px;margin:0 auto}"
                + "h1{font-size:20px;font-weight:600;margin:16px 8px 4px}"
                + "h2{font-size:13px;font-weight:600;color:var(--primary);letter-spacing:.02em;"
                + "margin:20px 8px 2px}"
                + ".sub{color:var(--muted);font-size:12px;margin-bottom:12px;padding:0 8px}"
                + ".card{margin:0;padding:0}"
                + "a{color:var(--primary);text-decoration:none}"
                + "input{width:100%;border:0;border-radius:20px;padding:12px 16px;font-size:14px;"
                + "background:var(--card);color:var(--fg);outline:none;margin:8px 0}"
                + "button{border:0;border-radius:20px;padding:11px 18px;background:var(--primary);"
                + "color:#fff;font-size:14px;font-weight:600}"
                + "button.ghost{background:transparent;color:var(--muted);border:1px solid var(--outline)}"
                + ".row{display:flex;align-items:center;gap:10px;padding:13px 0;"
                + "border-bottom:1px solid var(--outline)}"
                + ".row:last-child{border-bottom:0}.t{flex:1;min-width:0}"
                + ".t b{display:block;font-size:15px;overflow:hidden;text-overflow:ellipsis;"
                + "white-space:nowrap}"
                + ".t span{display:block;font-size:12px;color:var(--muted);overflow:hidden;"
                + "text-overflow:ellipsis;white-space:nowrap}"
                + ".small{background:transparent;color:var(--muted);font-size:13px;padding:8px}"
                + "select{border:1px solid var(--outline);border-radius:14px;background:transparent;"
                + "color:var(--muted);font-size:13px;padding:6px 8px;margin:0 4px}"
                + ".chip{display:inline-block;background:transparent;border:1px solid var(--outline);"
                + "border-radius:14px;padding:8px 14px;margin:4px 6px 4px 0;font-size:13px;"
                + "color:var(--muted)}"
                + ".mono{font-family:ui-monospace,monospace;font-size:12px;word-break:break-all}"
                + "</style>";
    }

    /** 把前景色按比例混入背景色，得到中间色（用于次要文字、卡片、描边）。 */
    private static int blend(int fg, int bg, float fgRatio) {
        float bgRatio = 1f - fgRatio;
        int a = Math.round(((fg >>> 24) & 0xFF) * fgRatio + ((bg >>> 24) & 0xFF) * bgRatio);
        int r = Math.round(((fg >> 16) & 0xFF) * fgRatio + ((bg >> 16) & 0xFF) * bgRatio);
        int g = Math.round(((fg >> 8) & 0xFF) * fgRatio + ((bg >> 8) & 0xFF) * bgRatio);
        int b = Math.round((fg & 0xFF) * fgRatio + (bg & 0xFF) * bgRatio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private InternalPages() {
    }

    public static String render(Context context, String uri) {
        String path = uri.startsWith("v://") ? uri.substring(4) : uri;
        int slash = path.indexOf('/');
        if (slash >= 0) {
            path = path.substring(0, slash);
        }
        switch (path) {
            case "bookmarks":
                return wrap(context, L.t("书签"), bookmarks(context));
            case "history":
                return wrap(context, L.t("历史"), history(context, uri));
            case "log":
                return wrap(context, L.t("拦截日志"), log(context));
            case "privacy":
                return wrap(context, L.t("隐私报告"), privacy(context));
            case "about":
                return wrap(context, L.t("关于"), about());
            case "home":
                return home(context);
            case "skins":
                return wrap(context, L.t("主页皮肤"), skins(context));
            default:
                return wrap(context, L.t("页面不存在"),
                        "<div class=card>" + L.t("找不到这个内部页面。") + "</div>");
        }
    }

    private static String wrap(Context context, String title, String body) {
        return "<!doctype html><html><head><meta charset=utf-8>"
                + "<title>" + title + "</title>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                + css(context) + "</head><body><div class=wrap><h1>" + title + "</h1>" + body
                + "</div></body></html>";
    }

    /** 主页宫格 / 最近访问共用的条目。 */
    private static final class Site {
        final String title;
        final String url;
        final boolean pinned;

        Site(String title, String url, boolean pinned) {
            this.title = title;
            this.url = url;
            this.pinned = pinned;
        }
    }

    /**
     * 网页版主页：配色走 CSS 变量（由皮肤注入），背景透明，交给原生背景层透出。
     * 宫格与最近访问在服务端拼好，首帧即有内容，不依赖异步请求。
     */
    private static String home(Context context) {
        Skins.Skin skin = Skins.current();
        int accentColor = skin.accent(context);
        String fg = hex(skin.foreground(context));
        String accent = hex(accentColor);
        String pill = hex(skin.pill(context));
        String stroke = hex(skin.pillStroke(context));
        int columns = Prefs.homeColumns();
        int logoStyle = Prefs.homeLogoStyle();
        boolean quick = Prefs.homeQuick();
        boolean recentOn = Prefs.homeRecent();
        List<Site> entries = quick
                ? homeEntries(context, Math.max(columns * 2, 8))
                : new java.util.ArrayList<Site>();
        List<Site> recent = recentOn
                ? homeRecent(context, Prefs.homeRecentCount())
                : new java.util.ArrayList<Site>();
        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!doctype html><html><head><meta charset=utf-8><title>").append(L.t("主页"))
                .append("</title><meta name=viewport content='width=device-width,initial-scale=1'>")
                .append("<style>")
                .append(":root{--fg:").append(fg).append(";--primary:").append(accent)
                .append(";--pill:").append(pill).append(";--stroke:").append(stroke).append("}")
                .append("*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}")
                .append("html,body{margin:0;height:100%;background:transparent;overflow:hidden}")
                .append("body{font-family:system-ui,-apple-system,'Noto Sans SC',sans-serif;color:var(--fg)}")
                .append("#home{height:100%;display:flex;flex-direction:column;align-items:center;")
                .append("padding:16vh 18px 0;transition:transform .16s ease}")
                .append(".logo{position:relative;width:72px;height:60px;max-width:22vw;")
                .append("max-height:52px;flex:none}")
                .append(".logo i{position:absolute;width:18px;height:48px;border-radius:3.2px;")
                .append("background-size:72px 60px;background-repeat:no-repeat;")
                .append("background-image:linear-gradient(120deg,").append(hex(skin.logoStart))
                .append(",").append(hex(skin.logoEnd)).append(")}")
                .append(".logo i:nth-child(1){left:10px;top:6px;background-position:-10px -6px}")
                .append(".logo i:nth-child(2){left:44px;top:6px;background-position:-44px -6px}")
                .append(".logo i:nth-child(3){left:27px;top:26px;height:12px;background-position:-27px -26px}")
                .append(".logo.off{visibility:hidden}")
                .append(logoStyle == 1
                        ? ".logo i{background-image:none;background:" + accent + "}"
                        : "")
                .append(".logotext{font-size:46px;font-weight:800;line-height:1.1;flex:none;")
                .append("background:linear-gradient(120deg,").append(hex(skin.logoStart))
                .append(",").append(hex(skin.logoEnd))
                .append(");-webkit-background-clip:text;background-clip:text;color:transparent}")
                .append(".search{width:100%;max-width:560px;margin-top:26px;flex:none}")
                .append(".search input{width:100%;min-height:46px;border:1.5px solid var(--stroke);")
                .append("border-radius:23px;background:var(--pill);color:var(--fg);outline:none;")
                .append("font-size:clamp(14px,4.2vw,16px);padding:11px 20px}")
                .append(".search input:focus{border-color:var(--primary)}")
                .append(".search input::placeholder{color:var(--fg);opacity:.55}")
                .append(".sug{display:none;width:100%;max-width:560px;margin-top:6px;")
                .append("background:var(--pill);border:1px solid var(--stroke);border-radius:18px;")
                .append("overflow:hidden;flex:none}")
                .append(".sug.on{display:block}")
                .append(".sug div{padding:11px 18px;font-size:14px;overflow:hidden;")
                .append("text-overflow:ellipsis;white-space:nowrap}")
                .append(".sug div:active{opacity:.6}")
                .append(".grid{display:grid;grid-template-columns:repeat(").append(columns)
                .append(",1fr);gap:20px 2px;")
                .append("width:100%;max-width:520px;margin-top:24px}")
                .append(".cell{display:flex;flex-direction:column;align-items:center;min-width:0;overflow:hidden}")
                .append(".cell:active{opacity:.65}")
                .append(".badge{width:48px;height:48px;max-width:14vw;max-height:14vw;border-radius:14px;")
                .append("display:flex;align-items:center;justify-content:center;color:#fff;font-weight:700;")
                .append("font-size:clamp(15px,4.4vw,18px)}")
                .append(".name{margin-top:6px;width:100%;text-align:center;font-size:11px;line-height:1.35;")
                .append("overflow:hidden;text-overflow:ellipsis;white-space:nowrap}")
                .append(".recent{display:flex;gap:8px;width:100%;max-width:520px;margin-top:16px;")
                .append("overflow-x:auto;overflow-y:hidden;-webkit-overflow-scrolling:touch}")
                .append(".chip{flex:none;background:var(--pill);border:1px solid var(--stroke);")
                .append("border-radius:16px;padding:7px 14px;font-size:12px;max-width:46vw;")
                .append("overflow:hidden;text-overflow:ellipsis;white-space:nowrap}")
                .append("#done{display:none;margin-top:16px;border:0;border-radius:18px;padding:9px 24px;")
                .append("font-size:14px;color:var(--fg);background:rgba(128,128,128,.28)}")
                .append("body.editing #done{display:block}")
                .append("body.editing .recent{display:none}")
                .append("body.editing .cell{animation:shake .28s infinite alternate}")
                .append("body.editing .badge{box-shadow:0 0 0 2px rgba(255,96,96,.6)}")
                .append("@keyframes shake{from{transform:rotate(-2deg)}to{transform:rotate(2deg)}}")
                .append("</style></head><body><div id=home>");
        if (logoStyle == 2) {
            sb.append("<div class='logotext'>").append(UrlUtils.escapeHtml(Prefs.homeLogoText()))
                    .append("</div>");
        } else {
            sb.append("<div class='logo").append(Prefs.homeLogo() ? "" : " off")
                    .append("' aria-label='H'><i></i><i></i><i></i></div>");
        }
        boolean suggest = Prefs.homeSearch() && Prefs.homeSuggest();
        if (Prefs.homeSearch()) {
            sb.append("<form class=search onsubmit='event.preventDefault();HNative.search(this.q.value);return false'>")
                    .append("<input name=q id=hq placeholder='")
                    .append(UrlUtils.escapeHtml(L.t(Prefs.homeSearchHint())))
                    .append("' autocomplete=off autocapitalize=off spellcheck=false></form>");
            if (suggest) {
                sb.append("<div class=sug id=sug></div>");
            }
        }
        if (!entries.isEmpty()) {
            sb.append("<div class=grid id=grid>");
            for (int i = 0; i < entries.size(); i++) {
                Site site = entries.get(i);
                sb.append("<div class=cell data-pin='").append(site.pinned ? "1" : "0")
                        .append("' data-url='").append(UrlUtils.escapeHtml(site.url))
                        .append("' data-title='").append(UrlUtils.escapeHtml(site.title))
                        .append("' role='button' aria-label='").append(UrlUtils.escapeHtml(site.title))
                        .append("'>")
                        .append("<div class=badge style='background:").append(badgeColor(accentColor, i))
                        .append("'>").append(UrlUtils.escapeHtml(initialOf(site.title, site.url)))
                        .append("</div><div class=name>").append(UrlUtils.escapeHtml(site.title))
                        .append("</div></div>");
            }
            sb.append("</div>");
        }
        if (!recent.isEmpty()) {
            sb.append("<div class=recent>");
            for (Site site : recent) {
                sb.append("<div class=chip role='button' aria-label='")
                        .append(UrlUtils.escapeHtml(site.title))
                        .append("' onclick=\"HNative.newTab('")
                        .append(jsAttr(site.url)).append("')\">")
                        .append(UrlUtils.escapeHtml(site.title)).append("</div>");
            }
            sb.append("</div>");
        }
        sb.append("<button id=done>").append(L.t("完成")).append("</button></div>")
                .append("<script>").append(HOME_JS).append("</script></body></html>");
        return sb.toString();
    }

    private static final String HOME_JS = "(function(){"
            + "var home=document.getElementById('home'),done=document.getElementById('done');"
            + "if(!home)return;var timer=null,lx=0,ly=0,fired=false;"
            + "function clear(){if(timer){clearTimeout(timer);timer=null;}}"
            + "function editing(){return document.body.classList.contains('editing');}"
            + "function exitEdit(){document.body.classList.remove('editing');}"
            + "if(done)done.addEventListener('click',exitEdit);"
            + "document.addEventListener('touchstart',function(e){"
            + "var t=e.touches[0];if(!t)return;lx=t.clientX;ly=t.clientY;fired=false;clear();"
            + "var cell=e.target.closest?e.target.closest('.cell'):null;"
            + "if(e.target.closest&&(e.target.closest('.search')||e.target.closest('#done')))return;"
            + "timer=setTimeout(function(){timer=null;fired=true;"
            + "if(cell){if(editing())return;try{HNative.siteMenu(cell.dataset.url,cell.dataset.title,"
            + "cell.dataset.pin==='1');}catch(x){}}"
            + "else if(!editing()){document.body.classList.add('editing');try{HNative.haptic();}catch(x){}}"
            + "},480);},{passive:true});"
            + "document.addEventListener('touchmove',function(e){var t=e.touches[0];if(!t)return;"
            + "if(Math.abs(t.clientX-lx)>10||Math.abs(t.clientY-ly)>10)clear();},{passive:true});"
            + "document.addEventListener('touchend',function(e){"
            + "var was=fired;clear();fired=false;"
            + "var cell=e.target.closest?e.target.closest('.cell'):null;"
            + "if(!cell||was)return;e.preventDefault();"
            + "if(editing()){"
            + "if(cell.dataset.pin==='1'){try{HNative.removePin(cell.dataset.url);}catch(x){}}"
            + "else{try{HNative.hint('" + "未固定的站点会随历史变化" + "');}catch(x){}}}"
            + "else{try{HNative.newTab(cell.dataset.url);}catch(x){}}});"
            + "function fit(){var vv=window.visualViewport;if(!vv)return;"
            + "var kb=Math.round(window.innerHeight-vv.height-vv.offsetTop);"
            + "home.style.transform=kb>40?'translateY(-'+Math.min(kb-16,200)+'px)':'';}"
            + "if(window.visualViewport){window.visualViewport.addEventListener('resize',fit);"
            + "window.visualViewport.addEventListener('scroll',fit);}"
            + "var q=document.querySelector('.search input');"
            + "if(q){q.addEventListener('focus',function(){setTimeout(fit,260);});"
            + "q.addEventListener('blur',function(){setTimeout(fit,120);});}"
            + "var sug=document.getElementById('sug'),hq=document.getElementById('hq');"
            + "window.__hSuggest=function(list){if(!sug)return;sug.innerHTML='';"
            + "if(!list||!list.length){sug.classList.remove('on');return;}"
            + "for(var i=0;i<list.length;i++){(function(t){var d=document.createElement('div');"
            + "d.textContent=t;d.addEventListener('click',function(){"
            + "try{HNative.search(t);}catch(x){}});sug.appendChild(d);})(list[i]);}"
            + "sug.classList.add('on');};"
            + "if(hq&&sug){var st=null;hq.addEventListener('input',function(){"
            + "if(st)clearTimeout(st);st=setTimeout(function(){st=null;"
            + "var v=hq.value.trim();if(!v){window.__hSuggest([]);return;}"
            + "try{HNative.homeSuggest(v);}catch(x){}},180);});"
            + "hq.addEventListener('blur',function(){setTimeout(function(){"
            + "window.__hSuggest([]);},200);});}"
            + "})();";

    /** 宫格图标底色：强调色固定，仅透明度分 6 档。 */
    private static String badgeColor(int accent, int index) {
        int alpha = 0x40 + (index % 6) * 0x12;
        return "rgba(" + ((accent >> 16) & 0xFF) + "," + ((accent >> 8) & 0xFF) + ","
                + (accent & 0xFF) + "," + String.format(Locale.US, "%.2f", alpha / 255f) + ")";
    }

    private static String initialOf(String title, String url) {
        String text = title == null ? "" : title.trim();
        if (text.isEmpty()) {
            String host = UrlUtils.host(url);
            text = host == null ? "" : host;
        }
        return text.isEmpty() ? "?" : text.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    /** 固定项优先，不足再用历史聚合的常用站点补齐。 */
    private static List<Site> homeEntries(Context context, int limit) {
        List<Site> list = new java.util.ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        try {
            org.json.JSONArray pins = new org.json.JSONArray(Prefs.homePins());
            for (int i = 0; i < pins.length() && list.size() < limit; i++) {
                org.json.JSONObject item = pins.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String url = item.optString("url", "");
                if (url.isEmpty() || !seen.add(url)) {
                    continue;
                }
                list.add(new Site(cleanTitle(item.optString("title", ""), url), url, true));
            }
        } catch (Throwable ignored) {
            // 固定项 JSON 损坏时按无固定项处理
        }
        if (list.size() < limit) {
            for (Db.Item site : Db.get(context).topSites(limit * 2)) {
                if (list.size() >= limit) {
                    break;
                }
                if (site.url == null || !seen.add(site.url)) {
                    continue;
                }
                list.add(new Site(cleanTitle(site.title, site.url), site.url, false));
            }
        }
        return list;
    }

    /** 最近访问：最近历史里不同 host 的前 limit 个站点。 */
    private static List<Site> homeRecent(Context context, int limit) {
        List<Site> list = new java.util.ArrayList<>();
        Set<String> hosts = new java.util.HashSet<>();
        for (Db.Item item : Db.get(context).history(40)) {
            if (list.size() >= limit) {
                break;
            }
            if (item.url == null || UrlUtils.isInternal(item.url)) {
                continue;
            }
            String host = UrlUtils.host(item.url);
            if (host == null || host.isEmpty() || !hosts.add(host)) {
                continue;
            }
            list.add(new Site(cleanTitle(item.title, item.url), item.url, false));
        }
        return list;
    }

    /** 标题为空或本身就是网址时退回显示域名，避免宫格出现长串 URL。 */
    public static String cleanTitle(String title, String url) {
        String text = title == null ? "" : title.trim();
        if (text.isEmpty() || text.startsWith("http://") || text.startsWith("https://")) {
            String host = UrlUtils.host(url);
            return host == null || host.isEmpty() ? (url == null ? "" : url) : host;
        }
        return text;
    }

    private static String skins(Context context) {
        Skins.Skin current = Skins.current();
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=sub>").append(L.t("皮肤只影响主页配色，自定义背景图优先。")).append("</div>");
        for (Skins.Skin skin : Skins.ALL) {
            boolean active = skin.id.equals(current.id);
            sb.append("<div class=card><div class=row style='border-bottom:0'>")
                    .append("<div style='width:56px;height:56px;border-radius:18px;flex:none;")
                    .append("background:").append(hex(skin.background(context)))
                    .append(";border:2px solid ").append(hex(skin.accent(context))).append("'></div>")
                    .append("<div class=t style='margin-left:14px'><b>").append(L.t(skin.name))
                    .append("</b><span>").append(L.t(skin.summary)).append("</span></div>");
            if (active) {
                sb.append("<span class=chip>").append(L.t("使用中")).append("</span>");
            } else {
                sb.append("<button onclick=\"HNative.setSkin('").append(skin.id).append("')\">")
                        .append(L.t("应用")).append("</button>");
            }
            sb.append("</div></div>");
        }
        sb.append("<div class=card><button class=ghost onclick=\"HNative.setSkin('h')\">")
                .append(L.t("恢复默认")).append("</button></div>");
        return sb.toString();
    }

    private static String hex(int color) {
        int alpha = (color >>> 24) & 0xFF;
        int rgb = color & 0xFFFFFF;
        if (alpha == 0xFF) {
            return String.format("#%06X", rgb);
        }
        return String.format("#%06X%02X", rgb, alpha);
    }

    private static String bookmarks(Context context) {
        Db db = Db.get(context);
        List<Db.Folder> folders = db.folders();
        List<Db.Item> items = db.bookmarks(3000);
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='margin-bottom:12px'>")
                .append("<button onclick=\"var n=prompt('").append(L.t("分组名称"))
                .append("');if(n)HNative.addFolder(n,1)\">").append(L.t("新建分组")).append("</button> ")
                .append("<button class=ghost onclick='HNative.exportBookmarks()'>")
                .append(L.t("导出为 HTML")).append("</button></div>");
        // 一条书签都没有且没有自建分组时，只留一句空状态，不再显示「书签栏 0 个书签」
        boolean empty = items.isEmpty() && folders.size() <= 1;
        if (empty) {
            sb.append("<div class=sub>").append(L.t("还没有书签。在网页上通过菜单收藏。")).append("</div>");
        }
        for (Db.Folder folder : folders) {
            if (empty) {
                break;
            }
            List<Db.Item> group = inFolder(items, folder.id);
            boolean root = folder.id == Db.ROOT_FOLDER;
            sb.append("<div class=card><div class=row style='border-bottom:0'><div class=t><b>")
                    .append(UrlUtils.escapeHtml(folder.name)).append("</b><span>")
                    .append(group.size()).append(L.t(" 个书签")).append("</span></div>");
            if (!root) {
                sb.append("<button class=small onclick=\"var n=prompt('").append(L.t("分组名称"))
                        .append("','").append(jsAttr(folder.name))
                        .append("');if(n)HNative.renameFolder(").append(folder.id).append(",n)\">")
                        .append(L.t("重命名")).append("</button>")
                        .append("<button class=small onclick=\"if(confirm('")
                        .append(L.t("删除分组？分组内的书签会移到书签栏。"))
                        .append("'))HNative.deleteFolder(").append(folder.id).append(")\">")
                        .append(L.t("删除")).append("</button>");
            }
            sb.append("</div>");
            for (Db.Item item : group) {
                sb.append("<div class=row><div class=t><b>")
                        .append(UrlUtils.escapeHtml(shortTitle(item.title, item.url)))
                        .append("</b><span>").append(UrlUtils.escapeHtml(item.url)).append("</span></div>")
                        .append("<button class=small onclick=\"HNative.openUrl('")
                        .append(jsAttr(item.url)).append("')\">").append(L.t("打开")).append("</button>")
                        .append(moveSelect(folders, item))
                        .append("<button class=small onclick=\"var t=prompt('").append(L.t("标题"))
                        .append("','").append(jsAttr(item.title == null ? "" : item.title))
                        .append("');if(t!==null)HNative.renameBookmark(").append(item.id).append(",t)\">")
                        .append(L.t("编辑")).append("</button>")
                        .append("<button class=small onclick=\"HNative.deleteBookmark(").append(item.id)
                        .append(");this.closest('.row').remove()\">").append(L.t("删除")).append("</button></div>");
            }
            sb.append("</div>");
        }
        return sb.toString();
    }

    private static List<Db.Item> inFolder(List<Db.Item> items, long folder) {
        List<Db.Item> result = new java.util.ArrayList<>();
        for (Db.Item item : items) {
            if (item.folder == folder) {
                result.add(item);
            }
        }
        return result;
    }

    private static String moveSelect(List<Db.Folder> folders, Db.Item item) {
        StringBuilder sb = new StringBuilder();
        sb.append("<select onchange=\"HNative.moveBookmark(").append(item.id)
                .append(",this.value)\"><option value=''>").append(L.t("移动"))
                .append("</option>");
        for (Db.Folder folder : folders) {
            if (folder.id == item.folder) {
                continue;
            }
            sb.append("<option value='").append(folder.id).append("'>")
                    .append(UrlUtils.escapeHtml(folder.name)).append("</option>");
        }
        sb.append("</select>");
        return sb.toString();
    }

    private static String history(Context context, String uri) {
        String query = param(uri, "q");
        int limit = paramInt(uri, "limit", 300);
        limit = Math.max(100, Math.min(limit, 3000));
        StringBuilder sb = new StringBuilder();
        List<Db.Item> items = query.isEmpty()
                ? Db.get(context).history(limit)
                : Db.get(context).searchHistory(query, limit);
        sb.append("<form style='display:flex;gap:8px;margin-bottom:12px' onsubmit=\"location.href='v://history?q='+encodeURIComponent(this.q.value);return false\">")
                .append("<input name=q value='").append(UrlUtils.escapeHtml(query))
                .append("' placeholder='").append(L.t("搜索历史")).append("'>")
                .append("</form>");
        sb.append("<div style='margin-bottom:12px'>")
                .append("<button class=ghost onclick=\"if(confirm('确定清空全部历史？此操作不可撤销。')){HNative.clearHistory();location.reload();}\">")
                .append(L.t("清空历史")).append("</button> ")
                .append("<button class=ghost onclick='HNative.exportHistory()'>")
                .append(L.t("导出历史记录")).append("</button></div>");
        if (items.isEmpty()) {
            return sb + "<div class=sub>"
                    + L.t("还没有浏览记录。打开网页后会自动记在这里，也可以用上面的搜索查找。")
                    + "</div>";
        }
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String lastDay = "";
        for (Db.Item item : items) {
            String current = day.format(new Date(item.time));
            if (!current.equals(lastDay)) {
                lastDay = current;
                sb.append("<div class=sub style='margin:14px 0 4px;font-weight:700'>")
                        .append(current).append("</div>");
            }
            sb.append("<div class=row><div class=t><b>").append(UrlUtils.escapeHtml(shortTitle(item.title, item.url)))
                    .append("</b><span>").append(UrlUtils.escapeHtml(item.url)).append(" · ")
                    .append(time.format(new Date(item.time))).append("</span></div>")
                    .append("<button class=small onclick=\"HNative.openUrl('").append(jsAttr(item.url))
                    .append("')\">").append(L.t("打开")).append("</button>")
                    .append("<button class=small onclick=\"HNative.deleteHistory(").append(item.id)
                    .append(");this.closest('.row').remove()\">").append(L.t("删除")).append("</button></div>");
        }
        if (items.size() >= limit && limit < 3000) {
            sb.append("<div style='margin-top:12px'><button class=ghost onclick=\"location.href='v://history?q='+encodeURIComponent('")
                    .append(jsAttr(query)).append("')+'&limit=").append(limit + 300)
                    .append("'\">").append(L.t("加载更多")).append("</button></div>");
        }
        return sb.toString();
    }

    private static String param(String uri, String key) {
        int index = uri == null ? -1 : uri.indexOf('?');
        if (index < 0) {
            return "";
        }
        for (String part : uri.substring(index + 1).split("&")) {
            int equals = part.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            if (key.equals(part.substring(0, equals))) {
                try {
                    return java.net.URLDecoder.decode(part.substring(equals + 1), "UTF-8");
                } catch (Exception ignored) {
                    return part.substring(equals + 1);
                }
            }
        }
        return "";
    }

    private static int paramInt(String uri, String key, int fallback) {
        try {
            return Integer.parseInt(param(uri, key));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static String log(Context context) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=card><h2>").append(L.t("统计"))
                .append("</h2><div class=sub style='white-space:pre-wrap'>")
                .append(UrlUtils.escapeHtml(L.t(AdBlock.statsSummary()))).append("</div>")
                .append("<div class=sub>").append(L.t("本次已拦截 ")).append(AdBlock.blockedCount())
                .append(L.t(" 次 · 我的规则 ")).append(AdBlock.userRuleCount())
                .append(L.t(" 条")).append("</div>")
                .append("<div class=sub style='white-space:pre-wrap'>")
                .append(UrlUtils.escapeHtml(L.t(AdBlock.subscriptionSummary(context)))).append("</div>");
        sb.append("<button onclick='HNative.updateAdblock()'>").append(L.t("更新全部订阅")).append("</button> ")
                .append("<button class=ghost onclick='HNative.clearLog();location.reload()'>")
                .append(L.t("清空日志")).append("</button> ")
                .append("<button class=ghost onclick='HNative.openSettings()'>")
                .append(L.t("规则管理")).append("</button></div>");
        List<String> logs = AdBlock.recentBlocks();
        if (logs.isEmpty()) {
            sb.append("<div class=sub>").append(L.t("本次没有拦截记录。")).append("</div>");
        } else {
            sb.append("<div class=card><h2>").append(L.t("最近拦截")).append("</h2>");
            int limit = Math.min(logs.size(), 100);
            for (int i = 0; i < limit; i++) {
                sb.append("<div class=mono style='padding:8px 0;border-bottom:1px solid var(--outline)'>")
                        .append(UrlUtils.escapeHtml(logs.get(i))).append("</div>");
            }
            sb.append("</div>");
        }
        return sb.toString();
    }

    private static String privacy(Context context) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=card><h2>").append(L.t("今日"))
                .append("</h2><div class=sub style='white-space:pre-wrap'>")
                .append(L.t("广告与跟踪器拦截 ")).append(PrivacyStats.blockedToday()).append(L.t(" 次"))
                .append("\n").append(L.t("指纹读取 ")).append(PrivacyStats.fingerprintsToday()).append(L.t(" 次"))
                .append("\n").append(L.t("清理跟踪参数 ")).append(PrivacyStats.strippedToday()).append(L.t(" 次"))
                .append("\n").append(L.t("权限询问 ")).append(PrivacyStats.permissionsToday())
                .append(L.t(" 次")).append("</div>")
                .append("<div class=sub>").append(L.t("累计：拦截 ")).append(PrivacyStats.blockedTotal())
                .append(L.t(" 次 · 指纹读取 ")).append(PrivacyStats.fingerprintsTotal())
                .append(L.t(" 次 · 清参 ")).append(PrivacyStats.strippedTotal())
                .append(L.t(" 次")).append("</div></div>");
        sb.append("<div class=card><h2>").append(L.t("保护状态")).append("</h2>");
        chip(sb, L.t("不跟踪 DNT/GPC"), PrivacyPrefs.dnt());
        chip(sb, L.t("WebRTC 防泄露"), PrivacyPrefs.blockWebRtc());
        chip(sb, L.t("仅 HTTPS"), PrivacyPrefs.httpsOnly());
        chip(sb, L.t("阻止第三方 Cookie"), PrivacyPrefs.blockThirdPartyCookies());
        chip(sb, L.t("清理跟踪参数"), PrivacyPrefs.stripTracking());
        chip(sb, L.t("指纹保护"), PrivacyPrefs.fingerprintMaster());
        sb.append("<div class=sub style='margin-top:10px'>").append(UrlUtils.escapeHtml(
                L.t(privateDnsSummary(context)))).append("</div></div>");
        org.json.JSONArray frequent = PrivacyStats.frequentPermissions(3);
        sb.append("<div class=card><h2>").append(L.t("近 24 小时频繁请求权限")).append("</h2>");
        if (frequent.length() == 0) {
            sb.append("<div class=sub>")
                    .append(L.t("还没有站点频繁请求敏感权限。继续浏览后，有风险的站点会显示在这里。"))
                    .append("</div>");
        } else {
            for (int i = 0; i < frequent.length(); i++) {
                org.json.JSONObject event = frequent.optJSONObject(i);
                if (event == null) {
                    continue;
                }
                sb.append("<div class=row><div class=t><b>")
                        .append(UrlUtils.escapeHtml(event.optString("host", "")))
                        .append("</b><span>").append(UrlUtils.escapeHtml(event.optString("kind", "")))
                        .append(" · ").append(event.optInt("count", 0))
                        .append(L.t(" 次/24h")).append("</span></div></div>");
            }
        }
        sb.append("</div>");
        sb.append("<div class=card><h2>").append(L.t("管理"))
                .append("</h2><div class=sub>")
                .append(L.t("更多开关、指纹豁免与代理在设置中调整。")).append("</div>")
                .append("<button onclick='HNative.openSettings()'>").append(L.t("打开设置")).append("</button> ")
                .append("<button class=ghost onclick=\"HNative.openUrl('v://log')\">")
                .append(L.t("拦截日志")).append("</button></div>");
        return sb.toString();
    }

    private static void chip(StringBuilder sb, String label, boolean on) {
        sb.append("<span class=chip>").append(UrlUtils.escapeHtml(label))
                .append(L.t("：")).append(L.t(on ? "开" : "关")).append("</span>");
    }

    private static String privateDnsSummary(Context context) {
        if (android.os.Build.VERSION.SDK_INT < 28) {
            return "系统 Private DNS：当前系统版本不支持";
        }
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.LinkProperties lp = cm == null || cm.getActiveNetwork() == null
                    ? null : cm.getLinkProperties(cm.getActiveNetwork());
            if (lp == null) {
                return "系统 Private DNS：无活动网络";
            }
            String name = lp.getPrivateDnsServerName();
            return "系统 Private DNS：" + (lp.isPrivateDnsActive()
                    ? (name == null ? "已启用（自动）" : "已启用 · " + name)
                    : "未启用（跟随系统设置）");
        } catch (Throwable t) {
            return "系统 Private DNS：无法读取";
        }
    }

    private static String about() {
        return "<div class=card><h2>" + L.t("氢") + " (H browser) " + BuildConfig.VERSION_NAME + "</h2>"
                + "<div class=sub>" + L.t("一个基于系统 WebView 的轻量浏览器。无遥测，无账号，无私有云依赖。") + "</div></div>"
                + "<div class=card><h2>" + L.t("已实现") + "</h2><div class=sub>"
                + L.t("多标签 · 广告拦截 · 用户脚本 · 阅读模式 · AI 助手 · 翻译 · 朗读 · "
                + "资源嗅探 · 下载 · PDF · 扫码 · 密码库 · WebDAV 同步 · 无痕浏览 · 玻璃模糊 · 悬浮工具栏 · "
                + "页内查找 · 网页字号 · 工具栏自定义 · 书签/历史导入导出") + "</div></div>"
                + "<div class=card><h2>" + L.t("许可与致谢") + "</h2><div class=sub>"
                + L.t("Apache-2.0。图标来自 Ion 润形图标包（Via 图标包）。"
                + "广告规则来自用户订阅（默认 EasyList China，CC BY-SA），本应用不内置第三方规则文件。")
                + "</div></div>";
    }

    private static String shortTitle(String title, String url) {
        if (title != null && !title.trim().isEmpty() && !title.startsWith("v://")) {
            return title;
        }
        String host = UrlUtils.host(url);
        return host.isEmpty() ? url : host;
    }

    private static String js(String escaped) {
        return escaped.replace("\\", "\\\\").replace("'", "\\'");
    }

    /**
     * 放进 onclick 引号里的字符串：先按 JS 单引号字符串转义，再按 HTML 属性转义。
     * 不能先 escapeHtml 再交给 js()：&#39; 在属性里会被还原成 '，等于没转义。
     */
    private static String jsAttr(String raw) {
        if (raw == null) {
            return "";
        }
        String value = js(raw).replace("\r", "\\r").replace("\n", "\\n");
        return value.replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
