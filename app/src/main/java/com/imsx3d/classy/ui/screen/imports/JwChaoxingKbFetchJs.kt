package com.imsx3d.classy.ui.screen.imports

const val CHAOXING_KB_FETCH_JS = """(function(requestId){
  function post(obj){
    obj.requestId = requestId;
    window.__sleepyBridge.onWiseduResult(JSON.stringify(obj));
  }
  function fail(msg){
    post({ok:false, err: msg});
  }
  function getJSON(params){
    var qs = [];
    for (var k in params) {
      if (Object.prototype.hasOwnProperty.call(params, k)) {
        qs.push(encodeURIComponent(k) + '=' + encodeURIComponent(params[k]));
      }
    }
    return fetch(api + '?' + qs.join('&'), {
      credentials: 'include',
      headers: {'X-Requested-With': 'XMLHttpRequest'}
    }).then(function(r){
      if (!r.ok) throw new Error('课表接口 HTTP ' + r.status);
      return r.json();
    });
  }
  try {
    var page = window.location;
    if (page.protocol !== 'https:' || page.hostname !== 'kb.chaoxing.com' || page.port) return;
    var search = page.search || '';
    var m = search.match(/[?&]curriculumUuid=([^&]+)/i);
    if (!m) {
      fail('未找到课表参数: 请先打开超星课表分享页, 再点导入');
      return;
    }
    var uuid = decodeURIComponent(m[1]);
    // 镜像部署的子路径前缀与页面脚本同款规则: pathname 截到 '/res' 之前
    var path = page.pathname || '';
    var resIdx = path.search(/\/res\/(pc|app)\/curriculum\/schedule\.html$/i);
    if (resIdx < 0) {
      fail('');
      return;
    }
    var mctx = resIdx > 0 ? path.substring(0, resIdx) : '';
    var api = mctx + '/curriculum/getOtherLessons';

    getJSON({curriculumUuid: uuid, curTime: Date.now()}).then(function(j){
      if (!j || j.result != 1 || !j.data || !j.data.curriculum) {
        fail((j && j.msg) ? String(j.msg) : '未获取到课表数据: 分享链接可能已失效');
        return;
      }
      var cur = j.data.curriculum;
      var maxWeek = Number(cur.maxWeek);
      if (!Number.isInteger(maxWeek) || maxWeek < 1 || maxWeek > 30) {
        fail('');
        return;
      }

      // 用 IIFE 传周号, 保证每个桶的 week 不被 for-var 闭包串味
      var jobs = [];
      for (var w = 1; w <= maxWeek; w++) {
        jobs.push((function(week){
          return getJSON({curriculumUuid: uuid, week: week, curTime: Date.now()})
            .then(function(r){
              if (!r || r.result != 1 || !r.data || !Array.isArray(r.data.lessonArray)) {
                throw new Error();
              }
              return {week: week, rows: r.data.lessonArray};
            }).catch(function(){
              throw {failedWeek:week};
            });
        })(w));
      }

      return Promise.all(jobs).then(function(buckets){
        // 有效节次配置 (分享页 opType 1/2/3 归一): 多校区 → 按周 → 统一配置
        var timeConfig = cur.lessonTimeConfigArray || [];
        var early = parseInt(cur.earlyMorningSection || 0, 10) || 0;
        var campus = cur.campusLessonTimeConfigArray || [];
        if (campus.length > 0) {
          var campus0 = campus[0] || {};
          if (campus0.timeConfig && campus0.timeConfig.length) {
            timeConfig = campus0.timeConfig;
            early = parseInt(campus0.earlyMorningSection || 0, 10) || 0;
          }
        } else {
          var weekly = cur.weeksLessonTimeConfigArray || [];
          if (weekly.length > 0) {
            var pick = null;
            var curWeek = String(cur.currentWeek == null ? '' : cur.currentWeek);
            for (var wi = 0; wi < weekly.length; wi++) {
              var weekList = String(weekly[wi].weeks || '').split(',');
              if (weekList.indexOf(curWeek) >= 0) { pick = weekly[wi]; break; }
            }
            if (!pick) pick = weekly[0];
            if (pick && pick.timeConfig && pick.timeConfig.length) {
              timeConfig = pick.timeConfig;
              early = parseInt(pick.earlyMorningSection || 0, 10) || 0;
            }
          }
        }

        var periods = [];
        for (var pi = 0; pi < timeConfig.length; pi++) {
          var seg = String(timeConfig[pi] || '').split('-');
          if (seg.length != 2) continue;
          periods.push({node: pi + 1, start: seg[0].trim(), end: seg[1].trim()});
        }

        var startDate = '';
        var ms = parseInt(cur.firstWeekDateReal || cur.firstWeekDate || 0, 10);
        if (ms > 0) {
          var d = new Date(ms);
          startDate = d.getFullYear() + '-' +
            ('0' + (d.getMonth() + 1)).slice(-2) + '-' +
            ('0' + d.getDate()).slice(-2);
        }

        post({
          ok: true,
          data: JSON.stringify({
            curriculum: {
              uuid: cur.uuid || uuid,
              schoolYear: cur.schoolYear,
              semester: cur.semester,
              maxWeek: cur.maxWeek,
              currentWeek: cur.currentWeek,
              maxLength: cur.maxLength,
              earlyMorningSection: early,
              lessonTimeConfigArray: timeConfig,
              firstWeekDateReal: cur.firstWeekDateReal || cur.firstWeekDate
            },
            weeks: buckets
          }),
          periods: periods,
          startDate: startDate
        });
      });
    }).catch(function(error){
      if (error && error.failedWeek) post({ok:false, failedWeek:error.failedWeek});
      else fail('');
    });
  } catch (error) {
    fail('');
  }
})"""
