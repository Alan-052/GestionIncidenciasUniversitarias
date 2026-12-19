package com.example.ordinarioalansalinas.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "incidents",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["status"]),
        Index(value = ["reportedByUserId"]),
        Index(value = ["assignedWorkerUserId"]),
        Index(value = ["isSynced"]),
    ],
)
data class IncidentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val remoteId: String? = null,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val locationType: String,
    val locationSource: String,
    val locationDisplayName: String,
    val buildingId: String? = null,
    val floorId: String? = null,
    val spaceId: String? = null,
    val exteriorZoneId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val qrCode: String? = null,
    val photoLocalUri: String? = null,
    val photoBase64: String? = null,
    val videoLocalUri: String? = null,
    val videoDurationSec: Int? = null,
    val status: String = "PENDING",
    val reportedByUserId: String,
    val assignedWorkerUserId: String? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val isSynced: Boolean = false,
)
