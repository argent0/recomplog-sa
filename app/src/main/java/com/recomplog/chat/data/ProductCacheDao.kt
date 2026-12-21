package com.recomplog.chat.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductCacheDao {
    @Query("SELECT * FROM product_cache ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ProductCacheEntity>>

    @Query("SELECT * FROM product_cache ORDER BY name COLLATE NOCASE ASC")
    suspend fun listAll(): List<ProductCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<ProductCacheEntity>)
}
