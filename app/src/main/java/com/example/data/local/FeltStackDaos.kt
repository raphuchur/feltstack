package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TablePresetDao {
    @Query("SELECT * FROM table_presets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TablePresetEntity>>

    @Query("SELECT COUNT(*) FROM table_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: TablePresetEntity): Long

    @Query("DELETE FROM table_presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY finishedAt DESC")
    fun observeAll(): Flow<List<SessionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SessionHistoryEntity): Long

    @Query("DELETE FROM session_history WHERE id = :id")
    suspend fun deleteById(id: Long)
}
