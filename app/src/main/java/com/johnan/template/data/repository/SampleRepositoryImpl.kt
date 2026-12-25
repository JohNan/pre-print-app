package com.johnan.template.data.repository

import com.johnan.template.data.local.SampleItemDao
import com.johnan.template.data.local.SampleItemEntity
import com.johnan.template.domain.model.SampleItem
import com.johnan.template.domain.repository.SampleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SampleRepositoryImpl(
    private val sampleItemDao: SampleItemDao,
) : SampleRepository {
    override fun observeItems(): Flow<List<SampleItem>> =
        sampleItemDao.observeAll().map { entities ->
            entities.map { entity ->
                SampleItem(
                    id = entity.id,
                    title = entity.title,
                    score = entity.score,
                    createdAtEpochMs = entity.createdAtEpochMs,
                )
            }
        }

    override suspend fun addItem(
        title: String,
        score: Double,
    ): Long =
        sampleItemDao.insert(
            SampleItemEntity(
                title = title.trim(),
                score = score,
                createdAtEpochMs = System.currentTimeMillis(),
            ),
        )

    override suspend fun deleteItem(id: Long) {
        sampleItemDao.deleteById(id)
    }
}
