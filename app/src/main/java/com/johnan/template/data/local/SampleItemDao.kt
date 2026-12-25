package com.johnan.template.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SampleItemDao {
    @Query("SELECT * FROM sample_items ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<SampleItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SampleItemEntity): Long

    @Query("DELETE FROM sample_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}
