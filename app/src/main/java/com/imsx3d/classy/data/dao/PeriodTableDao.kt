package com.imsx3d.classy.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.imsx3d.classy.data.entity.PeriodTableEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodTableDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(table: PeriodTableEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tables: List<PeriodTableEntity>)

    @Update
    suspend fun update(table: PeriodTableEntity)

    @Query("DELETE FROM period_tables WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM period_tables")
    suspend fun deleteAll()

    @Query("SELECT * FROM period_tables WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PeriodTableEntity?

    @Query("SELECT * FROM period_tables WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<PeriodTableEntity?>

    @Query("SELECT * FROM period_tables ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PeriodTableEntity>>

    @Query("SELECT * FROM period_tables ORDER BY createdAt DESC")
    suspend fun getAll(): List<PeriodTableEntity>

    @Query("SELECT COUNT(*) FROM period_tables")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM time_tables WHERE periodTableId = :id")
    suspend fun boundTableCount(id: Long): Int

    @Query("SELECT id FROM time_tables WHERE periodTableId = :id")
    suspend fun boundTableIds(id: Long): List<Long>
}
