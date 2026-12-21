package com.imsx3d.classy.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.imsx3d.classy.util.TimeTableUtils

@Entity(tableName = "time_tables")
data class TimeTableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    @ColumnInfo(name = "name") val name: String,

    @ColumnInfo(name = "startDate") val startDate: String,

    @ColumnInfo(name = "maxWeek") val maxWeek: Int = 20,

    @ColumnInfo(name = "nodesPerDay") val nodesPerDay: Int = 12,

    @ColumnInfo(name = "timeJson") val timeJson: String = TimeTableUtils.DEFAULT_TIME_JSON,

    @ColumnInfo(name = "color") val color: String = "#FF6750A4",

    @ColumnInfo(name = "isDefault") val isDefault: Boolean = false,

    @ColumnInfo(name = "smartConfigJson") val smartConfigJson: String = "",

    @ColumnInfo(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "periodTableId") val periodTableId: Long? = null,

    @ColumnInfo(name = "preBindSnapshotJson", defaultValue = "") val preBindSnapshotJson: String = "",

    @ColumnInfo(name = "jwSourceJson", defaultValue = "") val jwSourceJson: String = ""
) {
    fun hydratedWith(periodTable: PeriodTableEntity?): TimeTableEntity =
        if (periodTable == null) this else copy(
            nodesPerDay = periodTable.nodesPerDay,
            timeJson = periodTable.timeJson,
            smartConfigJson = periodTable.smartConfigJson
        )

    companion object {
        fun snapshotForBind(table: TimeTableEntity, targetId: Long): TimeTableEntity =
            table.copy(
                periodTableId = targetId,
                preBindSnapshotJson = org.json.JSONObject()
                    .put("t", table.timeJson)
                    .put("n", table.nodesPerDay)
                    .put("s", table.smartConfigJson)
                    .toString()
            )

        fun restoredForUnbind(table: TimeTableEntity): TimeTableEntity {
            val snapshot = if (table.preBindSnapshotJson.isBlank()) null
                else runCatching { org.json.JSONObject(table.preBindSnapshotJson) }.getOrNull()
            if (snapshot == null) return table.copy(periodTableId = null, preBindSnapshotJson = "")
            return table.copy(
                periodTableId = null,
                nodesPerDay = snapshot.optInt("n", table.nodesPerDay),
                timeJson = snapshot.optString("t", table.timeJson),
                smartConfigJson = snapshot.optString("s", table.smartConfigJson),
                preBindSnapshotJson = ""
            )
        }
    }
}