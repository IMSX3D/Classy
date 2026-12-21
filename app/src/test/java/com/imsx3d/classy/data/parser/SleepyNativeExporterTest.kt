package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import org.junit.Assert.*
import org.junit.Test

class SleepyNativeExporterTest {

    private fun parse(text: String) = ScheduleParser.parse(text, 1L).getOrThrow()

    private fun table(
        name: String = "测试表",
        startDate: String = "2026-03-02",
        maxWeek: Int = 20,
        nodesPerDay: Int = 12,
        timeJson: String = com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON
    ) = TimeTableEntity(
        id = 1, name = name, startDate = startDate,
        maxWeek = maxWeek, nodesPerDay = nodesPerDay,
        timeJson = timeJson, color = "#FF6750A4", isDefault = true
    )

    private fun course(
        name: String, day: Int = 1, startNode: Int = 1, step: Int = 2,
        startWeek: Int = 1, endWeek: Int = 16, type: Int = 0,
        teacher: String = "", room: String = "", note: String = "",
        color: String = "#FF6750A4", groupId: String = "",
        ownTime: Boolean = false, startTime: String = "", endTime: String = ""
    ) = CourseEntity(
        id = 0, groupId = groupId, tableId = 1, courseName = name,
        teacher = teacher, room = room, note = note, day = day,
        startNode = startNode, step = step, startWeek = startWeek, endWeek = endWeek,
        type = type, color = color, ownTime = ownTime,
        startTime = startTime, endTime = endTime
    )


    @Test fun roundTrip_minimal() {
        val doc = "#sleepy-v1\nC高数|2|1-2"
        val r = parse(doc)
        val out = SleepyNativeExporter.exportFile(r.tableName, r.startDate, r.maxWeek, r.nodesPerDay, r.timeJson, r.courses)
        val r2 = parse(out)
        assertEquals(1, r2.courses.size)
        assertEquals(r.courses[0].courseName, r2.courses[0].courseName)
        assertEquals(r.courses[0].day, r2.courses[0].day)
        assertEquals(r.courses[0].startNode, r2.courses[0].startNode)
        assertEquals(r.courses[0].step, r2.courses[0].step)
        assertEquals(r.courses[0].startWeek, r2.courses[0].startWeek)
        assertEquals(r.courses[0].endWeek, r2.courses[0].endWeek)
        assertEquals(r.courses[0].type, r2.courses[0].type)
    }

