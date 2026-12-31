package com.knmusic.bypass.data.repository

import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.data.database.HistoryDao
import com.knmusic.bypass.data.database.HistoryEntity
import kotlinx.coroutines.flow.Flow

class HistoryRepository(private val dao: HistoryDao) {

    fun observeAll(): Flow<List<HistoryEntity>> = dao.observeAll()

    fun search(q: String): Flow<List<HistoryEntity>> = dao.search(q)

    suspend fun recent(limit: Int): List<HistoryEntity> = dao.recent(limit)

    suspend fun save(result: ResolverResult): Long =
        dao.insert(
            HistoryEntity(
                originalUrl = result.originalUrl,
                resolvedUrl = result.resolvedUrl,
                status = result.status.name,
                method = result.method.name,
                timestamp = System.currentTimeMillis(),
                durationMs = result.durationMs,
                message = result.message
            )
        )

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.clearAll()
}
