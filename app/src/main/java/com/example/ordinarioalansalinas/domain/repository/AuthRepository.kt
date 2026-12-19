package com.example.ordinarioalansalinas.domain.repository

import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val activeUser: Flow<User?>

    suspend fun signIn(email: String, password: String): User

    suspend fun register(name: String, email: String, password: String): User

    suspend fun signOut()

    suspend fun getActiveUser(): User?

    fun observeUsers(): Flow<List<User>>

    suspend fun createAccount(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        canManageCatalog: Boolean = false,
        canCreateWorkers: Boolean = false,
    ): User

    suspend fun updateUserRole(userId: String, role: UserRole)

    suspend fun setCatalogManagementDelegation(userId: String, canManageCatalog: Boolean)

    suspend fun setWorkerCreationDelegation(userId: String, canCreateWorkers: Boolean)

    suspend fun setUserActive(userId: String, isActive: Boolean)

    suspend fun synchronizePendingChanges()
}
