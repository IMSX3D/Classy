package com.imsx3d.classy.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.imsx3d.classy.data.entity.CourseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(courses: List<CourseEntity>): List<Long>

    @Update
    suspend fun update(course: CourseEntity)

    @Update
    suspend fun updateAll(courses: List<CourseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKeepId(course: CourseEntity): Long

    @Query("DELETE FROM courses WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM courses WHERE tableId = :tableId")
    suspend fun deleteByTableId(tableId: Long)

    @Query("DELETE FROM courses WHERE tableId = :tableId AND groupId = :groupId")
    suspend fun deleteByGroupId(tableId: Long, groupId: String)

    @Query("DELETE FROM courses")
    suspend fun deleteAll()

    @Query("SELECT * FROM courses")
    suspend fun getAll(): List<CourseEntity>

    @Query("SELECT tableId FROM courses WHERE groupId = :groupId LIMIT 1")
    suspend fun findTableByGroupId(groupId: String): Long?

    @Query("SELECT * FROM courses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CourseEntity?

    @Query("SELECT * FROM courses WHERE tableId = :tableId ORDER BY day, startNode, startWeek")
    fun observeByTable(tableId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE tableId = :tableId AND day = :day ORDER BY startNode")
    fun observeByTableAndDay(tableId: Long, day: Int): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE tableId = :tableId AND day = :day ORDER BY startNode")
    suspend fun getByTableAndDayOnce(tableId: Long, day: Int): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE tableId = :tableId ORDER BY day, startNode, startWeek")
    suspend fun getByTable(tableId: Long): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE tableId = :tableId AND groupId = :groupId")
    suspend fun getByGroupId(tableId: Long, groupId: String): List<CourseEntity>

    @Query("SELECT COUNT(*) FROM courses WHERE tableId = :tableId")
    suspend fun countByTable(tableId: Long): Int

    @Query("SELECT COUNT(*) FROM courses")
    suspend fun totalCount(): Int

    @Transaction
    suspend fun replaceAll(tableId: Long, courses: List<CourseEntity>) {
        deleteByTableId(tableId)
        insertAll(courses)
    }

    @Transaction
    suspend fun replaceGroup(tableId: Long, groupId: String, newCourses: List<CourseEntity>) {
        deleteByGroupId(tableId, groupId)
        insertAll(newCourses)
    }
}
