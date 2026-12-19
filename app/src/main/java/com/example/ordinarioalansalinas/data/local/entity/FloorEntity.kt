package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "floors",
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["buildingId"]),
        Index(value = ["buildingId", "name"], unique = true),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["isSynced"]),
    ],
)
data class FloorEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val buildingId: String,
    val name: String,
    val level: Int? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
