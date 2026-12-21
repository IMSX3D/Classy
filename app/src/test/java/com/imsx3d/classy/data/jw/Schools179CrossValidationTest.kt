package com.imsx3d.classy.data.jw

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Schools179CrossValidationTest {

    private val schoolsJson: String by lazy {
        File("src/main/assets/schools.json").readText(Charsets.UTF_8)
    }

    private fun entries(): List<Pair<String, org.json.JSONObject>> {
        val arr = JSONArray(schoolsJson)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            o.optString("name", "") to o
        }
    }

    private fun entryOf(name: String): org.json.JSONObject? =
        entries().firstOrNull { it.first == name }?.second


    @Test
    fun `caie-org sold domain must never appear`() {
        assertFalse(schoolsJson.contains("caie.org/"))
    }

    @Test
    fun `private RFC1918 urls must never appear`() {
        val re = Regex("""https?://(10\.|172\.(1[6-9]|2\d|3[01])\.|192\.168\.)""")
        val hits = re.findAll(schoolsJson).map { it.value }.toList()
        assertTrue("schools.json 含 RFC1918 私网地址: $hits", hits.isEmpty())
    }


    @Test
    fun `dead-entry schools must point at verified new hosts`() {
        val mustContain = mapOf(
            "郑州大学西亚斯国际学院" to "jwxt.sias.edu.cn",
            "徐州医科大学" to "jwpt.xzhmu.edu.cn",
            "徐州幼儿师范高等专科学校" to "jwgl.xzyz.edu.cn",
            "浙江农林大学" to "jwxt.zafu.edu.cn",
            "浙江财经大学" to "jwxt.zufe.edu.cn",
            "齐鲁工业大学" to "jw.qlu.edu.cn",
            "南宁师范大学" to "jw.nnnu.edu.cn",
            "南昌大学" to "jwpt.ncu.edu.cn",
            "南京师范大学中北学院" to "zbjw.nnudy.edu.cn",
            "辽宁工业大学" to "jwglxt.lnut.edu.cn",
            "西安外事学院" to "jwxt.xaiu.edu.cn",
            "西南民族大学" to "jwglxt/xtgl/login_slogin.html",
            "中国矿业大学徐海学院" to "jwxt.cumtxh.cn",
            "成都理工大学工程技术学院" to "jwgl.cdutetc.cn",
            "长春大学" to "jwxt.ccu.edu.cn",
            "杭州电子科技大学" to "newjw.hdu.edu.cn",
            "广东海洋大学" to "jw.gdou.edu.cn",
            "湖南城市学院" to "rzpt.hncu.edu.cn",
            "嘉兴南湖学院" to "jwzx.jxnhu.edu.cn",
            "济南大学" to "jwgl.ujn.edu.cn",
            "江苏工程职业技术学院" to "jw.jcet.edu.cn",
            "青岛科技大学" to "jwglxt.qust.edu.cn",
            "湖南科技大学" to "kdjw.hnust.edu.cn",
            "湖南科技大学潇湘学院" to "xxjw.hnust.edu.cn",
            "四川大学" to "zhjw.scu.edu.cn",
            "潍坊学院" to "jw.wfu.edu.cn",
            "重庆交通大学" to "jwgln.cqjtu.edu.cn",
            "福建师范大学" to "jwglxt.fjnu.edu.cn/jwglxt/",
            "河南工程学院" to "jwgl.haue.edu.cn",
            "四川轻化工大学" to "jwgl.suse.edu.cn",
            "苏州科技大学天平学院" to "tpjw-n.usts.edu.cn",
            "山西工程技术学院" to "xsjw.sxit.edu.cn",
            "湖北医药学院" to "https://jw.hbmu.edu.cn",
            "山东第二医科大学" to "jwgl.sdsmu.edu.cn",
            "哈尔滨商业大学" to "jw.hrbcu.edu.cn",
        )
        val bad = mustContain.mapNotNull { (name, frag) ->
            val e = entryOf(name)
            when {
                e == null -> name to "(条目缺失)"
                !e.optString("url").contains(frag) -> name to e.optString("url")
                else -> null
            }
        }
        assertEquals("入口未指向验证过的新 host: $bad", 0, bad.size)
    }


    @Test
    fun `re-typed schools must carry verified protocol types`() {
        val expectType = mapOf(
            "郑州大学西亚斯国际学院" to "classic_eams",
            "郑州航空工业管理学院" to "classic_eams",
            "西安建筑科技大学" to "classic_eams",
            "齐鲁工业大学" to "zf_new",
            "浙江万里学院" to "zf_new",
            "湖南城市学院" to "qz",
            "华南农业大学" to "qz",
            "潍坊学院" to "qz",
            "渭南师范学院" to "zf_new",
            "茂名职业技术学院" to "zf_new",
            "西安外事学院" to "zf_new",
            "辽宁工业大学" to "zf_new",
        )
        val bad = expectType.mapNotNull { (name, type) ->
            val e = entryOf(name)
            when {
                e == null -> name to "(条目缺失,期望 $type)"
                e.optString("type") != type -> name to "${e.optString("type")} (期望 $type)"
                else -> null
            }
        }
        assertEquals("协议 type 与实测指纹不符: $bad", 0, bad.size)
    }


    @Test
    fun `renamed schools must use new official names`() {
        assertTrue(entryOf("山东第二医科大学") != null)
        assertTrue(entryOf("嘉兴南湖学院") != null)
        assertTrue(entryOf("信阳师范大学") != null)
        for (old in listOf("滨州医学院", "嘉兴学院南湖学院", "信阳师范学院")) {
            assertFalse("旧校名 '$old' 不应残留", entries().any { it.first == old })
        }
        val xinyang = entryOf("信阳师范大学")!!
        assertTrue(xinyang.getJSONArray("aliases").let { a -> (0 until a.length()).any { a.getString(it) == "信阳师院" } })
    }


    @Test
    fun `removed zombie entries must stay deleted`() {
        assertEquals(
            "僵尸条目不应存在",
            emptyList<String>(),
            entries().map { it.first }.filter {
                it in setOf("广西大学行健文理学院", "广东环境保护工程职业学院", "广西师范学院")
            },
        )
    }


    @Test
    fun `school count includes upstream and Sainz entries`() {
        assertEquals(352, entries().size)
    }

    @Test
    fun `jlbtc entry pinned to chaoxing collector evidence`() {
        val e = entryOf("吉林工商学院")
        assertTrue("吉林工商学院 条目缺失", e != null)
        assertTrue("入口应为 jwxt.jlbtc.edu.cn", e!!.optString("url").contains("jwxt.jlbtc.edu.cn"))
        assertEquals("应为 chaoxing (Powered by ChaoXing 采集包实锤)", "chaoxing", e.optString("type"))
    }

    @Test
    fun `ysu entry pinned to collector and replay evidence`() {
        val e = entryOf("燕山大学")
        assertTrue("燕山大学 条目缺失", e != null)
        val url = e!!.optString("url")
        assertTrue("入口应为 cer.ysu.edu.cn 统一身份认证", url.contains("cer.ysu.edu.cn/authserver/login"))
        assertTrue("service 应回调 yjsxt casLogin", url.contains("yjsxt.ysu.edu.cn%2Fapi%2FcasLogin%2Fysu"))
        assertEquals("应为 boya_pp (博雅研究生平台实锤)", "boya_pp", e.optString("type"))
        assertEquals("应为 grad_supported (研究生入口)", "grad_supported", e.optString("status"))
    }


    @Test
    fun `gdmu entry pinned to collector evidence`() {
        val e = entryOf("广东医科大学")
        assertTrue("广东医科大学 条目缺失", e != null)
        assertTrue("广东医科大学 入口应为 jw.gdmu.edu.cn", e!!.optString("url").contains("jw.gdmu.edu.cn"))
        assertEquals("广东医科大学 应为 zf_new (zftal-ui-v5 + /kbcx/ 菜单实锤)", "zf_new", e.optString("type"))
    }

    @Test
    fun `gzhmu entry pinned to official qz evidence`() {
        val e = entryOf("广州医科大学")
        assertTrue("广州医科大学 条目缺失", e != null)
        assertTrue("广州医科大学 入口应含 /jsxsd", e!!.optString("url").contains("/jsxsd"))
        assertEquals("广州医科大学 应为 qz (官方通知'强智教务管理系统'+jsxsd 路径)", "qz", e.optString("type"))
    }


    @Test
    fun `UCAS entry URL must point at SEP auth gateway (not xkgo schedule)`() {
        val e = entryOf("中国科学院大学")
        assertTrue("中国科学院大学 条目缺失", e != null)
        val url = e!!.optString("url")
        assertTrue("UCAS 入口应指向 SEP 门户根: $url", url.startsWith("https://sep.ucas.ac.cn/"))
        assertFalse("UCAS 入口禁指向 xkgo 课表 URL: $url", url.contains("xkgo.ucas.ac.cn"))
    }
}
