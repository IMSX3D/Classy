package com.imsx3d.classy.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "import_drafts")
data class ImportDraftEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "sourceType", defaultValue = "") val sourceType: String = "",
    @ColumnInfo(name = "sourceUrl", defaultValue = "") val sourceUrl: String = "",
    @ColumnInfo(name = "payloadJson") val payloadJson: String,
    @ColumnInfo(name = "createdAt") val createdAt: Long,
    @ColumnInfo(name = "updatedAt") val updatedAt: Long,
)