    @Test fun roundTrip_fullTable_example3() {
        val courses = listOf(
            course("高等数学A", day=1, startNode=1, step=2, startWeek=1, endWeek=16, type=0, teacher="张三", room="A101", color="#FFEADDFF", groupId="g1"),
            course("高等数学A", day=3, startNode=3, step=2, startWeek=1, endWeek=16, type=0, teacher="张三", room="B202", groupId="g1"),
            course("大学英语", day=2, startNode=3, step=2, startWeek=1, endWeek=15, type=1, teacher="李四", room="C301", groupId="g2"),
            course("数据结构", day=2, startNode=3, step=2, startWeek=2, endWeek=16, type=2, teacher="王五", room="C302", color="#FF388E3C", groupId="g3"),
            course("体育", day=4, startNode=5, step=2, startWeek=3, endWeek=4, type=3, teacher="赵六", room="田径场", groupId="g4"),
            course("物理实验", day=5, startNode=8, step=2, startWeek=8, endWeek=8, type=3, teacher="钱七", room="实验楼501", note="穿实验服", groupId="g5"),
            course("Java实战", day=4, startNode=9, step=3, startWeek=1, endWeek=16, type=0, teacher="孙八", room="机房", ownTime=true, startTime="19:00", endTime="21:30", groupId="g6"),
            course("电磁场", day=2, startNode=6, step=2, startWeek=1, endWeek=8, type=0, teacher="周九", room="F405", groupId="g7"),
            course("电磁场", day=2, startNode=6, step=2, startWeek=11, endWeek=16, type=0, teacher="周九", room="F405", groupId="g7"),
            course("影视鉴赏", day=7, startNode=6, step=1, startWeek=10, endWeek=16, type=2, room="D001", note="A|B候选", groupId="g8")
        )
        val out = SleepyNativeExporter.exportFile("软件工程2026春", "2026-03-02", 20, 12,
            """[{"node":1,"start":"08:30","end":"09:15"},{"node":3,"start":"10:00","end":"10:45"},{"node":4,"start":"10:55","end":"11:40"},{"node":5,"start":"14:00","end":"14:45"},{"node":7,"start":"16:00","end":"16:45"},{"node":8,"start":"16:55","end":"17:40"},{"node":9,"start":"19:00","end":"19:45"},{"node":10,"start":"19:55","end":"20:40"},{"node":11,"start":"20:50","end":"21:35"},{"node":12,"start":"21:45","end":"22:30"}]""",
            courses)
        val r = parse(out)
        assertTrue("dropped=${r.droppedLines} warnings=${r.warnings}", r.droppedLines.isEmpty())
        assertTrue("warnings=${r.warnings}", r.warnings.isEmpty())
        assertEquals(courses.size, r.courses.size)
        val key = { c: CourseEntity -> "${c.courseName}|${c.day}|${c.startNode}|${c.startWeek}-${c.endWeek}" }
        val inByKey = courses.groupBy(key)
        val outByKey = r.courses.groupBy(key)
        assertEquals("keys", inByKey.keys, outByKey.keys)
        for ((k, ins) in inByKey) {
            val outs = outByKey[k] ?: error("missing key $k")
            assertEquals("key $k size", ins.size, outs.size)
            for ((i, c) in ins.withIndex()) {
                assertEquals(c.courseName, outs[i].courseName)
                assertEquals(c.teacher, outs[i].teacher)
                assertEquals(c.room, outs[i].room)
                assertEquals(c.note, outs[i].note)
                assertEquals(c.day, outs[i].day)
                assertEquals(c.startNode, outs[i].startNode)
                assertEquals(c.step, outs[i].step)
                assertEquals(c.startWeek, outs[i].startWeek)
                assertEquals(c.endWeek, outs[i].endWeek)
                assertEquals(c.type, outs[i].type)
                assertEquals("key=$k idx=$i color", c.color.uppercase(), outs[i].color.uppercase())
            }
        }
        val groupMap = mutableMapOf<String, String>()
        for ((i, c) in courses.withIndex()) {
            val oc = r.courses.first { key(it) == key(c) && it.note == c.note }
            groupMap[c.groupId]?.let { assertEquals("group drift for ${c.groupId}", it, oc.groupId) }
            groupMap[c.groupId] = oc.groupId
        }
        val java = r.courses.first { it.courseName == "Java实战" }
        assertTrue(java.ownTime); assertEquals("19:00", java.startTime); assertEquals("21:30", java.endTime)
        val movie = r.courses.first { it.courseName == "影视鉴赏" }
        assertEquals("A|B候选", movie.note)
    }


    @Test fun byteLevel_roundTrip() {
        val t = table()
        val cs = listOf(
            course("高数", day=1, startNode=1, step=2, startWeek=1, endWeek=16, type=0, teacher="张三", room="A101", color="#FFEADDFF", groupId="g1"),
            course("英语", day=2, startNode=3, step=2, startWeek=1, endWeek=15, type=1, teacher="李四", room="C301", groupId="g2")
        )
        val first = SleepyNativeExporter.exportFile(t.name, t.startDate, t.maxWeek, t.nodesPerDay, t.timeJson, cs)
        val parsed = parse(first)
        val second = SleepyNativeExporter.exportFile(parsed.tableName, parsed.startDate, parsed.maxWeek, parsed.nodesPerDay, parsed.timeJson, parsed.courses)
        val stripChk = { s: String -> s.lineSequence().filter { !it.startsWith("z|") }.joinToString("\n") }
        assertEquals(stripChk(first), stripChk(second))
    }


