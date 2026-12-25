package com.example.data

import com.example.data.local.LiveTalkDao
import com.example.data.local.LiveTalkEntity
import kotlinx.coroutines.flow.Flow

class LiveTalkRepository(private val liveTalkDao: LiveTalkDao) {
    val allTalks: Flow<List<LiveTalkEntity>> = liveTalkDao.observeAll()

    suspend fun save(entity: LiveTalkEntity): Long = liveTalkDao.upsert(entity)

    suspend fun setFavorite(id: Long, isFavorite: Boolean) =
        liveTalkDao.setFavorite(id, isFavorite)

    suspend fun deleteById(id: Long) = liveTalkDao.deleteById(id)
}
