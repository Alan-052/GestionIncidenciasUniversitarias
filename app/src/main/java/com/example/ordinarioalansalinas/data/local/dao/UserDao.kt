package com.example.ordinarioalansalinas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.ordinarioalansalinas.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY name")
    fun observeUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUser(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getUserByRemoteId(remoteId: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE role = :role AND isActive = 1 ORDER BY name")
    fun observeActiveUsersByRole(role: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE isSynced = 0")
    suspend fun getUnsyncedUsers(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<UserEntity>)

    @androidx.room.Transaction
    suspend fun upsertRemoteUser(remote: UserEntity) {
        val existing = getUserById(remote.id)
            ?: if (remote.remoteId != null) getUserByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertUser(remote.copy(id = existing?.id ?: remote.id, remoteId = remote.remoteId, isSynced = true))
    }

    @Query(
        "UPDATE users SET role = :role, canManageCatalog = :canManageCatalog, " +
            "canCreateWorkers = :canCreateWorkers, isSynced = 0 " +
            "WHERE id = :userId",
    )
    suspend fun updateRoleAndCatalogPermission(
        userId: String,
        role: String,
        canManageCatalog: Boolean,
        canCreateWorkers: Boolean,
    )

    @Query("UPDATE users SET canManageCatalog = :canManageCatalog, isSynced = 0 WHERE id = :userId")
    suspend fun setCatalogManagementDelegation(userId: String, canManageCatalog: Boolean)

    @Query("UPDATE users SET canCreateWorkers = :canCreateWorkers, isSynced = 0 WHERE id = :userId")
    suspend fun setWorkerCreationDelegation(userId: String, canCreateWorkers: Boolean)

    @Query("UPDATE users SET isActive = :isActive, isSynced = 0 WHERE id = :userId")
    suspend fun setUserActive(userId: String, isActive: Boolean)

    @Query("UPDATE users SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markUserSynced(id: String, remoteId: String)

    @Query("UPDATE users SET isSynced = 1 WHERE id = :id")
    suspend fun markUserSyncedWithoutRemoteId(id: String)
}