    @Test fun scatteredWeek_partition() {
        val courses = listOf(
            course("散课", day=1, startNode=1, step=2, startWeek=1, endWeek=16, type=3, groupId="g1"),
            course("散课", day=1, startNode=1, step=2, startWeek=11, endWeek=16, type=3, groupId="g1")
        )
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", courses)
        assertTrue(out.contains("\nC散课|1|1-2|1-16定|g1\n") || out.contains("\nC散课|1|1-2|1-16定|"))
        val parsed = parse(out)
        assertEquals(2, parsed.courses.size)
        assertEquals(parsed.courses[0].groupId, parsed.courses[1].groupId)
    }


    @Test fun sameNameDifferentGroups_mustEmitToken() {
        val courses = listOf(
            course("同名", day=1, startNode=1, step=1, groupId="g1"),
            course("同名", day=2, startNode=1, step=1, groupId="g2")
        )
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", courses)
        val lines = out.lineSequence().filter { it.startsWith("C同名") }.toList()
        assertEquals(2, lines.size)
        for (l in lines) {
            val cols = l.split("|")
            val token = cols.last()
            assertTrue("empty token in: $l", token.isNotEmpty())
        }
    }


    @Test fun ndPreset_collapsed() {
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12,
            com.imsx3d.classy.util.TimeTableUtils.DEFAULT_TIME_JSON, emptyList())
        assertTrue(out.contains("\nNd\n") || out.endsWith("Nd"))
        val parsed = parse(out)
        val nodes = com.imsx3d.classy.util.TimeTableUtils.parseNodes(parsed.timeJson)
        assertEquals(12, nodes.size)
    }

    @Test fun sparseTimeTable_notCollapsedToNd() {
        val custom = """[{"node":1,"start":"08:00","end":"08:45"}]"""
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, custom, emptyList())
        assertTrue("out=$out", out.contains("N1|"))
        assertFalse(out.contains("\nNd\n") || out.endsWith("Nd"))
    }


    @Test fun chkWritten_inFileMode() {
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(course("高数")))
        assertTrue(out.contains("z|chk=crc32:"))
        val m = Regex("""chk=crc32:([0-9a-f]{8})""").find(out)
        assertNotNull(m)
    }


    @Test fun shareText_wrappedNoChk() {
        val out = SleepyNativeExporter.exportShareText("t", "2026-03-02", 20, 12, "", listOf(course("高数")))
        assertTrue(out.startsWith("【来自 Classy 课表】"))
        assertTrue(out.contains("<<<CLASSY-BEGIN>>>"))
        assertTrue(out.contains("<<<CLASSY-END>>>"))
        assertFalse(out.contains("z|chk="))
    }


    @Test fun paletteOutput_compactIndex() {
        val c = course("课", color = "#FFEADDFF")
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(c))
        assertTrue("out=$out", out.contains("\nC课|1|1-2|1-16|||1|||\n") || out.contains("\nC课|1|1-2|1-16|||1|||"))
    }

    @Test fun customHexOutput_6digit() {
        val c = course("课", color = "#FF388E3C")
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(c))
        assertTrue("out=$out", out.contains("|#388E3C|"))
    }

    @Test fun customHexOutput_9digit_keptForTransparency() {
        val c = course("课", color = "#80388E3C")
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(c))
        assertTrue("out=$out", out.contains("|#80388E3C|"))
    }

    @Test fun autoColor_empty() {
        val c = course("课", color = "#FF6750A4")
        val out = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(c))
        assertTrue("out=$out", out.contains("\nC课|1|1-2|1-16||||||"))
    }


    @Test fun byteLevel_densityAnchor() {
        val out1 = SleepyNativeExporter.exportFile("t", "2026-03-02", 20, 12, "", listOf(course("高数", day=2, startNode=1, step=2)))
        assertTrue("len=${out1.length} out=$out1", out1.length <= 100)
    }
}
