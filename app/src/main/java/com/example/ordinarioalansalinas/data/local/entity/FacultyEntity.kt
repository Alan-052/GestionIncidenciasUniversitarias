package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "faculties",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["isSynced"]),
    ],
)
data class FacultyEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val code: String,
    val name: String,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinatorUserId: String? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
