package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "incident_categories",
    indices = [Index(value = ["remoteId"], unique = true), Index(value = ["isSynced"])],
)
data class CategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val name: String,
    val description: String? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
