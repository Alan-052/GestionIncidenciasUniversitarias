package com.example.ordinarioalansalinas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.ordinarioalansalinas.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogMetaDao {
    @Query("SELECT * FROM incident_categories WHERE isActive = 1 ORDER BY name")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM incident_categories ORDER BY name")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM incident_categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Query("SELECT * FROM incident_categories WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getCategoryByRemoteId(remoteId: String): CategoryEntity?

    @Query("SELECT * FROM incident_categories WHERE isSynced = 0")
    suspend fun getUnsyncedCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @androidx.room.Transaction
    suspend fun upsertRemoteCategory(remote: CategoryEntity) {
        val existing = getCategoryById(remote.id)
            ?: if (remote.remoteId != null) getCategoryByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertCategory(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("UPDATE incident_categories SET isActive = 0, isSynced = 0 WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("UPDATE incident_categories SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markCategorySynced(id: String, remoteId: String)
}
