package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["role"]),
    ],
)
data class UserEntity(
    @PrimaryKey val id: String,
    val remoteId: String? = id,
    val name: String,
    val email: String,
    val role: String,
    val canManageCatalog: Boolean = false,
    val canCreateWorkers: Boolean = false,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
