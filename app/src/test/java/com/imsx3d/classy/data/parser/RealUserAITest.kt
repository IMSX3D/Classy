package com.imsx3d.classy.data.parser
import org.junit.Test
import org.junit.Assert.*

/**
 * 合成的 Sleepy 协议课表，覆盖课程分组、转义和周次表示。
 */
class RealUserAITest {

    private val doc = """#sleepy-v1
C示例绘图 \(基础\)|1|1-2|1-12|示例教师 1|样板楼 01||||
C示例工具实训 \(上机\)|1|1-2|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|1|1-2|18定|示例教师 1|样板楼 01||||
C示例材料 \(综合\)|1|3-4|1-16|示例教师 3|样板楼 02||||
C示例工具实训 \(上机\)|1|3-4|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|1|3-4|18定|示例教师 1|样板楼 01||||
C示例听力 \(进阶\)|1|5-6|1-14|示例教师 4|样板楼 03||||
C示例制图 \(应用\)|2|1-2|1-16|示例教师 5|样板楼 04||||
C示例工具实训 \(上机\)|2|1-2|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|2|1-2|18定|示例教师 1|样板楼 01||||
C示例制图 \(应用\)|2|3-4|1-16|示例教师 5|样板楼 04||||
C示例工具实训 \(上机\)|2|3-4|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|2|3-4|18定|示例教师 1|样板楼 01||||
C示例运动3 \(练习\)|2|5-6|1-16|示例教师 6||||||
C示例工具 \(理论\)|2|7-8|1-14|示例教师 2|样板楼 05||||
C示例创作 \(专题\)|2|9-10|2定|示例教师 7|样板楼 04||||
C示例创作 \(专题\)|2|9-10|7定|示例教师 7|样板楼 04||||
C示例创作 \(专题\)|2|9-10|11定|示例教师 7|样板楼 04||||
C示例信号 \(应用\)|3|1-2|1-14|示例教师 8|样板楼 05||||
C示例工具实训 \(上机\)|3|1-2|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|3|1-2|18定|示例教师 1|样板楼 01||||
C示例信号 \(应用\)|3|3-4|1-14|示例教师 8|样板楼 05||||
C示例工具实训 \(上机\)|3|3-4|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|3|3-4|18定|示例教师 1|样板楼 01||||
C示例工具实训 \(上机\)|4|1-2|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|4|1-2|18定|示例教师 1|样板楼 01||||
C示例信号 \(应用\)|4|3-4|1-14|示例教师 8|样板楼 05||||
C示例工具实训 \(上机\)|4|3-4|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|4|3-4|18定|示例教师 1|样板楼 01||||
C示例材料 \(综合\)|4|5-6|2-16双|示例教师 3|样板楼 06||||
C示例听力 \(进阶\)|4|7-8|1-14|示例教师 4|样板楼 03||||
C示例工具 \(理论\)|4|9-10|1-14|示例教师 2|样板楼 05||||
C示例工具实训 \(上机\)|5|1-2|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|5|1-2|18定|示例教师 1|样板楼 01||||
C示例制图 \(应用\)|5|1-2|2-16双|示例教师 5|样板楼 04||||
C示例工具实训 \(上机\)|5|3-4|17定|示例教师 2|样板楼 01||||
C示例空间分析 \(基础\)|5|3-4|18定|示例教师 1|样板楼 01||||
C示例制图 \(应用\)|5|3-4|2-16双|示例教师 5|样板楼 04||||
C示例绘图 \(基础\)|5|5-6|1-12|示例教师 1|样板楼 01||||"""

    @Test fun fullImport_39Courses_allIn() {
        val r = ScheduleParser.parse(doc, 7L)
        assertTrue("失败: ${r.exceptionOrNull()}", r.isSuccess)
        val pr = r.getOrThrow()
        assertEquals(39, pr.courses.size)
        assertTrue("dropped=${pr.droppedLines}", pr.droppedLines.isEmpty())
        assertTrue("warnings=${pr.warnings}", pr.warnings.isEmpty())
    }

    @Test fun escapedParens_unescapedToLiteral() {
        val pr = ScheduleParser.parse(doc, 7L).getOrThrow()
        val first = pr.courses.first()
        assertEquals("示例绘图 (基础)", first.courseName)
    }

    @Test fun scatteredSingleWeeks_kept() {
        val pr = ScheduleParser.parse(doc, 7L).getOrThrow()
        val workshops = pr.courses.filter { it.courseName.contains("示例创作") }
        assertEquals(3, workshops.size)
        assertTrue(workshops.all { it.type == 3 && it.startWeek == it.endWeek })
        assertEquals(listOf(2, 7, 11), workshops.map { it.startWeek }.sorted())
    }

    @Test fun evenWeekCourse_type2() {
        val pr = ScheduleParser.parse(doc, 7L).getOrThrow()
        val materials = pr.courses.filter { it.courseName.contains("示例材料") }
        assertEquals(2, materials.size)
        // day1 那条每周, day4 那条双周
        val d1 = materials.first { it.day == 1 }
        assertEquals(0, d1.type); assertEquals(1, d1.startWeek); assertEquals(16, d1.endWeek)
        val d4 = materials.first { it.day == 4 }
        assertEquals(2, d4.type); assertEquals(2, d4.startWeek); assertEquals(16, d4.endWeek)
    }

    @Test fun trailingExtraColumn_silentlyIgnored() {
        // 含附加字段的一行只有教师，没有教室。
        val pr = ScheduleParser.parse(doc, 7L).getOrThrow()
        val pe = pr.courses.first { it.courseName.contains("示例运动3") }
        assertEquals("示例教师 6", pe.teacher)
        assertEquals("", pe.room)
        assertEquals(2, pe.day)
        assertEquals(5, pe.startNode)
    }

    @Test fun groups_sameNameShareGroup() {
        val pr = ScheduleParser.parse(doc, 7L).getOrThrow()
        // 重复出现的实训课共享组，同系列的理论课单独分组。
        val practical = pr.courses.filter { it.courseName.contains("示例工具实训") }.map { it.groupId }.distinct()
        val theory = pr.courses.filter { it.courseName == "示例工具 (理论)" }.map { it.groupId }.distinct()
        assertEquals(1, practical.size)
        assertEquals(1, theory.size)
        assertNotEquals(practical[0], theory[0])
    }
}
