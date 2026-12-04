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

import java.io.File;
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
        int muted = blend(fg, bg, 0.56f);
        int line = blend(fg, bg, 0.14f);
        int press = blend(fg, bg, 0.06f);
        int field = blend(fg, bg, 0.04f);
        return "<style>"
                + ":root{--bg:" + hex(bg) + ";--fg:" + hex(fg) + ";--muted:" + hex(muted)
                + ";--line:" + hex(line) + ";--primary:" + hex(primary)
                + ";--press:" + hex(press) + ";--field:" + hex(field) + "}"
                + "*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}"
                + "html,body{margin:0;background:var(--bg);color:var(--fg)}"
                + "body{font-family:system-ui,-apple-system,'Noto Sans SC',sans-serif;"
                + "font-size:15px;line-height:1.45;-webkit-text-size-adjust:100%}"
                // 顶栏：返回 + 标题 + 右侧动作，滚动时吸附在顶部，下缘一条细线
                + ".nav{position:sticky;top:0;z-index:20;display:flex;align-items:center;"
                + "height:56px;background:var(--bg);border-bottom:1px solid var(--line);padding:0 6px}"
                + ".nav button{border:0;background:none;color:var(--fg);padding:0;width:44px;"
                + "height:44px;border-radius:22px;display:flex;align-items:center;justify-content:center}"
                + ".nav button:active{background:var(--press)}"
                + ".nav .title{flex:1;min-width:0;font-size:19px;font-weight:400;padding-left:6px;"
                + "overflow:hidden;text-overflow:ellipsis;white-space:nowrap}"
                + ".nav svg{width:22px;height:22px;display:block}"
                + ".page{padding-bottom:28px}"
                // 列表行：56dp 高、左右 16dp、标题 15sp + 说明 12sp，与原生二级页同一节奏
                + ".item{display:flex;align-items:center;gap:10px;padding:0 16px;min-height:56px}"
                + ".item:active{background:var(--press)}"
                + ".item .txt{flex:1;min-width:0;padding:10px 0}"
                + ".item .t{font-size:15px;font-weight:400;overflow:hidden;text-overflow:ellipsis;"
                + "white-space:nowrap}"
                + ".item .s{font-size:12px;color:var(--muted);overflow:hidden;text-overflow:ellipsis;"
                + "white-space:nowrap;margin-top:1px}"
                + ".item .ico{width:20px;height:20px;flex:none;border-radius:5px;display:flex;"
                + "align-items:center;justify-content:center;font-size:11px;font-weight:600;color:#fff}"
                + ".item .more{width:30px;height:44px;flex:none;border:0;background:none;"
                + "color:var(--muted);display:flex;align-items:center;justify-content:center}"
                + ".line{height:1px;background:var(--line);margin-left:16px}"
                + ".sec{font-size:12px;color:var(--muted);padding:16px 16px 6px}"
                + ".note{font-size:12px;color:var(--muted);padding:6px 16px 10px;line-height:1.6}"
                // 顶部页签：书签 / 历史 / 离线页面，当前项黑色、其余灰色（Via 书签历史页顶栏）
                + ".tabs{flex:1;min-width:0;display:flex;align-items:center;gap:2px;overflow:hidden}"
                + ".tab{font-size:16px;color:var(--muted);padding:8px 9px;border-radius:9px;"
                + "white-space:nowrap}"
                + ".tab:active{background:var(--press)}"
                + ".tab.on{color:var(--fg)}"
                // 搜索框：Via 是一条整宽圆角浅灰胶囊
                + ".searchwrap{padding:10px 16px 4px}"
                + ".searchwrap input{margin:0;border-radius:22px;padding:11px 16px}"
                // 底部固定操作条：左侧「标签页」，右侧「清空 编辑」
                + ".bottomnav{position:fixed;left:0;right:0;bottom:0;z-index:24;height:48px;"
                + "display:flex;align-items:center;padding:0 6px;background:var(--bg);"
                + "border-top:1px solid var(--line)}"
                + ".bottomnav .act{border:0;background:none;font-size:15px;color:var(--muted);"
                + "padding:0 10px;height:48px}"
                + ".bottomnav .act:active{color:var(--fg)}"
                + ".bottomnav .right{margin-left:auto;display:flex}"
                + ".page.hasbar{padding-bottom:68px}"
                // Via 空态：一个垂直居中的颜文字
                + ".void{position:fixed;left:0;right:0;top:56px;bottom:48px;display:flex;"
                + "align-items:center;justify-content:center;color:var(--muted);font-size:15px}"
                + ".bottomnav .act[disabled]{opacity:.38}"
                // 编辑态：每行右侧出现删除按钮
                + ".item .del{display:none;width:40px;height:44px;flex:none;border:0;background:none;"
                + "color:var(--muted);font-size:18px;line-height:1}"
                + ".editing .item .del{display:flex;align-items:center;justify-content:center}"
                + ".empty{color:var(--muted);font-size:14px;text-align:center;padding:72px 32px}"
                + ".hero{display:flex;flex-direction:column;align-items:center;padding:40px 0 26px}"
                + ".hero .mark{width:72px;height:72px;border-radius:20px;background:var(--primary);"
                + "color:#fff;display:flex;align-items:center;justify-content:center;"
                + "font-size:34px;font-weight:800}"
                + ".hero .name{margin-top:14px;font-size:17px;font-weight:600}"
                + ".hero .ver{font-size:12px;color:var(--muted);margin-top:2px}"
                + "input{width:100%;border:0;border-radius:20px;padding:11px 16px;font-size:14px;"
                + "background:var(--field);color:var(--fg);outline:none;margin:10px 0}"
                + "a{color:var(--primary);text-decoration:none}"
                + ".mono{font-family:ui-monospace,monospace;font-size:12px;word-break:break-all;"
                + "color:var(--muted);padding:10px 16px;line-height:1.6}"
                + ".scrim{position:fixed;inset:0;background:rgba(0,0,0,.34);opacity:0;"
                + "pointer-events:none;transition:opacity .18s;z-index:30}"
                + ".scrim.on{opacity:1;pointer-events:auto}"
                + ".sheet{position:fixed;left:0;right:0;bottom:0;background:var(--bg);"
                + "border-radius:18px 18px 0 0;transform:translateY(110%);"
                + "transition:transform .22s cubic-bezier(.2,.7,.2,1);z-index:31;"
                + "padding:8px 0 14px;max-height:76vh;overflow:auto}"
                + ".sheet.on{transform:none}"
                + ".sheet .st{font-size:13px;color:var(--muted);padding:12px 20px 4px;"
                + "overflow:hidden;text-overflow:ellipsis;white-space:nowrap}"
                + ".sheet .si{display:flex;align-items:center;min-height:52px;padding:0 20px;"
                + "font-size:16px;color:var(--fg)}"
                + ".sheet .si:active{background:var(--press)}"
                + ".sheet .si.danger{color:#e5484d}"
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
                return wrapTabs(context, L.t("书签"), "bookmarks", bookmarks(context),
                        bottomRow("<button class=act onclick=\"openSheet('sheetMore')\">"
                                        + L.t("更多") + "</button>",
                                L.t("编辑"), Db.get(context).bookmarks(1).isEmpty()));
            case "history":
                return wrapTabs(context, L.t("历史"), "history", history(context, uri), bottomHistory());
            case "saved":
                return wrapTabs(context, L.t("离线页面"), "saved", saved(context),
                        bottomRow(null, L.t("编辑"), !hasSaved(context)));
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
                + css(context) + "</head><body>"
                + "<div class=nav><button onclick='hBack()' aria-label='" + L.t("返回") + "'>"
                + BACK_SVG + "</button><div class=title>" + title + "</div>"
                + "<button onclick=\"openSheet('sheetMore')\" aria-label='" + L.t("更多") + "'>"
                + DOTS_SVG + "</button></div>"
                + "<div class=page>" + body + "</div>"
                + "<div class=scrim id=scrim onclick='closeSheet()'></div>"
                + "<div class=sheet id=dsheet></div>"
                + "<script>" + UI_JS + "</script></body></html>";
    }

    /**
     * 书签 / 历史 / 离线页面共用一套顶栏：返回箭头 + 三枚页签（当前项黑色）。
     * 与 Via 的书签历史页一致，书签页额外保留「⋮」入口，历史页底部带操作条。
     */
    private static String wrapTabs(Context context, String title, String active,
                                   String body, String bottom) {
        return "<!doctype html><html><head><meta charset=utf-8>"
                + "<title>" + title + "</title>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'>"
                + css(context) + "</head><body>"
                + "<div class=nav><button onclick='hBack()' aria-label='" + L.t("返回") + "'>"
                + BACK_SVG + "</button><div class=tabs>"
                + tab("bookmarks", L.t("书签"), active)
                + tab("history", L.t("历史"), active)
                + tab("saved", L.t("离线页面"), active)
                + "</div></div>"
                + "<div class='page" + (bottom == null ? "" : " hasbar") + "'>" + body + "</div>"
                + (bottom == null ? "" : bottom)
                + "<div class=scrim id=scrim onclick='closeSheet()'></div>"
                + "<div class=sheet id=dsheet></div>"
                + "<script>" + UI_JS + "</script></body></html>";
    }

    private static String tab(String path, String label, String active) {
        return "<div class='tab" + (path.equals(active) ? " on" : "") + "' role=button"
                + " onclick=\"location.href='v://" + path + "'\">" + label + "</div>";
    }

    /** 历史页底部操作条：左侧「标签页」，右侧「清空 编辑」。 */
    private static String bottomHistory() {
        return bottomBar("<button class=act onclick='HNative.openTabs()'>" + L.t("标签页")
                        + "</button>",
                "<button class=act onclick='clearAllHistory()'>" + L.t("清空") + "</button>"
                        + "<button class=act id=editBtn onclick='toggleEdit()'>" + L.t("编辑")
                        + "</button>");
    }

    /** 底部操作条：左侧动作可省略，右侧固定为操作按钮。 */
    private static String bottomBar(String left, String right) {
        return "<div class=bottomnav>" + (left == null ? "" : left)
                + "<div class=right>" + right + "</div></div>";
    }

    private static String bottomRow(String left, String editLabel, boolean editDisabled) {
        return bottomBar(left, "<button class=act id=editBtn"
                + (editDisabled ? " disabled" : "") + " onclick='toggleEdit()'>"
                + editLabel + "</button>");
    }

    private static boolean hasSaved(Context context) {
        File[] files = new File(context.getFilesDir(), "offline").listFiles();
        return files != null && files.length > 0;
    }

    /** 顶栏返回箭头：细线「‹」，与 Via 顶栏一致。 */
    private static final String BACK_SVG = "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor'"
            + " stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round'>"
            + "<path d='M15.5 19 8.5 12l7-7'/></svg>";

    private static final String DOTS_SVG = "<svg viewBox='0 0 24 24' fill='currentColor'>"
            + "<circle cx='12' cy='5.5' r='1.6'/><circle cx='12' cy='12' r='1.6'/>"
            + "<circle cx='12' cy='18.5' r='1.6'/></svg>";

    /**
     * 内页共用交互：底部操作面板、长按条目菜单、返回。
     * 与原生二级页的长按菜单语义一致，列表行本身只保留一次点击。
     */
    private static final String UI_JS = """
            (function(){
              var HN=window.HNative||{};
              window.hBack=function(){
                try{HN.back();}catch(e){try{history.back();}catch(x){}}
              };
              window.openSheet=function(id){
                var s=document.getElementById(id);
                if(!s)return;
                document.getElementById('scrim').classList.add('on');
                s.classList.add('on');
              };
              window.closeSheet=function(){
                var sc=document.getElementById('scrim');
                if(sc)sc.classList.remove('on');
                var ss=document.querySelectorAll('.sheet');
                for(var i=0;i<ss.length;i++)ss[i].classList.remove('on');
              };
              window.itemSheet=function(title,items){
                var box=document.getElementById('dsheet');
                if(!box)return;
                box.innerHTML='';
                var h=document.createElement('div');
                h.className='st';h.textContent=title||'';box.appendChild(h);
                for(var i=0;i<items.length;i++){
                  (function(it){
                    var d=document.createElement('div');
                    d.className='si'+(it.danger?' danger':'');
                    d.textContent=it.t;
                    d.addEventListener('click',function(){
                      closeSheet();
                      if(it.fn)setTimeout(it.fn,140);
                    });
                    box.appendChild(d);
                  })(items[i]);
                }
                openSheet('dsheet');
              };
              window.copyUrl=function(u){
                try{HN.copy(u);}catch(e){try{HN.hint(u);}catch(x){}}
              };
              // 历史页底部操作条：清空全部 / 切换编辑态
              window.clearAllHistory=function(){
                if(!confirm('确定清空全部历史？此操作不可撤销。'))return;
                try{HN.clearHistory();}catch(e){}
                location.reload();
              };
              window.toggleEdit=function(){
                var on=document.body.classList.toggle('editing');
                var b=document.getElementById('editBtn');
                if(b)b.textContent=on?'完成':'编辑';
              };
              window.rowOpen=function(el){
                if(window.__lpFired){window.__lpFired=0;return;}
                openUrl(el.dataset.url);
              };
              window.openUrl=function(u){
                try{HN.openUrl(u);}catch(e){}
              };
              window.newFolder=function(){
                var n=prompt('\u5206\u7ec4\u540d\u79f0');
                if(n)HN.addFolder(n,1);
              };
              window.moveSheet=function(id){
                var fs=window.__folders||[],items=[];
                for(var i=0;i<fs.length;i++){
                  (function(f){
                    items.push({t:f.name,fn:function(){HN.moveBookmark(Number(id),f.id);}});
                  })(fs[i]);
                }
                itemSheet('移动到分组',items);
              };
              window.folderMenu=function(el){
                var fid=el.dataset.folder,root=el.dataset.root==='1';
                var name=(el.textContent||'').replace(/\\s*·\\s*\\d+$/,'');
                if(root){
                  itemSheet(name,[{t:'新建分组',fn:function(){newFolder();}}]);
                  return;
                }
                itemSheet(name,[
                  {t:'重命名分组',fn:function(){
                    var n=prompt('分组名称',name);
                    if(n!==null)HN.renameFolder(Number(fid),n);
                  }},
                  {t:'删除分组',danger:true,fn:function(){
                    if(confirm('删除分组？分组内的书签会移到书签栏。'))HN.deleteFolder(Number(fid));
                  }}
                ]);
              };
              window.bookmarkMenu=function(el){
                var id=el.dataset.id,url=el.dataset.url;
                var nt=el.querySelector('.t');
                var title=nt?nt.textContent:'';
                itemSheet(title,[
                  {t:'打开',fn:function(){openUrl(url);}},
                  {t:'复制网址',fn:function(){copyUrl(url);}},
                  {t:'重命名',fn:function(){
                    var n=prompt('标题',title);
                    if(n!==null)HN.renameBookmark(Number(id),n);
                  }},
                  {t:'移动分组',fn:function(){moveSheet(id);}},
                  {t:'删除',danger:true,fn:function(){
                    if(confirm('删除这个书签？'))HN.deleteBookmark(Number(id));
                  }}
                ]);
              };
              window.historyMenu=function(el){
                var id=el.dataset.id,url=el.dataset.url;
                var nt=el.querySelector('.t');
                var title=nt?nt.textContent:'';
                itemSheet(title,[
                  {t:'打开',fn:function(){openUrl(url);}},
                  {t:'复制网址',fn:function(){copyUrl(url);}},
                  {t:'删除',danger:true,fn:function(){HN.deleteHistory(Number(id));}}
                ]);
              };
              var lp=null,lx=0,ly=0;
              document.addEventListener('touchstart',function(e){
                var el=e.target&&e.target.closest
                  ?e.target.closest('[data-menu],[data-folder]'):null;
                if(!el)return;
                var t=e.touches[0];lx=t.clientX;ly=t.clientY;
                lp=setTimeout(function(){
                  lp=null;
                  window.__lpFired=1;
                  setTimeout(function(){window.__lpFired=0;},700);
                  try{HN.haptic();}catch(x){}
                  if(el.dataset.folder)folderMenu(el);
                  else if(el.dataset.menu==='bm')bookmarkMenu(el);
                  else historyMenu(el);
                },500);
              },{passive:true});
              document.addEventListener('touchmove',function(e){
                if(!lp)return;
                var t=e.touches[0];
                if(Math.abs(t.clientX-lx)>10||Math.abs(t.clientY-ly)>10){
                  clearTimeout(lp);lp=null;
                }
              },{passive:true});
              document.addEventListener('touchend',function(){
                if(lp){clearTimeout(lp);lp=null;}
              },{passive:true});
            })();
            """;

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
        sb.append("<div class=note>").append(L.t("皮肤只影响主页配色，自定义背景图优先。")).append("</div>");
        sb.append("<div class=sec>").append(L.t("主页皮肤")).append("</div>");
        for (Skins.Skin skin : Skins.ALL) {
            boolean active = skin.id.equals(current.id);
            sb.append("<div class=item role=button onclick=\"HNative.setSkin('").append(skin.id)
                    .append("')\"><div style='width:28px;height:28px;border-radius:8px;flex:none;")
                    .append("background:").append(hex(skin.background(context)))
                    .append(";border:1.5px solid ").append(hex(skin.accent(context))).append("'></div>")
                    .append("<div class=txt><div class=t>").append(L.t(skin.name)).append("</div>")
                    .append("<div class=s>").append(L.t(skin.summary)).append("</div></div>");
            if (active) {
                sb.append("<div style='font-size:13px;color:var(--primary)'>")
                        .append(L.t("使用中")).append("</div>");
            }
            sb.append("</div><div class=line></div>");
        }
        sb.append("<div class=sheet id=sheetMore><div class=st>").append(L.t("主页皮肤"))
                .append("</div><div class=si onclick=\"closeSheet();HNative.setSkin('h')\">")
                .append(L.t("恢复默认")).append("</div></div>");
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
        int accent = Skins.current().accent(context);
        // 一条书签都没有且没有自建分组时，只留一句空状态
        boolean empty = items.isEmpty() && folders.size() <= 1;
        StringBuilder sb = new StringBuilder();
        if (empty) {
            sb.append("<div class=void>&#175;&#92;&#95;(&#12484;)_/&#175;</div>");
        }
        for (Db.Folder folder : folders) {
            if (empty) {
                break;
            }
            List<Db.Item> group = inFolder(items, folder.id);
            sb.append("<div class=sec data-folder=").append(folder.id)
                    .append(folder.id == Db.ROOT_FOLDER ? " data-root=1" : "")
                    .append(">").append(UrlUtils.escapeHtml(folder.name))
                    .append(" · ").append(group.size()).append("</div>");
            for (Db.Item item : group) {
                sb.append("<div class=item role=button data-menu=bm data-id=").append(item.id)
                        .append(" data-url='").append(attr(item.url)).append("' onclick='rowOpen(this)'>")
                        .append(icon(item, accent))
                        .append("<div class=txt><div class=t>")
                        .append(UrlUtils.escapeHtml(shortTitle(item.title, item.url)))
                        .append("</div><div class=s>").append(UrlUtils.escapeHtml(item.url))
                        .append("</div></div>")
                        .append("<button class=del onclick=\"event.stopPropagation();"
                                + "HNative.deleteBookmark(")
                        .append(item.id).append(");this.parentNode.remove()\">&#215;</button>")
                        .append("</div>");
            }
        }
        sb.append("<div class=sheet id=sheetMore><div class=st>").append(L.t("书签"))
                .append("</div><div class=si onclick=\"closeSheet();newFolder()\">")
                .append(L.t("新建分组")).append("</div>")
                .append("<div class=si onclick=\"closeSheet();HNative.pickBookmarkFile()\">")
                .append(L.t("导入书签")).append("</div>")
                .append("<div class=si onclick=\"closeSheet();HNative.exportBookmarks()\">")
                .append(L.t("导出为 HTML")).append("</div></div>");
        sb.append("<script>window.__folders=").append(folderJson(folders)).append(";</script>");
        return sb.toString();
    }

    /** 离线页面顶栏页签的第三个入口：已保存的离线网页，按保存时间倒序。 */
    private static String saved(Context context) {
        File[] files = new File(context.getFilesDir(), "offline").listFiles();
        StringBuilder sb = new StringBuilder();
        if (files == null || files.length == 0) {
            sb.append("<div class=void>&#175;&#92;&#95;(&#12484;)_/&#175;</div>");
            return sb.toString();
        }
        java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        SimpleDateFormat stamp = new SimpleDateFormat("M月d日 HH:mm", Locale.getDefault());
        sb.append("<div class=sec>").append(L.t("离线页面")).append(" · ").append(files.length)
                .append("</div>");
        for (File file : files) {
            String name = file.getName().replaceAll("\\.html?$", "")
                    .replaceAll("-\\d{10,}$", "");
            String size = String.format(Locale.US, "%.0f KB",
                    Math.max(1f, file.length() / 1024f));
            sb.append("<div class=item role=button onclick=\"HNative.openOffline('")
                    .append(jsAttr(file.getName())).append("')\">")
                    .append("<div class=ico style='background:transparent;color:var(--muted)'>")
                    .append(FILE_SVG).append("</div>")
                    .append("<div class=txt><div class=t>").append(UrlUtils.escapeHtml(name))
                    .append("</div><div class=s>").append(stamp.format(new Date(file.lastModified())))
                    .append(" · ").append(size)
                    .append("</div></div><button class=del onclick=\"event.stopPropagation();"
                            + "HNative.deleteOffline('")
                    .append(jsAttr(file.getName()))
                    .append("');this.parentNode.remove()\">&#215;</button>")
                    .append("</div>");
        }
        return sb.toString();
    }

    /** 离线页面行左侧的文档图标。 */
    private static final String FILE_SVG = "<svg viewBox='0 0 24 24' fill='none'"
            + " stroke='currentColor' stroke-width='1.7' stroke-linecap='round'"
            + " stroke-linejoin='round' style='width:20px;height:20px'>"
            + "<path d='M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z'/>"
            + "<path d='M14 3v5h5'/></svg>";

    private static final String CLOCK_SVG = "<svg viewBox='0 0 24 24' fill='none' stroke='currentColor'"
            + " stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round'"
            + " style='width:20px;height:20px'><circle cx='12' cy='12' r='8.4'/>"
            + "<path d='M12 7.6V12l3 1.8'/></svg>";

    /** 历史行左侧的时钟图标：与 Via 一致，不使用首字母色块。 */
    private static String historyIcon() {
        return "<div class=ico style='background:transparent;color:var(--muted)'>"
                + CLOCK_SVG + "</div>";
    }

    /** 历史日期分组里的星期：今天/昨天之外的日期用「11月28日 周六」。 */
    private static String weekName(long time) {
        String[] names = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        calendar.setTimeInMillis(time);
        return names[calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1];
    }

    /** 条目左侧的首字母色块：内页不加载远端 favicon，用强调色淡底保持列表节奏。 */
    private static String icon(Db.Item item, int accent) {
        String text = shortTitle(item.title, item.url);
        String initial = text.isEmpty() ? "?" : text.substring(0, 1).toUpperCase(Locale.ROOT);
        return "<div class=ico style='background:" + rgba(accent, 0.16f) + ";color:" + hex(accent) + "'>"
                + UrlUtils.escapeHtml(initial) + "</div>";
    }

    private static String rgba(int color, float alpha) {
        return "rgba(" + ((color >> 16) & 0xFF) + "," + ((color >> 8) & 0xFF) + ","
                + (color & 0xFF) + "," + String.format(Locale.US, "%.2f", alpha) + ")";
    }

    /** 属性里的网址：转义引号与尖括号，避免提前闭合属性。 */
    private static String attr(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("&", "&amp;").replace("'", "&#39;")
                .replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String folderJson(List<Db.Folder> folders) {
        org.json.JSONArray array = new org.json.JSONArray();
        for (Db.Folder folder : folders) {
            try {
                array.put(new org.json.JSONObject().put("id", folder.id).put("name", folder.name));
            } catch (Throwable ignored) {
                // 单个分组序列化失败不影响整页渲染
            }
        }
        return array.toString();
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

    private static String history(Context context, String uri) {
        String query = param(uri, "q");
        int limit = paramInt(uri, "limit", 300);
        limit = Math.max(100, Math.min(limit, 3000));
        StringBuilder sb = new StringBuilder();
        List<Db.Item> items = query.isEmpty()
                ? Db.get(context).history(limit)
                : Db.get(context).searchHistory(query, limit);
        int accent = Skins.current().accent(context);
        sb.append("<div class=searchwrap><input name=q value='")
                .append(UrlUtils.escapeHtml(query)).append("' placeholder='").append(L.t("搜索"))
                .append("' onkeydown=\"if(event.key==='Enter')location.href='v://history?q='+"
                        + "encodeURIComponent(this.value)\"></div>");
        if (items.isEmpty()) {
            if (query.isEmpty()) {
                sb.append("<div class=void>&#175;&#92;&#95;(&#12484;)_/&#175;</div>");
            } else {
                sb.append("<div class=empty>").append(L.t("没有匹配的记录。")).append("</div>");
            }
        }
        SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat time = new SimpleDateFormat("HH:mm", Locale.getDefault());
        SimpleDateFormat monthDay = new SimpleDateFormat("M月d日", Locale.getDefault());
        String today = day.format(new Date());
        String yesterday = day.format(new Date(System.currentTimeMillis() - 86400000L));
        String lastDay = "";
        for (Db.Item item : items) {
            String current = day.format(new Date(item.time));
            if (!current.equals(lastDay)) {
                lastDay = current;
                // Via 的日期分组：今天 / 昨天 / 11月28日 周六
                String label = current.equals(today) ? L.t("今天")
                        : current.equals(yesterday) ? L.t("昨天")
                        : monthDay.format(new Date(item.time)) + " " + weekName(item.time);
                sb.append("<div class=sec>").append(label).append("</div>");
            }
            sb.append("<div class=item role=button data-menu=hs data-id=").append(item.id)
                    .append(" data-url='").append(attr(item.url)).append("' onclick='rowOpen(this)'>")
                    .append(historyIcon())
                    .append("<div class=txt><div class=t>")
                    .append(UrlUtils.escapeHtml(shortTitle(item.title, item.url)))
                    .append("</div><div class=s>").append(UrlUtils.escapeHtml(item.url))
                    .append("</div></div>")
                    .append("<button class=del onclick=\"event.stopPropagation();HNative.deleteHistory(")
                    .append(item.id).append(");this.parentNode.remove()\">&#215;</button>")
                    .append("</div>");
        }
        if (items.size() >= limit && limit < 3000) {
            sb.append("<div class=item style='justify-content:center;color:var(--primary)'")
                    .append(" onclick=\"location.href='v://history?q='+encodeURIComponent('")
                    .append(jsAttr(query)).append("')+'&limit=").append(limit + 300).append("'\">")
                    .append(L.t("加载更多")).append("</div>");
        }
        sb.append("<div class=sheet id=sheetMore><div class=st>").append(L.t("历史")).append("</div>")
                .append("<div class=si onclick=\"closeSheet();HNative.exportHistory()\">")
                .append(L.t("导出历史记录")).append("</div>")
                .append("<div class='si danger' onclick=\"closeSheet();if(confirm('")
                .append(L.t("确定清空全部历史？此操作不可撤销。"))
                .append("')){HNative.clearHistory();location.reload();}\">")
                .append(L.t("清空历史")).append("</div></div>");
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
        sb.append("<div class=sec>").append(L.t("统计")).append("</div>")
                .append("<div class=note style='white-space:pre-wrap'>")
                .append(UrlUtils.escapeHtml(L.t(AdBlock.statsSummary()))).append("</div>")
                .append("<div class=note>").append(L.t("本次已拦截 ")).append(AdBlock.blockedCount())
                .append(L.t(" 次 · 我的规则 ")).append(AdBlock.userRuleCount())
                .append(L.t(" 条")).append("</div>")
                .append("<div class=note style='white-space:pre-wrap'>")
                .append(UrlUtils.escapeHtml(L.t(AdBlock.subscriptionSummary(context)))).append("</div>")
                .append("<div class=line></div>");
        List<String> logs = AdBlock.recentBlocks();
        sb.append("<div class=sec>").append(L.t("最近拦截")).append("</div>");
        if (logs.isEmpty()) {
            sb.append("<div class=empty style='padding:40px 32px'>")
                    .append(L.t("本次没有拦截记录。")).append("</div>");
        } else {
            int limit = Math.min(logs.size(), 100);
            for (int i = 0; i < limit; i++) {
                sb.append("<div class=mono>").append(UrlUtils.escapeHtml(logs.get(i))).append("</div>");
            }
        }
        sb.append("<div class=sheet id=sheetMore><div class=st>").append(L.t("拦截日志"))
                .append("</div><div class=si onclick=\"closeSheet();HNative.updateAdblock()\">")
                .append(L.t("更新全部订阅")).append("</div>")
                .append("<div class=si onclick=\"closeSheet();HNative.openSettings()\">")
                .append(L.t("规则管理")).append("</div>")
                .append("<div class='si danger' onclick=\"closeSheet();HNative.clearLog();location.reload()\">")
                .append(L.t("清空日志")).append("</div></div>");
        return sb.toString();
    }

    /** 左标题右数值的统计行，与 Via 的设置/统计页同一排版。 */
    private static String statRow(String label, String value) {
        return "<div class=item><div class=txt><div class=t>"
                + UrlUtils.escapeHtml(label) + "</div></div>"
                + "<div style='font-size:14px;color:var(--fg)'>" + UrlUtils.escapeHtml(value)
                + "</div></div><div class=line></div>";
    }

    private static String stateRow(String label, boolean on) {
        return "<div class=item><div class=txt><div class=t>"
                + UrlUtils.escapeHtml(label) + "</div></div>"
                + "<div style='font-size:14px;color:"
                + (on ? "var(--primary)" : "var(--muted)") + "'>" + L.t(on ? "开" : "关")
                + "</div></div><div class=line></div>";
    }

    private static String privacy(Context context) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=sec>").append(L.t("今日")).append("</div>");
        sb.append(statRow(L.t("广告与跟踪器拦截"), PrivacyStats.blockedToday() + L.t(" 次")));
        sb.append(statRow(L.t("指纹读取"), PrivacyStats.fingerprintsToday() + L.t(" 次")));
        sb.append(statRow(L.t("清理跟踪参数"), PrivacyStats.strippedToday() + L.t(" 次")));
        sb.append(statRow(L.t("权限询问"), PrivacyStats.permissionsToday() + L.t(" 次")));
        sb.append("<div class=sec>").append(L.t("累计")).append("</div>");
        sb.append(statRow(L.t("广告与跟踪器拦截"), PrivacyStats.blockedTotal() + L.t(" 次")));
        sb.append(statRow(L.t("指纹读取"), PrivacyStats.fingerprintsTotal() + L.t(" 次")));
        sb.append(statRow(L.t("清理跟踪参数"), PrivacyStats.strippedTotal() + L.t(" 次")));
        sb.append("<div class=sec>").append(L.t("保护状态")).append("</div>");
        sb.append(stateRow(L.t("不跟踪 DNT/GPC"), PrivacyPrefs.dnt()));
        sb.append(stateRow(L.t("WebRTC 防泄露"), PrivacyPrefs.blockWebRtc()));
        sb.append(stateRow(L.t("仅 HTTPS"), PrivacyPrefs.httpsOnly()));
        sb.append(stateRow(L.t("阻止第三方 Cookie"), PrivacyPrefs.blockThirdPartyCookies()));
        sb.append(stateRow(L.t("清理跟踪参数"), PrivacyPrefs.stripTracking()));
        sb.append(stateRow(L.t("指纹保护"), PrivacyPrefs.fingerprintMaster()));
        sb.append("<div class=note>").append(UrlUtils.escapeHtml(
                L.t(privateDnsSummary(context)))).append("</div>");
        org.json.JSONArray frequent = PrivacyStats.frequentPermissions(3);
        sb.append("<div class=sec>").append(L.t("近 24 小时频繁请求权限")).append("</div>");
        if (frequent.length() == 0) {
            sb.append("<div class=empty style='padding:36px 32px'>")
                    .append(L.t("还没有站点频繁请求敏感权限。继续浏览后，有风险的站点会显示在这里。"))
                    .append("</div>");
        } else {
            for (int i = 0; i < frequent.length(); i++) {
                org.json.JSONObject event = frequent.optJSONObject(i);
                if (event == null) {
                    continue;
                }
                sb.append("<div class=item><div class=txt><div class=t>")
                        .append(UrlUtils.escapeHtml(event.optString("host", "")))
                        .append("</div><div class=s>")
                        .append(UrlUtils.escapeHtml(event.optString("kind", "")))
                        .append(" · ").append(event.optInt("count", 0))
                        .append(L.t(" 次/24h")).append("</div></div></div><div class=line></div>");
            }
        }
        sb.append("<div class=sheet id=sheetMore><div class=st>").append(L.t("隐私报告"))
                .append("</div><div class=si onclick=\"closeSheet();HNative.openSettings()\">")
                .append(L.t("打开设置")).append("</div>")
                .append("<div class=si onclick=\"closeSheet();HNative.openUrl('v://log')\">")
                .append(L.t("拦截日志")).append("</div></div>");
        return sb.toString();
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
        return "<div class=hero><div class=mark>H</div><div class=name>"
                + L.t("氢") + " (H browser)</div><div class=ver>" + BuildConfig.VERSION_NAME
                + "</div></div>"
                + "<div class=sec>" + L.t("关于") + "</div><div class=note>"
                + L.t("一个基于系统 WebView 的轻量浏览器。无遥测，无账号，无私有云依赖。")
                + "</div><div class=sec>" + L.t("已实现") + "</div><div class=note>"
                + L.t("多标签 · 广告拦截 · 用户脚本 · 阅读模式 · AI 助手 · 翻译 · 朗读 · "
                + "资源嗅探 · 下载 · PDF · 扫码 · 密码库 · WebDAV 同步 · 无痕浏览 · 玻璃模糊 · 悬浮工具栏 · "
                + "页内查找 · 网页字号 · 工具栏自定义 · 书签/历史导入导出")
                + "</div><div class=sec>" + L.t("许可与致谢") + "</div><div class=note>"
                + L.t("Apache-2.0。图标来自 Ion 润形图标包（Via 图标包）。"
                + "广告规则来自用户订阅（默认 EasyList China，CC BY-SA），本应用不内置第三方规则文件。")
                + "</div><div class=sheet id=sheetMore><div class=st>" + L.t("关于")
                + "</div><div class=si onclick=\"closeSheet();HNative.openUrl('https://github.com/zejiahuang/H-browser')\">"
                + L.t("项目主页") + "</div><div class=si onclick=\"closeSheet();HNative.openSettings()\">"
                + L.t("打开设置") + "</div></div>";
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
