package com.imsx3d.classy.data.diff

import com.imsx3d.classy.data.entity.CourseEntity

data class RowKey(
    val day: Int,
    val startNode: Int,
    val step: Int,
    val startWeek: Int,
    val endWeek: Int,
    val type: Int,
    val room: String,
    val teacher: String
) {
    companion object {
        fun of(c: CourseEntity) = RowKey(
            day = c.day,
            startNode = c.startNode,
            step = c.step,
            startWeek = c.startWeek,
            endWeek = c.endWeek,
            type = c.type,
            room = c.room,
            teacher = c.teacher
        )
    }
}
