package com.imsx3d.classy.data.parser

import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.TimeTableEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportNodesRoundTripTest {

    private fun table13() = TimeTableEntity(
        id = 1,
        name = "13节表",
        startDate = "2026-02-23",
        maxWeek = 18,
        nodesPerDay = 13,
        timeJson = """[{"node":1,"start":"08:00","end":"08:45"},{"node":12,"start":"21:00","end":"21:45"},{"node":13,"start":"21:50","end":"22:35"}]""",
        color = "#FF6750A4",
        isDefault = true
    )

    private fun courses13() = listOf(
        CourseEntity(
            id = 0, groupId = "", tableId = 1,
            courseName = "补实验", teacher = "李平", room = "11#2003",
            day = 4, startNode = 11, step = 3,
            startWeek = 6, endWeek = 6, type = 0,
            color = "#FF6750A4"
        )
    )

    private fun assertNodes13(parsed: ScheduleParser.ParseResult, fmt: String) {
        assertEquals("[$fmt] 课程节次 startNode=11 step=3 全保真", 11, parsed.courses[0].startNode)
        assertEquals("[$fmt] step=3 全保真", 3, parsed.courses[0].step)
        assertEquals("[$fmt] 13 节能力 round-trip 后必须仍是 13", 13, parsed.nodesPerDay)
    }

    @Test
    fun shareText_roundTrip_preserves_13_nodes() {
        val exported = ScheduleExporter.exportWakeUpShareText(table13(), courses13())
        val parsed = ScheduleParser.parse(exported, defaultTableId = 999L).getOrThrow()
        assertNodes13(parsed, "shareText")
    }

    @Test
    fun wakeUpJson_roundTrip_preserves_13_nodes_and_time() {
        val exported = ScheduleExporter.exportWakeUpJson(table13(), courses13())
        val parsed = ScheduleParser.parse(exported, defaultTableId = 999L).getOrThrow()
        assertNodes13(parsed, "json")
        assertTrue("[json] timeJson 应保留作息", parsed.timeJson.isNotBlank())
        val nodes = com.imsx3d.classy.util.TimeTableUtils.parseNodes(parsed.timeJson)
        assertEquals("[json] timeJson 第13节不得丢", 13, nodes.maxOf { it.node })
    }

    @Test
    fun ics_roundTrip_preserves_13_nodes() {
        val exported = ScheduleExporter.exportIcs(table13(), courses13())
        val parsed = ScheduleParser.parse(exported, defaultTableId = 999L).getOrThrow()
        assertTrue("[ics] 应解析出课程", parsed.courses.isNotEmpty())
        assertNodes13(parsed, "ics")
    }
}
