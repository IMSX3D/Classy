package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwYethanParserTest {

    private fun loadJson(): String {
        val stream = javaClass.classLoader?.getResourceAsStream("jw_fixtures/yethan-schedule.json")
        assertNotNull("测试资源 jw_fixtures/yethan-schedule.json 应存在", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun parse() = JwYethanParser(loadJson()).generateCourseList()

    @Test
    fun `parses YETHAN schedule - total count`() {
        assertEquals("每个有效 classTime 段应为 1 个 JwCourse", 6, parse().size)
    }

    @Test
    fun `dunhao week enumeration - 7、10-12、14-15周 周三5节`() {
        val a = parse().filter { it.name == "测试课程A" && it.startNode == 5 }
        assertEquals("顿号枚举应拆出 3 个周次段", 3, a.size)
        val weeks = a.map { it.startWeek to it.endWeek }.sortedBy { it.first }
        assertEquals(listOf(7 to 7, 10 to 12, 14 to 15), weeks)
        assertTrue(a.all { it.day == 3 })
        assertTrue(a.all { it.startNode == 5 && it.endNode == 5 })
    }

    @Test
    fun `contiguous week range - 1-17周`() {
        val b = parse().first { it.name == "测试课程B" }
        assertEquals(5, b.day)
        assertEquals(3, b.startNode)
        assertEquals(4, b.endNode)
        assertEquals(1, b.startWeek)
        assertEquals(17, b.endWeek)
        assertEquals(0, b.type)
    }

    @Test
    fun `teacher kept whole from staffName`() {
        val a = parse().first { it.name == "测试课程A" }
        assertEquals("教师甲", a.teacher)
    }

    @Test
    fun `place bracket discrimination - room(campus)(teacher)`() {
        val a = parse().first { it.name == "测试课程A" && it.startNode == 5 }
        assertEquals("X30547(犀浦)", a.room)
    }

    @Test
    fun `place bracket discrimination - room(teacher) no campus with space`() {
        val a = parse().filter { it.name == "测试课程A" && it.startNode != 5 }
        assertEquals(1, a.size)
        assertEquals("X5218", a.single().room)
    }

    @Test
    fun `place bracket discrimination - bare room with campus kept whole`() {
        val b = parse().first { it.name == "测试课程B" }
        assertEquals("单括号是校区不是教师, 原样保留", "北区田径场(犀浦)", b.room)
    }

    @Test
    fun `place bracket discrimination - Online(teacher)`() {
        val c = parse().first { it.name == "测试课程C" }
        assertEquals(1, c.day)
        assertEquals(1, c.startNode)
        assertEquals(1, c.endNode)
        assertEquals(3, c.startWeek)
        assertEquals("Online", c.room)
    }

    @Test
    fun `confidence anchors on course-schedule marker`() {
        val p = JwYethanParser(loadJson())
        assertTrue("student-course-schedule 锚点应有置信度", p.confidence() >= 80)
        assertTrue(p.matchedFeatures().isNotEmpty())
        assertEquals(0, JwYethanParser("random text").confidence())
    }

    @Test
    fun `empty and malformed input - graceful`() {
        assertEquals(0, JwYethanParser("").let { runCatching { it.generateCourseList() }.getOrDefault(emptyList()) }.size)
        assertEquals(0, JwYethanParser("not json").let { runCatching { it.generateCourseList() }.getOrDefault(emptyList()) }.size)
        assertEquals(0, JwYethanParser("""{"code":"00000","data":null}""").generateCourseList().size)
    }

    @Test
    fun `expired session code A0422 yields empty list`() {
        val p = JwYethanParser("""{"code":"A0422","message":"登录失效"}""")
        assertEquals(0, p.generateCourseList().size)
        assertTrue(p.confidence() > 0)
    }

    @Test
    fun `registry dispatches yethan json to JwYethanParser`() {
        val (courses, attempts) = JwParserRegistry.selectBest(loadJson(), "yethan")
        assertEquals(6, courses.size)
        val attempt = attempts.firstOrNull { it.type == "yethan" }
        assertEquals("yethan 行必须被尝试", "yethan", attempt?.type)
        assertTrue("YETHAN parser 置信度应 >= 80", (attempt?.confidence ?: 0) >= 80)
    }

    @Test
    fun `detectProtocolFromUrl routes yhxt swjtu edu cn to yethan type`() {
        assertEquals("yethan", JwImportViewModel.detectProtocolFromUrlForTest("https://yhxt.swjtu.edu.cn/study/teach/course/stu-course-list"))
        assertEquals("yethan", JwImportViewModel.detectProtocolFromUrlForTest("https://yhxt.swjtu.edu.cn/"))
        assertEquals("URL 含 swjtu.edu.cn 但非 yhxt host 不得误判",
            null, JwImportViewModel.detectProtocolFromUrlForTest("https://jwc.swjtu.edu.cn/"))
    }

    @Test
    fun `YETHAN entry in schools json is registered and supported`() {
        val text = javaClass.classLoader?.getResourceAsStream("jw/schools.json")
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        assertNotNull(text)
        val swjtu = JwImportViewModel.parseSchoolsJson(text!!).single { it.name == "西南交通大学" }
        assertEquals("yethan", swjtu.type)
        assertEquals(JwProtocol.TYPE_YETHAN, swjtu.type)
        assertEquals("https://yhxt.swjtu.edu.cn/", swjtu.url)
        assertTrue(swjtu.isSupported)
        assertEquals("xinanjiaotongdaxue", swjtu.sortKeyFull)
    }

    @Test
    fun `ALL_TYPES contains yethan right after bjtu`() {
        assertTrue("ALL_TYPES 必须含 TYPE_YETHAN", JwProtocol.ALL_TYPES.contains(JwProtocol.TYPE_YETHAN))
        val idxBjtu = JwProtocol.ALL_TYPES.indexOf(JwProtocol.TYPE_BJTU)
        val idxYethan = JwProtocol.ALL_TYPES.indexOf(JwProtocol.TYPE_YETHAN)
        assertTrue("yethan 应紧跟 bjtu (同为自建 JSON 族)", idxYethan == idxBjtu + 1)
    }
}
