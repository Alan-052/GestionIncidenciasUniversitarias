package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "spaces",
    foreignKeys = [
        ForeignKey(
            entity = FloorEntity::class,
            parentColumns = ["id"],
            childColumns = ["floorId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["floorId"]),
        Index(value = ["qrCode"], unique = true),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["isSynced"]),
    ],
)
data class SpaceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val floorId: String,
    val name: String,
    val type: String,
    val qrCode: String? = null,
    val coordinatorUserId: String? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
