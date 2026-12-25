package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveTalkDao {

    @Query("SELECT * FROM live_talks ORDER BY timestampMs DESC LIMIT 100")
    fun observeAll(): Flow<List<LiveTalkEntity>>

    @Query("SELECT * FROM live_talks ORDER BY timestampMs DESC LIMIT 100")
    suspend fun getAllOnce(): List<LiveTalkEntity>

    @Query("SELECT * FROM live_talks WHERE timestampMs = :timestampMs LIMIT 1")
    suspend fun getByTimestamp(timestampMs: Long): LiveTalkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LiveTalkEntity): Long

    @Query("UPDATE live_talks SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM live_talks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
