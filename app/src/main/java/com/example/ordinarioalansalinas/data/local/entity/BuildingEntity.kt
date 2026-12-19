package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import java.util.UUID

@Entity(
    tableName = "buildings",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["facultyId"]),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["isSynced"]),
    ],
)
data class BuildingEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    @ColumnInfo(defaultValue = "''") val facultyId: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
