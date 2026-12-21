package com.imsx3d.classy.util

internal enum class GridCourseInfo(val key: String) {
    RoomFirst("room"), TeacherFirst("teacher"), RoomOnly("room_only"), TeacherOnly("teacher_only"), Hidden("none");

    fun fields(room: String, teacher: String): Pair<String, String> {
        val location = room.trim()
        val instructor = teacher.trim()
        return when (this) {
            RoomFirst -> if (location.isEmpty()) instructor to "" else location to instructor
            TeacherFirst -> if (instructor.isEmpty()) location to "" else instructor to location
            RoomOnly -> location to ""
            TeacherOnly -> instructor to ""
            Hidden -> "" to ""
        }
    }

    companion object {
        fun from(key: String) = entries.firstOrNull { it.key == key } ?: Hidden
    }
}
