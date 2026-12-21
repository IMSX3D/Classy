package com.imsx3d.classy.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "courses",
    indices = [Index("tableId"), Index("day"), Index("startWeek", "endWeek")],
    foreignKeys = [
        ForeignKey(
            entity = TimeTableEntity::class,
            parentColumns = ["id"],
            childColumns = ["tableId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    @ColumnInfo(name = "groupId") val groupId: String,

    @ColumnInfo(name = "tableId") val tableId: Long,

    @ColumnInfo(name = "courseName") val courseName: String,

    @ColumnInfo(name = "teacher") val teacher: String = "",

    @ColumnInfo(name = "room") val room: String = "",

    @ColumnInfo(name = "note") val note: String = "",

    @ColumnInfo(name = "alias", defaultValue = "") val alias: String = "",

    @ColumnInfo(name = "day") val day: Int,

    @ColumnInfo(name = "startNode") val startNode: Int,

    @ColumnInfo(name = "step") val step: Int,

    @ColumnInfo(name = "startWeek") val startWeek: Int,

    @ColumnInfo(name = "endWeek") val endWeek: Int,

    @ColumnInfo(name = "type") val type: Int = 0,

    @ColumnInfo(name = "color") val color: String,

    @ColumnInfo(name = "colorMode", defaultValue = "0") val colorMode: Int = 0,

    @ColumnInfo(name = "ownTime") val ownTime: Boolean = false,

    @ColumnInfo(name = "isIrregularNode", defaultValue = "0") val isIrregularNode: Boolean = false,

    @ColumnInfo(name = "isIrregularTime", defaultValue = "0") val isIrregularTime: Boolean = false,

    @ColumnInfo(name = "startTime") val startTime: String = "",

    @ColumnInfo(name = "endTime") val endTime: String = "",

    @ColumnInfo(name = "credit") val credit: Float = 0f,

    @ColumnInfo(name = "level") val level: Int = 0,

    @ColumnInfo(name = "colorRenderVersion", defaultValue = "'legacy'")
    val colorRenderVersion: String = CourseColorRenderVersion.LEGACY
) {
    fun inWeek(week: Int): Boolean {
        if (week < startWeek || week > endWeek) return false
        return when (type) {
            0 -> true
            1 -> week % 2 == 1
            2 -> week % 2 == 0
            3 -> true
            else -> true
        }
    }

    fun nodeString(context: android.content.Context): String =
        if (ownTime && startTime.isNotBlank() && endTime.isNotBlank()) {
            "$startTime-$endTime"
        } else {
            context.getString(
                com.imsx3d.classy.R.string.course_node_format,
                "$startNode-${startNode + step - 1}"
            )
        }

    fun shortNodeString(context: android.content.Context): String =
        if (ownTime && startTime.isNotBlank() && endTime.isNotBlank()) {
            "$startTime-$endTime"
        } else {
            context.getString(
                com.imsx3d.classy.R.string.course_period_range,
                startNode,
                startNode + step - 1
            )
        }

    fun normalizeNode(timeJson: String): CourseEntity {
        if (isIrregularNode) return this
        if (!ownTime || startTime.isBlank() || endTime.isBlank()) return this
        val mapped = com.imsx3d.classy.util.TimeTableUtils.timeToNode(startTime, endTime, timeJson)
            ?: return this
        return copy(startNode = mapped.first, step = mapped.second)
    }
}

object CourseColorMode {
    const val GROUP = 0
    const val AUTO = 1
    const val CUSTOM = 2
}

object CourseColorRenderVersion {
    const val LEGACY = "legacy"
    const val SAME_TONE_V1 = "same-tone-v1"
}
