// Run with node --test app/src/test/js/timetable-fetch.test.cjs. No real network or school data.
const {test} = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const vm = require('node:vm')
const script = name => fs.readFileSync(path.resolve(__dirname,
    '../../main/java/com/imsx3d/classy/ui/screen/imports', name + '.kt'), 'utf8').split('"""')[1]
const share = script('JwChaoxingKbFetchJs') + '("test")'
const zf = script('JwZfNewFetchJs')
const response = (body, ok = true) => ({
    ok, json: async () => body, text: async () => JSON.stringify(body)
})
async function run(js, location, fetch) {
    const calls = []
    const window = {location, __sleepyBridge: {onWiseduResult: raw => calls.push(JSON.parse(raw))}}
    const document = {querySelector: () => null, querySelectorAll: () => []}
    vm.runInNewContext(js, {location, window, document, fetch, AbortController, setTimeout, clearTimeout})
    await new Promise(resolve => setImmediate(resolve))
    assert.equal(calls.length, 1)
    return calls[0]
}
const sharePage = new URL('https://kb.chaoxing.com/res/pc/curriculum/schedule.html?curriculumUuid=fixture')
function loadShare(failure) {
    return run(share, sharePage, async url => {
        const w = Number(new URL(url, sharePage).searchParams.get('week'))
        if (!w) return response({result:1, data:{curriculum:{maxWeek:3}}})
        if (w === 3 && failure) return failure()
        return response({result:1, data:{lessonArray:w === 2 ? [] : [{name:'Lab'}]}})
    })
}
test('Share keeps empty weeks but aborts incomplete snapshots; retry starts fresh', async () => {
    for (const failure of [() => {throw Error('offline')}, () => response({}, false),
        () => response({result:1,data:{}}), () => response({result:0})]) {
        const result = await loadShare(failure)
        assert.equal(result.ok, false)
        assert.equal(result.failedWeek, 3)
        assert.equal(result.requestId, 'test')
        assert.equal(result.data, undefined)
    }
    const retry = await loadShare()
    assert.equal(retry.ok, true)
    assert.deepEqual(JSON.parse(retry.data).weeks.map(w => w.rows.length), [1,0,1])
})
const row = {kcmc:'Lab',xqj:'5',jc:'3-4',zcd:'1-6周'}
function loadZf(host, desktop, mobile) {
    const base = new URL('https://' + host + '/webvpn/test/jwglxt/kbcx/index?xnm=2026&xqm=3')
    return run(zf, base, async url => {
        if (url.includes('xskbcxMobile')) {
            assert.equal(host, 'sec.gxcme.edu.cn')
            assert.ok(url.startsWith('/webvpn/test/jwglxt/kbcx/'))
            assert.ok(url.includes('xnm=2026&xqm=3'))
            return mobile()
        }
        return typeof desktop === "string" ? {ok:true,text:async()=>desktop} : response(desktop)
    })
}
test('Zhengfang desktop preserves true empty semesters and rejects missing or failed data', async () => {
    const standard = body => loadZf('example.org', body)
    assert.equal((await standard({kbList:[]})).emptySemester,true)
    assert.equal((await standard({kbList:[row]})).emptySemester,false)
    assert.equal((await standard({})).ok,false)
    assert.equal((await standard({success:false,kbList:[]})).ok,false)
})
test('GXCME mobile transport, schema and partial results never become an empty term', async () => {
    const mobile = callback => loadZf('sec.gxcme.edu.cn', {kbList:[]}, callback)
    for (const failure of [() => {throw Error('offline')}, () => response({kbList:[]},false),
        () => response({}), () => response({ok:false,kbList:[]}), () => response({code:500,kbList:[]}), () => response({kbList:[row,{}]}),
        () => ({ok:true,text:async()=>'<html>login</html>'})]) {
        const result = await mobile(failure)
        assert.equal(result.ok,false)
        assert.equal(result.data,undefined)
    }
    assert.equal((await mobile(() => response({kbList:[]}))).emptySemester,true)
    assert.deepEqual(JSON.parse((await mobile(() => response({kbList:[row]}))).data).kbList,[row])
    assert.equal((await loadZf('sec.gxcme.edu.cn',{kbList:[row]})).emptySemester,false)
})

test('Campus desktop-only message uses the school mobile page; generic login pages do not', async () => {
    const lesson = () => response({kbList:[row]})
    const campus = await loadZf('sec.gxcme.edu.cn', '没有访问权限!', lesson)
    assert.equal(campus.ok,true)
    assert.deepEqual(JSON.parse(campus.data).kbList,[row])
    assert.equal((await loadZf('example.org','没有访问权限!',lesson)).ok,false)
    assert.equal((await loadZf('sec.gxcme.edu.cn','<html>login</html>',lesson)).ok,false)
    assert.equal((await loadZf('sec.gxcme.edu.cn','没有访问权限!',() => response({},false))).ok,false)
})
