package com.imsx3d.classy.ui.screen.imports

/**
 * T5 新增: 新版正方在 WebView 内 fetch 课表 JSON。
 *
 * 流程 (参考 HUEL_adapter.js + UJS_zhengfang_v9.0.js):
 *   1) 路径指纹: /jwglxt/、/kbcx/ (广东医科等新版) 或 WebVPN /http/<hex>/, 否则 NOT_ON_TIMETABLE
 *   2) gnmkdm 从 URL 抄, 缺省 N2151
 *   3) 推导 pathPrefix: 旧/WebVPN = '/jwglxt'; 新版裸 /kbcx/ = '' (path 自带 /kbcx/)
 *   4) 三段兜底取 (xnm,xqm): URL → 页面 #xnm/#xqm → fetch index 页 + native 选学期
 *   5) POST pathPrefix + /kbcx/xskbcx_cxXsgrkb.html 拿 JSON
 *   6) 嗅探: kbList → OK; login_slogin+csrftoken+密码框 → SESSION_EXPIRED; 解析失败 → SESSION_EXPIRED
 *   7) 回调 {ok, data, format:'zf_new'} 给 native, JwImportViewModel.parseZfNewBridgeResult 拆包
 *
 * 失败兜底: 捕获任何异常 → onWiseduResult({ok:false, kind:'FORMAT_ERROR', err}),
 * 由 native 侧 tryAllParsers 已抓到的 outerHTML 接管。
 */
