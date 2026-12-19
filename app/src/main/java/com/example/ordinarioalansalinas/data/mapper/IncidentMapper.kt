package com.example.ordinarioalansalinas.data.mapper

import com.example.ordinarioalansalinas.data.local.entity.IncidentEntity
import com.example.ordinarioalansalinas.data.local.entity.IncidentHistoryEntity
import com.example.ordinarioalansalinas.data.remote.dto.IncidentDto
import com.example.ordinarioalansalinas.data.remote.dto.IncidentHistoryDto
import com.example.ordinarioalansalinas.domain.model.Incident
import com.example.ordinarioalansalinas.domain.model.IncidentHistoryEntry
import com.example.ordinarioalansalinas.domain.model.IncidentStatus
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.domain.model.LocationSelectionSource
import com.example.ordinarioalansalinas.domain.model.LocationType

fun IncidentDto.toDomain(): Incident {
    val type = LocationType.valueOf(location.requiredString("type"))
    val source = LocationSelectionSource.valueOf(location.requiredString("source"))
    val latitude = location.optionalDouble("latitude")
    val longitude = location.optionalDouble("longitude")
    val selectedLocation = when (type) {
        LocationType.INDOOR_SPACE -> LocationSelection.IndoorSpace(
            buildingId = location.optionalString("buildingId"),
            floorId = location.optionalString("floorId"),
            spaceId = location.optionalString("spaceId"),
            displayName = location.requiredString("displayName"),
            source = source,
            latitude = latitude,
            longitude = longitude,
            qrCode = location.optionalString("qrCode"),
        )
        LocationType.EXTERIOR_ZONE -> LocationSelection.OutdoorZone(
            zoneId = location.requiredString("exteriorZoneId"),
            displayName = location.requiredString("displayName"),
            source = source,
            latitude = latitude,
            longitude = longitude,
            qrCode = location.optionalString("qrCode"),
        )
        LocationType.GPS_REFERENCE -> LocationSelection.GpsReference(
            latitude = latitude ?: error("GPS incident location is missing latitude"),
            longitude = longitude ?: error("GPS incident location is missing longitude"),
            accuracyMeters = location.optionalDouble("accuracyMeters")?.toFloat(),
            displayName = location.optionalString("displayName") ?: "Ubicación aproximada por GPS",
            source = source,
        )
    }
    return Incident(
        id = id,
        title = title,
        description = description,
        categoryId = categoryId,
        categoryName = categoryName,
        location = selectedLocation,
        reportedByUserId = reportedByUserId,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        status = IncidentStatus.valueOf(status),
        assignedWorkerUserId = assignedWorkerUserId,
        photoBase64 = photoBase64,
        videoLocalUri = null,
        videoDurationSec = null,
    )
}

fun IncidentDto.toEntity(): IncidentEntity = toDomain().toEntity(remoteId = id, isSynced = true)

fun IncidentEntity.toDomain(): Incident {
    val selectedLocation = when (LocationType.valueOf(locationType)) {
        LocationType.INDOOR_SPACE -> LocationSelection.IndoorSpace(
            buildingId = buildingId,
            floorId = floorId,
            spaceId = spaceId,
            displayName = locationDisplayName,
            source = LocationSelectionSource.valueOf(locationSource),
            latitude = latitude,
            longitude = longitude,
            qrCode = qrCode,
        )

        LocationType.EXTERIOR_ZONE -> LocationSelection.OutdoorZone(
            zoneId = requireNotNull(exteriorZoneId) { "Outdoor incident location is missing exteriorZoneId" },
            displayName = locationDisplayName,
            source = LocationSelectionSource.valueOf(locationSource),
            latitude = latitude,
            longitude = longitude,
            qrCode = qrCode,
        )

        LocationType.GPS_REFERENCE -> LocationSelection.GpsReference(
            latitude = requireNotNull(latitude) { "GPS incident location is missing latitude" },
            longitude = requireNotNull(longitude) { "GPS incident location is missing longitude" },
            accuracyMeters = accuracyMeters,
            displayName = locationDisplayName,
            source = LocationSelectionSource.valueOf(locationSource),
        )
    }

    return Incident(
        id = id,
        title = title,
        description = description,
        categoryId = categoryId,
        categoryName = categoryName,
        location = selectedLocation,
        reportedByUserId = reportedByUserId,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        status = IncidentStatus.valueOf(status),
        assignedWorkerUserId = assignedWorkerUserId,
        photoLocalUri = photoLocalUri,
        photoBase64 = photoBase64,
        videoLocalUri = videoLocalUri,
        videoDurationSec = videoDurationSec,
    )
}

