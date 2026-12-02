(function () {
  try {
    var doc = document.cloneNode(true);
    var junk = doc.querySelectorAll('script,style,noscript,iframe,svg,canvas,form,nav,footer,header,aside,button,input,select,textarea,[aria-hidden=true],[class*=advert],[class*=banner],[class*=popup],[class*=share],[class*=related],[class*=recommend],[class*=sidebar],[id*=comment]');
    for (var j = 0; j < junk.length; j++) { junk[j].remove(); }
    // 阅读页会开启 JS 用于目录跳转与进度回传，这里清掉内联事件与 javascript: 链接
    var all = doc.querySelectorAll('*');
    for (var a = 0; a < all.length; a++) {
      var attrs = all[a].attributes;
      for (var b = attrs.length - 1; b >= 0; b--) {
        var name = attrs[b].name || '';
        var value = attrs[b].value || '';
        if (name.indexOf('on') === 0 || (name === 'href' && /^\s*javascript:/i.test(value))) {
          all[a].removeAttribute(name);
        }
      }
    }
    var images = doc.querySelectorAll('img');
    for (var k = 0; k < images.length; k++) {
      var img = images[k];
      var best = '';
      var srcset = img.getAttribute('srcset') || img.getAttribute('data-srcset') || '';
      if (srcset) {
        var parts = srcset.split(',');
        var maxWidth = -1;
        for (var p = 0; p < parts.length; p++) {
          var seg = parts[p].trim().split(/\s+/);
          if (!seg[0]) { continue; }
          var w = seg.length > 1 ? parseInt(seg[1], 10) || 0 : 0;
          if (w >= maxWidth) { maxWidth = w; best = seg[0]; }
        }
      }
      var candidates = [img.getAttribute('data-src'), img.getAttribute('data-original'),
        img.getAttribute('data-lazy-src'), img.getAttribute('data-actualsrc'), img.getAttribute('src')];
      for (var c = 0; c < candidates.length; c++) {
        if (candidates[c] && candidates[c].indexOf('data:image') !== 0) { best = candidates[c]; break; }
      }
      if (best) {
        try { img.setAttribute('src', new URL(best, document.baseURI).href); } catch (e) { img.setAttribute('src', best); }
      }
      img.removeAttribute('srcset');
      img.removeAttribute('data-srcset');
      img.removeAttribute('loading');
      img.removeAttribute('data-src');
      img.removeAttribute('data-original');
      img.removeAttribute('data-lazy-src');
    }
    var nodes = doc.querySelectorAll('article,main,[role=main],.post,.article,.content,#content,.entry-content,.post-content,.markdown-body,div');
    var best = null, bestScore = 0;
    for (var i = 0; i < nodes.length; i++) {
      var e = nodes[i];
      var text = (e.innerText || e.textContent || '').trim();
      if (text.length < 200) { continue; }
      var links = e.querySelectorAll('a').length;
      var score = text.length - links * 60;
      if (e.tagName === 'ARTICLE' || e.tagName === 'MAIN') { score += 800; }
      if (e.getAttribute('role') === 'main') { score += 500; }
      if (score > bestScore) { bestScore = score; best = e; }
    }
    if (!best) { best = doc.body; }
    if (!best) { return JSON.stringify({ title: '', html: '', error: 'empty' }); }
    var plain = (best.innerText || best.textContent || '').trim();
    if (plain.length < 200) {
      return JSON.stringify({ title: '', html: '', error: 'too-short' });
    }
    var title = (document.title || '').trim();
    if (!title) {
      var h1 = document.querySelector('h1');
      if (h1) { title = (h1.innerText || '').trim(); }
    }
    // 目录：给 h1–h3 打上序号，阅读页用 data-h 定位跳转
    var headings = [];
    var hs = best.querySelectorAll('h1,h2,h3');
    for (var m = 0; m < hs.length; m++) {
      var node = hs[m];
      var t = (node.innerText || node.textContent || '').replace(/\s+/g, ' ').trim();
      if (!t) { continue; }
      if (t.length > 80) { t = t.substring(0, 80); }
      node.setAttribute('data-h', String(headings.length));
      headings.push({ t: t, l: parseInt(node.tagName.substring(1), 10) || 2 });
    }
    return JSON.stringify({ title: title, html: best.innerHTML || '', headings: headings });
  } catch (err) {
    return JSON.stringify({ title: '', html: '', error: String(err) });
  }
})()
