package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeSessionDao {

    @Query("SELECT * FROM practice_sessions ORDER BY timestampMs DESC LIMIT 100")
    fun observeAll(): Flow<List<PracticeSessionEntity>>

    @Query("SELECT * FROM practice_sessions ORDER BY timestampMs DESC LIMIT 100")
    suspend fun getAllOnce(): List<PracticeSessionEntity>

    @Query("SELECT * FROM practice_sessions WHERE timestampMs = :timestampMs LIMIT 1")
    suspend fun getByTimestamp(timestampMs: Long): PracticeSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PracticeSessionEntity): Long

    @Query("UPDATE practice_sessions SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM practice_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