fun Incident.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): IncidentEntity {
    val selectedLocation = location
    return IncidentEntity(
        id = id,
        remoteId = remoteId,
        title = title,
        description = description,
        categoryId = categoryId,
        categoryName = categoryName,
        locationType = selectedLocation.type.name,
        locationSource = selectedLocation.source.name,
        locationDisplayName = selectedLocation.displayName,
        buildingId = (selectedLocation as? LocationSelection.IndoorSpace)?.buildingId,
        floorId = (selectedLocation as? LocationSelection.IndoorSpace)?.floorId,
        spaceId = (selectedLocation as? LocationSelection.IndoorSpace)?.spaceId,
        exteriorZoneId = (selectedLocation as? LocationSelection.OutdoorZone)?.zoneId,
        latitude = selectedLocation.latitude,
        longitude = selectedLocation.longitude,
        accuracyMeters = (selectedLocation as? LocationSelection.GpsReference)?.accuracyMeters,
        qrCode = when (selectedLocation) {
            is LocationSelection.IndoorSpace -> selectedLocation.qrCode
            is LocationSelection.OutdoorZone -> selectedLocation.qrCode
            is LocationSelection.GpsReference -> null
        },
        photoLocalUri = photoLocalUri,
        photoBase64 = photoBase64,
        videoLocalUri = videoLocalUri,
        videoDurationSec = videoDurationSec,
        status = status.name,
        reportedByUserId = reportedByUserId,
        assignedWorkerUserId = assignedWorkerUserId,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        isSynced = isSynced,
    )
}

fun Incident.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "title" to title,
    "description" to description,
    "categoryId" to categoryId,
    "categoryName" to categoryName,
    "location" to location.toFirestoreMap(),
    "reportedByUserId" to reportedByUserId,
    "createdAtEpochMillis" to createdAtEpochMillis,
    "updatedAtEpochMillis" to updatedAtEpochMillis,
    "status" to status.name,
    "assignedWorkerUserId" to assignedWorkerUserId,
    "photoBase64" to photoBase64,
)

private fun LocationSelection.toFirestoreMap(): Map<String, Any?> = mapOf(
    "type" to type.name,
    "source" to source.name,
    "displayName" to displayName,
    "buildingId" to (this as? LocationSelection.IndoorSpace)?.buildingId,
    "floorId" to (this as? LocationSelection.IndoorSpace)?.floorId,
    "spaceId" to (this as? LocationSelection.IndoorSpace)?.spaceId,
    "exteriorZoneId" to (this as? LocationSelection.OutdoorZone)?.zoneId,
    "latitude" to latitude,
    "longitude" to longitude,
    "accuracyMeters" to (this as? LocationSelection.GpsReference)?.accuracyMeters,
    "qrCode" to when (this) {
        is LocationSelection.IndoorSpace -> qrCode
        is LocationSelection.OutdoorZone -> qrCode
        is LocationSelection.GpsReference -> null
    },
)

fun IncidentHistoryEntity.toDomain(): IncidentHistoryEntry = IncidentHistoryEntry(
    id = id,
    incidentId = incidentId,
    previousStatus = previousStatus?.let(IncidentStatus::valueOf),
    newStatus = IncidentStatus.valueOf(newStatus),
    changedByUserId = changedByUserId,
    changedAtEpochMillis = changedAtEpochMillis,
    observation = observation,
)

fun IncidentHistoryDto.toEntity(): IncidentHistoryEntity = IncidentHistoryEntity(
    id = id,
    remoteId = id,
    incidentId = incidentId,
    previousStatus = previousStatus,
    newStatus = newStatus,
    changedByUserId = changedByUserId,
    changedAtEpochMillis = changedAtEpochMillis,
    observation = observation,
    isSynced = true,
)

fun IncidentHistoryEntry.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): IncidentHistoryEntity = IncidentHistoryEntity(
    id = id,
    remoteId = remoteId,
    incidentId = incidentId,
    previousStatus = previousStatus?.name,
    newStatus = newStatus.name,
    changedByUserId = changedByUserId,
    changedAtEpochMillis = changedAtEpochMillis,
    observation = observation,
    isSynced = isSynced,
)

fun IncidentHistoryEntry.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "incidentId" to incidentId,
    "previousStatus" to previousStatus?.name,
    "newStatus" to newStatus.name,
    "changedByUserId" to changedByUserId,
    "changedAtEpochMillis" to changedAtEpochMillis,
    "observation" to observation,
)

private fun Map<String, Any?>.requiredString(key: String): String =
    optionalString(key) ?: error("Incident location is missing string field '$key'")

private fun Map<String, Any?>.optionalString(key: String): String? =
    when (val value = this[key]) {
        null -> null
        is String -> value
        else -> error("Incident location field '$key' is not a string")
    }

private fun Map<String, Any?>.optionalDouble(key: String): Double? =
    when (val value = this[key]) {
        null -> null
        is Number -> value.toDouble()
        else -> error("Incident location field '$key' is not numeric")
    }
