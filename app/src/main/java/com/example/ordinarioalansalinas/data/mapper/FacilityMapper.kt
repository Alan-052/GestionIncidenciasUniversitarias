package com.example.ordinarioalansalinas.data.mapper

import com.example.ordinarioalansalinas.data.local.entity.BuildingEntity
import com.example.ordinarioalansalinas.data.local.entity.CategoryEntity
import com.example.ordinarioalansalinas.data.local.entity.ExteriorZoneEntity
import com.example.ordinarioalansalinas.data.local.entity.FacultyEntity
import com.example.ordinarioalansalinas.data.local.entity.FloorEntity
import com.example.ordinarioalansalinas.data.local.entity.SpaceEntity
import com.example.ordinarioalansalinas.data.remote.dto.BuildingDto
import com.example.ordinarioalansalinas.data.remote.dto.CategoryDto
import com.example.ordinarioalansalinas.data.remote.dto.ExteriorZoneDto
import com.example.ordinarioalansalinas.data.remote.dto.FacultyDto
import com.example.ordinarioalansalinas.data.remote.dto.FloorDto
import com.example.ordinarioalansalinas.data.remote.dto.SpaceDto
import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.domain.model.LocationSelectionSource
import com.example.ordinarioalansalinas.domain.model.Space

fun BuildingDto.toEntity(): BuildingEntity = BuildingEntity(
    id = id,
    remoteId = id,
    facultyId = facultyId,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    isActive = isActive,
    isSynced = true,
)

fun BuildingEntity.toDomain(): Building = Building(
    id = id,
    facultyId = facultyId,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    isActive = isActive,
)

fun Building.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): BuildingEntity = BuildingEntity(
    id = id,
    remoteId = remoteId,
    facultyId = facultyId,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    isActive = isActive,
    isSynced = isSynced,
)

fun Building.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "facultyId" to facultyId,
    "code" to code,
    "name" to name,
    "description" to description,
    "latitude" to latitude,
    "longitude" to longitude,
    "isActive" to isActive,
)

fun FacultyDto.toEntity(): FacultyEntity = FacultyEntity(
    id = id,
    remoteId = id,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
    isSynced = true,
)

fun FacultyEntity.toDomain(): Faculty = Faculty(
    id = id,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
)

fun Faculty.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): FacultyEntity = FacultyEntity(
    id = id,
    remoteId = remoteId,
    code = code,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
    isSynced = isSynced,
)

fun Faculty.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "code" to code,
    "name" to name,
    "description" to description,
    "latitude" to latitude,
    "longitude" to longitude,
    "coordinatorUserId" to coordinatorUserId,
    "isActive" to isActive,
)

fun FloorEntity.toDomain(): Floor = Floor(
    id = id,
    buildingId = buildingId,
    name = name,
    level = level,
    isActive = isActive,
)

fun FloorDto.toEntity(): FloorEntity = FloorEntity(
    id = id,
    remoteId = id,
    buildingId = buildingId,
    name = name,
    level = level,
    isActive = isActive,
    isSynced = true,
)

fun Floor.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): FloorEntity = FloorEntity(
    id = id,
    remoteId = remoteId,
    buildingId = buildingId,
    name = name,
    level = level,
    isActive = isActive,
    isSynced = isSynced,
)

fun Floor.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "buildingId" to buildingId,
    "name" to name,
    "level" to level,
    "isActive" to isActive,
)

fun SpaceEntity.toDomain(): Space = Space(
    id = id,
    floorId = floorId,
    name = name,
    type = type,
    qrCode = qrCode,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
)

fun SpaceDto.toEntity(): SpaceEntity = SpaceEntity(
    id = id,
    remoteId = id,
    floorId = floorId,
    name = name,
    type = type,
    qrCode = qrCode,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
    isSynced = true,
)

fun Space.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): SpaceEntity = SpaceEntity(
    id = id,
    remoteId = remoteId,
    floorId = floorId,
    name = name,
    type = type,
    qrCode = qrCode,
    coordinatorUserId = coordinatorUserId,
    isActive = isActive,
    isSynced = isSynced,
)

fun Space.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "floorId" to floorId,
    "name" to name,
    "type" to type,
    "qrCode" to qrCode,
    "coordinatorUserId" to coordinatorUserId,
    "isActive" to isActive,
)

fun ExteriorZoneEntity.toDomain(): ExteriorZone = ExteriorZone(
    id = id,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    qrCode = qrCode,
    isActive = isActive,
)

fun ExteriorZoneDto.toEntity(): ExteriorZoneEntity = ExteriorZoneEntity(
    id = id,
    remoteId = id,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    qrCode = qrCode,
    isActive = isActive,
    isSynced = true,
)

fun ExteriorZone.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): ExteriorZoneEntity = ExteriorZoneEntity(
    id = id,
    remoteId = remoteId,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    qrCode = qrCode,
    isActive = isActive,
    isSynced = isSynced,
)

fun ExteriorZone.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "name" to name,
    "description" to description,
    "latitude" to latitude,
    "longitude" to longitude,
    "qrCode" to qrCode,
    "isActive" to isActive,
)

fun CategoryEntity.toDomain(): IncidentCategory = IncidentCategory(
    id = id,
    name = name,
    description = description,
    isActive = isActive,
)

fun CategoryDto.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    remoteId = id,
    name = name,
    description = description,
    isActive = isActive,
    isSynced = true,
)

fun IncidentCategory.toEntity(
    remoteId: String? = null,
    isSynced: Boolean = false,
): CategoryEntity = CategoryEntity(
    id = id,
    remoteId = remoteId,
    name = name,
    description = description,
    isActive = isActive,
    isSynced = isSynced,
)

fun IncidentCategory.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "name" to name,
    "description" to description,
    "isActive" to isActive,
)

fun SpaceEntity.toLocationSelection(
    buildingId: String,
    floorName: String,
    source: LocationSelectionSource,
): LocationSelection.IndoorSpace = LocationSelection.IndoorSpace(
    buildingId = buildingId,
    floorId = floorId,
    spaceId = id,
    displayName = "$buildingId · $floorName · $name",
    source = source,
    qrCode = qrCode,
)

fun ExteriorZoneEntity.toLocationSelection(
    source: LocationSelectionSource,
): LocationSelection.OutdoorZone = LocationSelection.OutdoorZone(
    zoneId = id,
    displayName = name,
    source = source,
    latitude = latitude,
    longitude = longitude,
    qrCode = qrCode,
)
