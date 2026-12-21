package com.imsx3d.classy.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.imsx3d.classy.util.TimeTableUtils

@Entity(tableName = "period_tables", indices = [Index("createdAt")])
data class PeriodTableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    @ColumnInfo(name = "name") val name: String,

    @ColumnInfo(name = "nodesPerDay") val nodesPerDay: Int = 12,

    @ColumnInfo(name = "timeJson") val timeJson: String = TimeTableUtils.DEFAULT_TIME_JSON,

    @ColumnInfo(name = "smartConfigJson") val smartConfigJson: String = "",

    @ColumnInfo(name = "createdAt") val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updatedAt") val updatedAt: Long = System.currentTimeMillis()
)
