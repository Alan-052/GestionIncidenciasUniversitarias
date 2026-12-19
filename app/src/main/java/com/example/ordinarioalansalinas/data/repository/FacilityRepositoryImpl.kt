package com.example.ordinarioalansalinas.data.repository

import com.example.ordinarioalansalinas.data.local.dao.CatalogMetaDao
import com.example.ordinarioalansalinas.data.local.dao.FacilityDao
import com.example.ordinarioalansalinas.data.local.entity.BuildingEntity
import com.example.ordinarioalansalinas.data.mapper.toDomain
import com.example.ordinarioalansalinas.data.mapper.toDto
import com.example.ordinarioalansalinas.data.mapper.toEntity
import com.example.ordinarioalansalinas.data.remote.FirebaseDataSource
import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.FloorQrLocation
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.domain.model.LocationSelectionSource
import com.example.ordinarioalansalinas.domain.model.Space
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.FacilityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FacilityRepositoryImpl(
    private val facilityDao: FacilityDao,
    private val catalogMetaDao: CatalogMetaDao,
    private val firebaseDataSource: FirebaseDataSource,
) : FacilityRepository {
    override fun observeFaculties(): Flow<List<Faculty>> =
        facilityDao.observeActiveFaculties().map { entities -> entities.map { it.toDomain() } }

    override fun observeBuildings(): Flow<List<Building>> =
        facilityDao.observeActiveBuildings().map { entities -> entities.map { it.toDomain() } }

    override fun observeBuildingsByFaculty(facultyId: String): Flow<List<Building>> =
        facilityDao.observeActiveBuildingsByFaculty(facultyId)
            .map { entities -> entities.map { it.toDomain() } }

    override fun observeFloors(buildingId: String): Flow<List<Floor>> =
        facilityDao.observeActiveFloors(buildingId).map { entities -> entities.map { it.toDomain() } }

    override fun observeSpaces(floorId: String): Flow<List<Space>> =
        facilityDao.observeActiveSpaces(floorId).map { entities -> entities.map { it.toDomain() } }

    override fun observeExteriorZones(): Flow<List<ExteriorZone>> =
        facilityDao.observeActiveExteriorZones().map { entities -> entities.map { it.toDomain() } }

    override fun observeCategories(): Flow<List<IncidentCategory>> =
        catalogMetaDao.observeActiveCategories().map { entities -> entities.map { it.toDomain() } }

    override suspend fun findLocationByQrCode(qrCode: String): LocationSelection? {
        require(qrCode.isNotBlank()) { "QR code must not be blank" }
        val space = facilityDao.findSpaceByQrCode(qrCode)
        if (space != null && space.isActive) {
            val floor = facilityDao.getFloorById(space.floorId)
                ?: error("Space ${space.id} references missing floor ${space.floorId}")
            val building = facilityDao.getBuildingById(floor.buildingId)
                ?: error("Floor ${floor.id} references missing building ${floor.buildingId}")
            if (!floor.isActive || !building.isActive) return null
            return LocationSelection.IndoorSpace(
                buildingId = building.id,
                floorId = floor.id,
                spaceId = space.id,
                displayName = "${building.name} · ${floor.name} · ${space.name}",
                source = LocationSelectionSource.QR,
                latitude = building.latitude,
                longitude = building.longitude,
                qrCode = space.qrCode,
            )
        }

        val zone = facilityDao.findExteriorZoneByQrCode(qrCode)
        if (zone != null && zone.isActive) {
            return LocationSelection.OutdoorZone(
                zoneId = zone.id,
                displayName = zone.name,
                source = LocationSelectionSource.QR,
                latitude = zone.latitude,
                longitude = zone.longitude,
                qrCode = zone.qrCode,
            )
        }
        return null
    }

    override suspend fun findFloorByQrCode(qrCode: String): FloorQrLocation? {
        val floorId = qrCode.takeIf { it.startsWith(FLOOR_QR_PREFIX) }
            ?.removePrefix(FLOOR_QR_PREFIX)
            ?.takeIf(String::isNotBlank)
            ?: return null
        val floor = facilityDao.getFloorById(floorId)?.takeIf { it.isActive } ?: return null
        val building = facilityDao.getBuildingById(floor.buildingId)
            ?.takeIf { it.isActive }
            ?: return null
        val faculty = facilityDao.getFacultyById(building.facultyId)
            ?.takeIf { it.isActive }
            ?: return null
        return FloorQrLocation(
            facultyId = faculty.id,
            buildingId = building.id,
            buildingName = building.name,
            floorId = floor.id,
            floorName = floor.name,
        )
    }

    override suspend fun isQrCodeInUse(qrCode: String): Boolean =
        facilityDao.findSpaceByQrCode(qrCode) != null ||
            facilityDao.findExteriorZoneByQrCode(qrCode) != null

    override suspend fun saveBuilding(building: Building, requestingUser: User) {
        require(requestingUser.isActive && requestingUser.hasCatalogManagementAccess) {
            "No tienes permiso para administrar edificios"
        }
        if (requestingUser.role == UserRole.COORDINATOR) {
            val assignedFacultyIds = facilityDao
                .getFacultyIdsAssignedToCoordinator(requestingUser.id)
            require(assignedFacultyIds.isNotEmpty()) {
                "Tu cuenta no tiene una facultad asignada; no puedes crear edificios"
            }
            require(building.facultyId in assignedFacultyIds) {
                "Solo puedes crear edificios dentro de tu facultad asignada"
            }
        }
        requireNotNull(facilityDao.getFacultyById(building.facultyId)) {
            "Faculty not found: ${building.facultyId}"
        }
        val previous = facilityDao.getBuildingById(building.id)
        facilityDao.insertBuilding(
            building.toEntity(remoteId = previous?.remoteId, isSynced = false),
        )
        synchronizeIfOnline()
    }

    override suspend fun saveFaculty(faculty: Faculty) {
        val previous = facilityDao.getFacultyById(faculty.id)
        val facultyEntity = faculty.toEntity(remoteId = previous?.remoteId, isSynced = false)
        val defaultBuildings = listOf("A", "B", "C", "D", "E", "F").map { suffix ->
            BuildingEntity(
                id = "${faculty.id}-building-${suffix.lowercase()}",
                facultyId = faculty.id,
                code = "${faculty.code}-$suffix",
                name = "Edificio $suffix",
                description = faculty.name,
                latitude = faculty.latitude,
                longitude = faculty.longitude,
                isSynced = false,
            )
        }
        facilityDao.insertFacultyWithDefaultBuildings(facultyEntity, defaultBuildings)
        synchronizeIfOnline()
    }

    override suspend fun saveFloor(floor: Floor) {
        val previous = facilityDao.getFloorById(floor.id)
        facilityDao.insertFloor(floor.toEntity(remoteId = previous?.remoteId, isSynced = false))
        synchronizeIfOnline()
    }

    override suspend fun saveSpace(space: Space) {
        val previous = facilityDao.getSpaceById(space.id)
        facilityDao.insertSpace(space.toEntity(remoteId = previous?.remoteId, isSynced = false))
        synchronizeIfOnline()
    }

    override suspend fun saveExteriorZone(zone: ExteriorZone, requestingUser: User) {
        require(requestingUser.isActive && requestingUser.hasCatalogManagementAccess) {
            "No tienes permiso para administrar zonas exteriores"
        }
        val previous = facilityDao.getExteriorZoneById(zone.id)
        if (previous != null && requestingUser.role == UserRole.COORDINATOR) {
            require(facilityDao.getFacultyIdsAssignedToCoordinator(requestingUser.id).isNotEmpty()) {
                "Necesitas tener una facultad asignada para editar zonas exteriores"
            }
        }
        facilityDao.insertExteriorZone(
            zone.toEntity(remoteId = previous?.remoteId, isSynced = false),
        )
        synchronizeIfOnline()
    }

    override suspend fun saveCategory(category: IncidentCategory) {
        val previous = catalogMetaDao.getCategoryById(category.id)
        catalogMetaDao.insertCategory(
            category.toEntity(remoteId = previous?.remoteId, isSynced = false),
        )
        synchronizeIfOnline()
    }

    override suspend fun deleteBuilding(buildingId: String) {
        requireNotNull(facilityDao.getBuildingById(buildingId)) { "Building not found: $buildingId" }
        facilityDao.deleteBuilding(buildingId)
        synchronizeIfOnline()
    }

    override suspend fun deleteFaculty(facultyId: String) {
        val faculty = requireNotNull(facilityDao.getFacultyById(facultyId)) {
            "Faculty not found: $facultyId"
        }
        require(firebaseDataSource.isNetworkAvailable()) {
            "Se requiere conexión a internet para eliminar la facultad y su catálogo de Firestore"
        }
        firebaseDataSource.deleteFacultyHierarchy(faculty.id, faculty.remoteId ?: faculty.id)
        facilityDao.deleteFaculty(facultyId)
    }

    override suspend fun deleteFloor(floorId: String) {
        requireNotNull(facilityDao.getFloorById(floorId)) { "Floor not found: $floorId" }
        facilityDao.deleteFloor(floorId)
        synchronizeIfOnline()
    }

    override suspend fun deleteSpace(spaceId: String) {
        requireNotNull(facilityDao.getSpaceById(spaceId)) { "Space not found: $spaceId" }
        facilityDao.deleteSpace(spaceId)
        synchronizeIfOnline()
    }

    override suspend fun deleteExteriorZone(zoneId: String) {
        requireNotNull(facilityDao.getExteriorZoneById(zoneId)) { "Exterior zone not found: $zoneId" }
        facilityDao.deleteExteriorZone(zoneId)
        synchronizeIfOnline()
    }

    override suspend fun deleteCategory(categoryId: String) {
        requireNotNull(catalogMetaDao.getCategoryById(categoryId)) {
            "Category not found: $categoryId"
        }
        catalogMetaDao.deleteCategory(categoryId)
        synchronizeIfOnline()
    }

    override suspend fun synchronizePendingChanges() {
        if (!firebaseDataSource.isNetworkAvailable()) return

        facilityDao.getUnsyncedFaculties().forEach { entity ->
            val remoteId = firebaseDataSource.saveFaculty(entity.id, entity.toDomain().toDto())
            facilityDao.markFacultySynced(entity.id, remoteId)
        }
        facilityDao.getUnsyncedBuildings().forEach { entity ->
            val remoteId = firebaseDataSource.saveBuilding(entity.id, entity.toDomain().toDto())
            facilityDao.markBuildingSynced(entity.id, remoteId)
        }
        facilityDao.getUnsyncedFloors().forEach { entity ->
            val remoteId = firebaseDataSource.saveFloor(entity.id, entity.toDomain().toDto())
            facilityDao.markFloorSynced(entity.id, remoteId)
        }
        facilityDao.getUnsyncedSpaces().forEach { entity ->
            val remoteId = firebaseDataSource.saveSpace(entity.id, entity.toDomain().toDto())
            facilityDao.markSpaceSynced(entity.id, remoteId)
        }
        facilityDao.getUnsyncedExteriorZones().forEach { entity ->
            val remoteId = firebaseDataSource.saveExteriorZone(entity.id, entity.toDomain().toDto())
            facilityDao.markExteriorZoneSynced(entity.id, remoteId)
        }
        catalogMetaDao.getUnsyncedCategories().forEach { entity ->
            val remoteId = firebaseDataSource.saveCategory(entity.id, entity.toDomain().toDto())
            catalogMetaDao.markCategorySynced(entity.id, remoteId)
        }

        firebaseDataSource.getFaculties().forEach { facilityDao.upsertRemoteFaculty(it.toEntity()) }
        firebaseDataSource.getBuildings().forEach { facilityDao.upsertRemoteBuilding(it.toEntity()) }
        firebaseDataSource.getFloors().forEach { facilityDao.upsertRemoteFloor(it.toEntity()) }
        firebaseDataSource.getSpaces().forEach { facilityDao.upsertRemoteSpace(it.toEntity()) }
        firebaseDataSource.getExteriorZones().forEach {
            facilityDao.upsertRemoteExteriorZone(it.toEntity())
        }
        firebaseDataSource.getCategories().forEach { catalogMetaDao.upsertRemoteCategory(it.toEntity()) }
    }

    private suspend fun synchronizeIfOnline() {
        if (firebaseDataSource.isNetworkAvailable()) synchronizePendingChanges()
    }

    private companion object {
        const val FLOOR_QR_PREFIX = "ORD-FLOOR:"
    }
}
