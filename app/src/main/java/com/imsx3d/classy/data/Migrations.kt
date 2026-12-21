package com.imsx3d.classy.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            ALTER TABLE courses
            ADD COLUMN colorMode INTEGER NOT NULL DEFAULT 0
        """.trimIndent())
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE courses ADD COLUMN isIrregularNode INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE courses ADD COLUMN isIrregularTime INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE courses SET isIrregularTime = 1 WHERE ownTime = 1")
    }
}

val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_5_6_STATEMENTS.forEach { db.execSQL(it) }
    }
}

val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_6_7_STATEMENTS.forEach { db.execSQL(it) }
    }
}

val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_7_8_SCHEMA_STATEMENTS.forEach { db.execSQL(it) }

        db.query(
            """
            SELECT id, name, nodesPerDay, timeJson, smartConfigJson, createdAt
            FROM time_tables
            ORDER BY id
            """.trimIndent()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val name = cursor.getString(1)
                val nodesPerDay = cursor.getInt(2)
                val timeJson = cursor.getString(3)
                val smartConfigJson = cursor.getString(4)
                val createdAt = cursor.getLong(5)
                db.execSQL(
                    """
                    INSERT INTO period_tables
                      (id, name, nodesPerDay, timeJson, smartConfigJson, createdAt, updatedAt)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(id, name, nodesPerDay, timeJson, smartConfigJson, createdAt, createdAt)
                )
                db.execSQL(
                    "UPDATE time_tables SET periodTableId = ? WHERE id = ?",
                    arrayOf(id, id)
                )
            }
        }
    }
}

val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_8_9_STATEMENTS.forEach { db.execSQL(it) }
    }
}

internal val MIGRATION_8_9_STATEMENTS: List<String> = listOf(
    "ALTER TABLE time_tables ADD COLUMN preBindSnapshotJson TEXT NOT NULL DEFAULT ''"
)

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE time_tables ADD COLUMN jwSourceJson TEXT NOT NULL DEFAULT ''")
    }
}

internal val MIGRATION_10_11_STATEMENTS = listOf(
    "ALTER TABLE courses ADD COLUMN colorRenderVersion TEXT NOT NULL DEFAULT 'legacy'"
)
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_10_11_STATEMENTS.forEach { db.execSQL(it) }
        com.imsx3d.classy.diagnostics.Diagnostics.record(com.imsx3d.classy.diagnostics.DiagnosticEvent.DATA,
            com.imsx3d.classy.diagnostics.DiagnosticField.STEP to "migration",
            com.imsx3d.classy.diagnostics.DiagnosticField.VERSION to 11,
            com.imsx3d.classy.diagnostics.DiagnosticField.RESULT to "success")
    }
}

val ALL_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_3_4,
    MIGRATION_4_5,
    MIGRATION_5_6,
    MIGRATION_6_7,
    MIGRATION_7_8,
    MIGRATION_8_9,
    MIGRATION_9_10,
    MIGRATION_10_11
)


internal val MIGRATION_5_6_STATEMENTS: List<String> = listOf(
    "ALTER TABLE courses ADD COLUMN alias TEXT NOT NULL DEFAULT ''"
)

internal val MIGRATION_6_7_STATEMENTS: List<String> = listOf(
    """
    CREATE TABLE IF NOT EXISTS import_drafts (
        id TEXT NOT NULL PRIMARY KEY,
        sourceType TEXT NOT NULL DEFAULT '',
        sourceUrl TEXT NOT NULL DEFAULT '',
        payloadJson TEXT NOT NULL,
        createdAt INTEGER NOT NULL,
        updatedAt INTEGER NOT NULL
    )
    """.trimIndent(),
)

internal val MIGRATION_7_8_SCHEMA_STATEMENTS: List<String> = listOf(
    """
    CREATE TABLE period_tables (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        name TEXT NOT NULL,
        nodesPerDay INTEGER NOT NULL,
        timeJson TEXT NOT NULL,
        smartConfigJson TEXT NOT NULL,
        createdAt INTEGER NOT NULL,
        updatedAt INTEGER NOT NULL )
    """.trimIndent(),
    "CREATE INDEX index_period_tables_createdAt ON period_tables(createdAt)",
    "ALTER TABLE time_tables ADD COLUMN periodTableId INTEGER"
)
