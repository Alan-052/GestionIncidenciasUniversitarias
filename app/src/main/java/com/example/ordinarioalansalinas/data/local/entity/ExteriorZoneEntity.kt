package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "exterior_zones",
    indices = [
        Index(value = ["qrCode"], unique = true),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["isSynced"]),
    ],
)
data class ExteriorZoneEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val name: String,
    val description: String? = null,
    val latitude: Double,
    val longitude: Double,
    val qrCode: String? = null,
    val isActive: Boolean = true,
    val isSynced: Boolean = false,
)