const val ZF_NEW_FETCH_JS = """(function(){
  function fail(kind, err){
    window.__sleepyBridge.onWiseduResult(JSON.stringify({
      ok:false, kind:kind, err:err||'', format:'zf_new'
    }));
  }
  function ok(data, xnm, xqm, empty, routine){
    // Read only explicit single-period row headings; never infer a lesson time from course text.
    var periods = [], seen = {}, conflicts = {};
    function add(node, start, end) {
      var n = String(node == null ? '' : node).trim().match(/^(?:第\s*)?(\d{1,2})\s*(?:节)?$/);
      var a = String(start || '').trim().match(/^(\d{1,2})[:：](\d{2})$/);
      var b = String(end || '').trim().match(/^(\d{1,2})[:：](\d{2})$/);
      if (!n || !a || !b) return;
      node=+n[1]; var sh=+a[1], sm=+a[2], eh=+b[1], em=+b[2];
      if (node<1 || node>48 || sh>23 || eh>23 || sm>59 || em>59 || sh*60+sm>=eh*60+em) return;
      function pad(v){return ('0'+v).slice(-2);}
      var period={node:node,start:pad(sh)+':'+pad(sm),end:pad(eh)+':'+pad(em)};
      if (seen[node] && (seen[node].start!==period.start || seen[node].end!==period.end)) conflicts[node]=true;
      seen[node]=period;
    }
    // The authenticated routine endpoint supplies per-node times, independently of DOM layout.
    (Array.isArray(routine) ? routine : []).forEach(function(row){
      if (row && typeof row === 'object') add(row.jcmc, row.qssj, row.jssj);
    });
    // Use headings only when the routine endpoint has no usable rows. Do not mix campuses/terms.
    var headings = Object.keys(seen).length ? [] : document.querySelectorAll('tr > th, tr > td:first-child');
    for (var i=0; i<headings.length; i++) {
      var txt = (headings[i].innerText || headings[i].textContent || '').trim();
      var match = txt.match(/^(?:第\s*)?(\d{1,2})\s*(?:节)?\s*[（(\[]?\s*(\d{1,2})[:：](\d{2})\s*[-~～—至]\s*(\d{1,2})[:：](\d{2})\s*[）)\]]?$/);
      if (!match) continue;
      add(match[1], match[2]+':'+match[3], match[4]+':'+match[5]);
    }
    // 移动端「按周次」页把节次与起止时间挤进同一格且没有分隔符：
    // "108:00:0008:40:00" = 第1节 08:00:00–08:40:00（2026-12-04 gxcme 实锤）。
    if (Object.keys(seen).length === 0) {
      for (var h=0; h<headings.length; h++) {
        var compact = (headings[h].innerText || headings[h].textContent || '').trim();
        var cm = compact.match(/^(\d{1,2})(\d{2})[:：](\d{2})(?:[:：]\d{2})?(\d{2})[:：](\d{2})(?:[:：]\d{2})?$/);
        if (cm) add(cm[1], cm[2]+':'+cm[3], cm[4]+':'+cm[5]);
      }
    }
    var keys = Object.keys(seen);
    for (var k=0; k<keys.length; k++) { if (!conflicts[keys[k]]) periods.push(seen[keys[k]]); }
    periods.sort(function(a,b){return a.node-b.node;});
    window.__sleepyBridge.onWiseduResult(JSON.stringify({
      ok:true, data:data, periods:periods, xnm:xnm, xqm:xqm, emptySemester:!!empty, format:'zf_new'
    }));
  }
  try {
    var path = location.pathname;
    // 登录页/门户页直接放行：用户还要在里面登录并点「教务系统」，登录后会重新触发本脚本
    if (path.indexOf('login_slogin') >= 0 || path.indexOf('/frontend_static/') >= 0) { return; }
    // 新版正方: 旧版路径 /jwglxt/, 新版裸 /kbcx/, 木云 WebVPN 改写为 /webvpn/<b64>/[...]/jwglxt/
    var onJwglxt = path.indexOf('/jwglxt/') >= 0;
    var onKbcx = path.indexOf('/kbcx/') >= 0;
    if (!onJwglxt && !onKbcx) {
      fail('NOT_ON_TIMETABLE', '请先导航到个人课表页(地址应含 /jwglxt/ 或 /kbcx/)');
      return;
    }
    // 前缀必须带上 WebVPN 改写段（/webvpn/<b64>/.../jwglxt），否则请求会被网关挡掉；
    // 新版裸 /kbcx/ 的前缀为空（path 自带 /kbcx/）。
    var jwglxtAt = path.indexOf('/jwglxt/');
    var pathPrefix = jwglxtAt >= 0 ? path.substring(0, jwglxtAt + '/jwglxt'.length) : '';

    var search = location.search.substring(1);
    var params = {};
    var pairs = search.split('&');
    for (var pi = 0; pi < pairs.length; pi++) {
      var p = pairs[pi];
      if (!p) continue;
      var kv = p.split('=');
      params[kv[0]] = decodeURIComponent(kv[1] || '');
    }
    var gnmkdm = params['gnmkdm'] || 'N2151';

    function pickTerm(){
      return new Promise(function(resolve, reject){
        if (params['xnm'] && params['xqm']) { resolve({xnm:params['xnm'], xqm:params['xqm']}); return; }
        var sel = document.querySelector('#xnm');
        var sel2 = document.querySelector('#xqm');
        if (sel && sel.value && sel2 && sel2.value) {
          resolve({xnm:String(sel.value).trim(), xqm:String(sel2.value).trim()});
          return;
        }
        function termFromHtml(html, id, missingMsg) {
          var doc = new DOMParser().parseFromString(html, 'text/html');
          var select = doc.getElementById(id);
          if (!select) throw new Error(missingMsg);
          // 木云 WebVPN 页面会改写 Array.prototype（filter/slice 等），这里一律用手写循环
          var options = [];
          for (var i = 0; i < select.options.length; i++) {
            var o = select.options[i];
            if (String(o.value).trim() !== '') options.push(o);
          }
          var chosen = [];
          for (var j = 0; j < options.length; j++) {
            if (options[j].hasAttribute('selected')) chosen.push(options[j]);
          }
          if (chosen.length === 1) return String(chosen[0].value).trim();
          if (options.length === 1) return String(options[0].value).trim();
          throw new Error('无法确认默认学期，请先在教务页面选择学期后导入');
        }
        function getHtml(url){
          return fetch(url, {credentials:'include', headers:{'X-Requested-With':'XMLHttpRequest'}})
            .then(function(r){ return r.text(); });
        }
        var idxPath = pathPrefix + '/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=' + encodeURIComponent(gnmkdm) + '&layout=default';
        getHtml(idxPath)
          .then(function(html){
            try {
              return {xnm: termFromHtml(html, 'xnm', 'desktop-no-xnm'), xqm: termFromHtml(html, 'xqm', 'desktop-no-xnm')};
            } catch (e) { /* 桌面课表页被权限锁死的学校：走移动端「按周次」页取学期 */ }
            var mobIndex = pathPrefix + '/kbcx/xskbcxZccx_cxXskbcxIndex.html?gnmkdm=N2154&layout=default';
            return getHtml(mobIndex).then(function(mhtml){
              return {
                xnm: termFromHtml(mhtml, 'xnm', '未找到学期，请先在教务页面选择学期'),
                xqm: termFromHtml(mhtml, 'xqm', '未找到学期，请先在教务页面选择学期')
              };
            });
          })
          .then(resolve)
          .catch(function(e){ reject(e); });
      });
    }

    function req(url, method, body){
      var opts = {
        method: method,
        credentials: 'include',
        headers: {
          'X-Requested-With': 'XMLHttpRequest',
          'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'
        }
      };
      if (body) opts.body = body;
      return fetch(url, opts).then(function(r){ return r.text(); });
    }

    function readRoutine(t, kbList){
      var campuses = [];
      // 同样避开被 WebVPN 改写的数组方法（forEach/indexOf）
      for (var i = 0; i < kbList.length; i++) {
        var id = String(kbList[i] && kbList[i].xqh_id || '').trim();
        if (!id) continue;
        var dup = false;
        for (var j = 0; j < campuses.length; j++) { if (campuses[j] === id) { dup = true; break; } }
        if (!dup) campuses.push(id);
      }
      if (campuses.length !== 1) return Promise.resolve([]);
      var controller = new AbortController();
      var timer = setTimeout(function(){controller.abort();}, 8000);
      return fetch(pathPrefix + '/kbcx/xskbcx_cxRjc.html?gnmkdm=' + encodeURIComponent(gnmkdm), {
        method:'POST', credentials:'include', signal:controller.signal,
        headers:{'X-Requested-With':'XMLHttpRequest', 'Content-Type':'application/x-www-form-urlencoded;charset=UTF-8'},
        body:'xnm='+encodeURIComponent(t.xnm)+'&xqm='+encodeURIComponent(t.xqm)+'&xqh_id='+encodeURIComponent(campuses[0])
      }).then(function(r){if (!r.ok) return []; return r.json();})
        .catch(function(){return [];})
        .then(function(rows){clearTimeout(timer);return Array.isArray(rows) ? rows : [];});
    }

    /**
     * 移动端课表兜底 (gnmkdm=N2154)。
     *
     * 部分学校的桌面个人课表接口对学生关权限，body 直接返回 "没有访问权限!"，
     * 但移动端「学生课表查询（按周次）」可用：GET /kbcx/xskbcxMobile_cxXsKb.html
     * 不带 zs 参数时一次返回整学期 kbList（gxcme 实测 76 行 / 110 KB）。
     * 其字段与桌面 kbList 同构（kcmc / xqj / jc / zcd / cdmc / xm），
     * 因此直接喂现有 JwNewZfParser 即可，不需要新解析器。
     */
    function fetchMobileKbList(t){
      var mobileGnmkdm = 'N2154';
      var q = '?gnmkdm=' + encodeURIComponent(mobileGnmkdm) +
              '&xnm=' + encodeURIComponent(t.xnm) +
              '&xqm=' + encodeURIComponent(t.xqm);
      return fetch(pathPrefix + '/kbcx/xskbcxMobile_cxXsKb.html' + q, {
        credentials:'include',
        headers:{'X-Requested-With':'XMLHttpRequest'}
      }).then(function(r){
          if (!r.ok) throw new Error('移动端课表接口 HTTP ' + r.status);
          return r.text();
        })
        .then(function(text){
          if (!text) throw new Error('移动端课表接口返回为空');
          var payload;
          try { payload = JSON.parse(text); }
          catch (e) { throw new Error('移动端课表接口返回非 JSON'); }
          if (!payload || !Array.isArray(payload.kbList)) {
            throw new Error('移动端课表接口缺少有效的 kbList 数组');
          }
          var rows = payload.kbList;
          // 不用 rows.filter：木云 WebVPN 覆写了 Array.prototype.filter，
          // 实测在校内 VPN 页面上它恒返回空数组（2026-12-04 gxcme 实锤）
          var kept = [];
          for (var i = 0; i < rows.length; i++) {
            var row = rows[i];
            if (row && row.kcmc && row.xqj) kept.push(row);
          }
          if (rows.length && !kept.length) {
            throw new Error('移动端课表接口未返回有效课程行');
          }
          return kept;
        });
    }

    pickTerm().then(function(t){
      var apiPath = pathPrefix + '/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=' + encodeURIComponent(gnmkdm);
      var body = 'xnm=' + encodeURIComponent(t.xnm) +
                 '&xqm=' + encodeURIComponent(t.xqm) +
                 '&kzlx=ck&xsdm=&kclbdm=&kclxdm=';
      return req(apiPath, 'POST', body).then(function(text){ return {t:t, text:text}; });
    }).then(function(o){
      var text = o.text, t = o.t;
      var looksLikeLogin = text.indexOf('login_slogin') >= 0
        && text.indexOf('csrftoken') >= 0
        && (text.indexOf('请输入密码') >= 0 || text.indexOf('name="mm"') >= 0 || text.indexOf('name="password"') >= 0);
      if (looksLikeLogin) { fail('SESSION_EXPIRED', '会话已过期,请重新登录'); return; }
      var data;
      try { data = JSON.parse(text); } catch(e){ fail('SESSION_EXPIRED', '接口返回非 JSON(可能已过期): '+String(e)); return; }
      function findKbList(obj, depth){
        if (depth > 5 || !obj || typeof obj !== 'object') return null;
        if (Array.isArray(obj)) {
          for (var i=0;i<obj.length;i++){
            var r = findKbList(obj[i], depth+1);
            if (r) return r;
          }
          return null;
        }
        if (obj.kbList && Array.isArray(obj.kbList)) return obj.kbList;
        for (var k in obj) {
          var r = findKbList(obj[k], depth+1);
          if (r) return r;
        }
        return null;
      }
      var kbList = findKbList(data, 0);
      if (!kbList || kbList.length === 0) {
        // 桌面接口被权限锁死（如广西机电 body 为 "没有访问权限!"）时，
        // 不能直接判空学期 —— 先降级到移动端课表接口再决定。
        return fetchMobileKbList(t).then(function(mobile){
          ok(JSON.stringify({kbList:mobile}), t.xnm, t.xqm, mobile.length === 0);
        });
      }
      return readRoutine(t, kbList).then(function(routine){
        ok(JSON.stringify({kbList:kbList}), t.xnm, t.xqm, false, routine);
      });
    }).catch(function(e){
      fail('FORMAT_ERROR', String(e));
    });
  } catch(err) {
    fail('FORMAT_ERROR', String(err));
  }
})();
"""
