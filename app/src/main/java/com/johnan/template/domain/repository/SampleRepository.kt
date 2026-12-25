package com.johnan.template.domain.repository

import com.johnan.template.domain.model.SampleItem
import kotlinx.coroutines.flow.Flow

interface SampleRepository {
    fun observeItems(): Flow<List<SampleItem>>

    suspend fun addItem(
        title: String,
        score: Double = 1.0,
    ): Long

    suspend fun deleteItem(id: Long)
}
