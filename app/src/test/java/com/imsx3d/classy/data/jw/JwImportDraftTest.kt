package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class JwImportDraftTest {
    @Test fun `refresh target survives restore while legacy drafts create a table`() {
        val draft = snapshot.copy(refreshTableId = 42L)
        assertEquals(draft, JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(draft)))
        val legacy = org.json.JSONObject(JwImportDraftCodec.toJson(snapshot)).apply { remove("refreshTableId") }
        assertNull(JwImportDraftCodec.fromJson(legacy.toString())!!.refreshTableId)
    }


    @Test fun `routine source survives draft save and restore including explicit unbound`() {
        for (id in listOf(null, -1L, 7L)) {
            val draft = snapshot.copy(selectedPeriodTableId = id)
            assertEquals(draft, JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(draft)))
        }
    }

    @Test fun `legacy draft keeps original create routine behavior`() {
        val json = org.json.JSONObject(JwImportDraftCodec.toJson(snapshot))
        json.remove("selectedPeriodTableId")
        assertEquals(-1L, JwImportDraftCodec.fromJson(json.toString())?.selectedPeriodTableId)
    }

    @Test fun `invalid stored routine source cannot silently select another routine`() {
        for (id in listOf(0L, -2L)) {
            val json = org.json.JSONObject(JwImportDraftCodec.toJson(snapshot))
            json.put("selectedPeriodTableId", id)
            assertNull(JwImportDraftCodec.fromJson(json.toString()))
        }
    }

    @Test
    fun `login draft without courses restores school and phase`() {
        val login = snapshot.copy(courses = emptyList(), periods = emptyList(), phase = JwImportDraftPhase.WEBVIEW_LOGIN)
        assertEquals(login, JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(login)))
    }

    private val school = JwSchoolInfo(
        sortKey = "H",
        name = "哈尔滨工程大学",
        url = "https://jw.example.edu.cn",
        type = "qz",
        status = JwSchoolInfo.STATUS_SUPPORTED,
        aliases = listOf("哈工程"),
        sortKeyFull = "haerbingongchengdaxue",
        enableFetch = true,
    )

    private val snapshot = JwImportDraftSnapshot(
        school = school,
        courses = listOf(
            JwCourse(
                name = "高等数学",
                room = "教一101",
                teacher = "张老师",
                day = 1,
                startNode = 1,
                endNode = 2,
                startWeek = 1,
                endWeek = 16,
                type = 0,
            ),
            JwCourse(
                name = "实验课",
                room = "实验楼",
                teacher = "李老师",
                day = 3,
                startNode = 5,
                endNode = 5,
                startWeek = 2,
                endWeek = 8,
                type = 2,
            ),
        ),
        periods = listOf(
            JwImportDraftPeriod(1, "08:00", "08:45"),
            JwImportDraftPeriod(2, "08:55", "09:40"),
        ),
        termStartDate = "2026-09-07",
        tableName = "教务导入 - 哈工程",
        smartConfigJson = """{"enabled":true,"morningStart":"08:00"}""",
    )

    @Test
    fun `snapshot round trips all import confirmation fields`() {
        val decoded = JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(snapshot))

        assertEquals(snapshot, decoded)
        assertEquals(snapshot.smartConfigJson, decoded?.smartConfigJson)
    }

    @Test
    fun `optional school values remain distinguishable when absent`() {
        val minimal = snapshot.copy(
            school = JwSchoolInfo(sortKey = "X", name = "测试学校"),
            termStartDate = "",
            tableName = "",
            periods = emptyList(),
        )

        val decoded = JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(minimal))

        assertEquals(minimal, decoded)
        assertEquals(null, decoded?.school?.type)
        assertEquals(emptyList<String>(), decoded?.school?.aliases)
    }

    @Test
    fun `codec rejects unsupported version and missing required fields`() {
        assertNull(JwImportDraftCodec.fromJson("""{"schemaVersion":99}"""))
        assertNull(JwImportDraftCodec.fromJson("""{"schemaVersion":1,"school":{"name":""},"courses":[]}"""))
        assertNull(JwImportDraftCodec.fromJson("not-json"))
    }

    @Test
    fun `custom school schema 1 draft from actual capture restores as written`() {
        val restored = JwImportDraftCodec.fromJson(customCapture)
        assertEquals("", restored?.school?.sortKey)
        assertEquals("自定义教务", restored?.school?.name)
        assertEquals("http://127.0.0.1:18765/schedule", restored?.school?.url)
        assertNull(restored?.school?.catalogNumber)
        assertNull(restored?.school?.type)
        assertEquals(JwImportDraftPhase.CONFIGURE_CONFIRM, restored?.phase)
        assertEquals("PaperGrid", restored?.courses?.single()?.name)
        assertEquals(-1L, restored?.selectedPeriodTableId)
    }

    @Test
    fun `custom login draft round trips an inferred protocol and https url`() {
        val draft = snapshot.copy(
            school = JwSchoolInfo(sortKey = "", name = "Custom URL", url = "https://school.example/schedule", type = JwProtocol.TYPE_QZ),
            courses = emptyList(), periods = emptyList(), phase = JwImportDraftPhase.WEBVIEW_LOGIN,
        )
        assertEquals(draft, JwImportDraftCodec.fromJson(JwImportDraftCodec.toJson(draft)))
    }

    @Test
    fun `blank sort key is not accepted for invalid url or mixed catalog metadata`() {
        for (url in listOf("", "file:///tmp/schedule", "javascript:alert(1)", "https:/not-a-host",
            "https://user@school.example/schedule", "https://school.example:99999/schedule")) {
            val draft = JSONObject(customCapture)
            draft.getJSONObject("school").put("url", url)
            assertNull(url, JwImportDraftCodec.fromJson(draft.toString()))
        }
        for ((field, value) in listOf("sortKey" to " ", "sortKey" to JSONObject.NULL, "name" to "", "catalogNumber" to 12,
            "status" to JwSchoolInfo.STATUS_PENDING, "aliases" to JSONArray().put("Directory alias"), "sortKeyFull" to "school",
            "enableFetch" to true, "type" to "not-a-protocol")) {
            val draft = JSONObject(customCapture)
            draft.getJSONObject("school").put(field, value)
            assertNull(field, JwImportDraftCodec.fromJson(draft.toString()))
        }
        val missing = JSONObject(customCapture)
        missing.getJSONObject("school").remove("sortKey")
        assertNull(JwImportDraftCodec.fromJson(missing.toString()))
    }

    @Test
    fun `custom confirmation still requires intact course and period entries`() {
        val badCourse = JSONObject(customCapture)
        badCourse.getJSONArray("courses").getJSONObject(0).put("endWeek", 0)
        val noCourses = JSONObject(customCapture).put("courses", JSONArray())
        val badPeriod = JSONObject(customCapture)
        badPeriod.getJSONArray("periods").getJSONObject(0).put("node", 0)
        for (draft in listOf(badCourse, noCourses, badPeriod)) {
            assertNull(JwImportDraftCodec.fromJson(draft.toString()))
        }
    }

    @Test
    fun `codec rejects malformed course and period entries`() {
        val malformedCourse = """
            {
              "schemaVersion":1,
              "school":{"sortKey":"X","name":"测试学校"},
              "courses":[{"name":"","day":1,"startNode":1,"endNode":1,"startWeek":1,"endWeek":1}],
              "periods":[]
            }
        """.trimIndent()
        val malformedPeriod = """
            {
              "schemaVersion":1,
              "school":{"sortKey":"X","name":"测试学校"},
              "courses":[{"name":"课","day":1,"startNode":1,"endNode":1,"startWeek":1,"endWeek":1}],
              "periods":[{"node":0,"start":"08:00","end":"08:45"}]
            }
        """.trimIndent()

        assertNull(JwImportDraftCodec.fromJson(malformedCourse))
        assertNull(JwImportDraftCodec.fromJson(malformedPeriod))
    }

    @Test
    fun `json uses explicit schema and preserves course ordering`() {
        val json = JwImportDraftCodec.toJson(snapshot)

        assertTrue(json.contains("\"schemaVersion\":1"))
        assertTrue(json.indexOf("高等数学") < json.indexOf("实验课"))
        assertTrue(json.contains("\"type\":2"))
    }

    private val customCapture = """
        {"schemaVersion":1,"phase":"CONFIGURE_CONFIRM","school":{"sortKey":"","name":"自定义教务","url":"http://127.0.0.1:18765/schedule","type":null,"status":"supported","aliases":[],"sortKeyFull":"","enableFetch":false},"courses":[{"name":"PaperGrid","room":"Fixture Room","teacher":"Synthetic Staff","day":1,"startNode":1,"endNode":2,"startWeek":1,"endWeek":8,"type":0}],"periods":[{"node":1,"start":"","end":""},{"node":2,"start":"","end":""}],"termStartDate":"","tableName":"教务导入 - 自定义教务","smartConfigJson":"{\"totalPeriods\":2}","refreshTableId":null,"selectedPeriodTableId":-1}
    """.trimIndent()
}
