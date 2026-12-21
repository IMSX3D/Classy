package com.imsx3d.classy.data.jw

import org.junit.Assert.assertEquals
import org.junit.Test

class JwQzWithNodeParserTest {

    private fun loadFixture(name: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("jw/fixtures/qz_with_node/$name")
            ?: error("missing fixture: jw/fixtures/qz_with_node/$name")
        return stream.bufferedReader().use { it.readText() }
    }

    @Test
    fun `parses space branch - section comes from title text not grid position`() {
        val html = loadFixture("timetable_qzbr_withnode_space.html")
        val courses = JwQzWithNodeParser(html).generateCourseList()
        assertEquals(6, courses.size)

        val highMath = courses.first { it.name == "高等数学" }
        assertEquals(3, highMath.day)
        assertEquals(1, highMath.startNode)
        assertEquals(2, highMath.endNode)
        assertEquals(3, highMath.startWeek)
        assertEquals(15, highMath.endWeek)
        assertEquals(1, highMath.type)
    }

    @Test
    fun `parses split title branch - independent title week and title node`() {
        val html = loadFixture("timetable_qzbr_withnode_split_title.html")
        val courses = JwQzWithNodeParser(html).generateCourseList()
        assertEquals(5, courses.size)

        val highMath = courses.first { it.name == "高等数学" }
        assertEquals(3, highMath.day)
        assertEquals(1, highMath.startNode)
        assertEquals(1, highMath.type)

        val physics = courses.filter { it.name == "大学物理" }
        assertEquals(2, physics.size)
        assertEquals(5, physics[0].startNode)
        assertEquals(6, physics[0].endNode)
        assertEquals(5, physics[0].startWeek)
        assertEquals(15, physics[0].endWeek)
        assertEquals(17, physics[1].startWeek)
        assertEquals(17, physics[1].endWeek)
    }

    @Test
    fun `parses empty kbtable without exception`() {
        val html = loadFixture("timetable_kbtable_empty.html")
        val courses = JwQzWithNodeParser(html).generateCourseList()
        assertEquals(0, courses.size)
    }
}
