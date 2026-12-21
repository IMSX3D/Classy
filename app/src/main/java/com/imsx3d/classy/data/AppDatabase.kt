package com.imsx3d.classy.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.imsx3d.classy.data.dao.CourseDao
import com.imsx3d.classy.data.dao.ImportDraftDao
import com.imsx3d.classy.data.dao.PeriodTableDao
import com.imsx3d.classy.data.dao.TimeTableDao
import com.imsx3d.classy.data.entity.CourseEntity
import com.imsx3d.classy.data.entity.ImportDraftEntity
import com.imsx3d.classy.data.entity.PeriodTableEntity
import com.imsx3d.classy.data.entity.TimeTableEntity

@Database(
    entities = [CourseEntity::class, TimeTableEntity::class, PeriodTableEntity::class, ImportDraftEntity::class],
    version = 11,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun courseDao(): CourseDao
    abstract fun timeTableDao(): TimeTableDao
    abstract fun periodTableDao(): PeriodTableDao
    abstract fun importDraftDao(): ImportDraftDao

    companion object {
        private const val DB_NAME = "sleepy.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
