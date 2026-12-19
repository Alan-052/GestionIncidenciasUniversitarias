package com.example.ordinarioalansalinas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.ordinarioalansalinas.data.local.entity.BuildingEntity
import com.example.ordinarioalansalinas.data.local.entity.ExteriorZoneEntity
import com.example.ordinarioalansalinas.data.local.entity.FacultyEntity
import com.example.ordinarioalansalinas.data.local.entity.FloorEntity
import com.example.ordinarioalansalinas.data.local.entity.SpaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FacilityDao {
    @Query("SELECT * FROM faculties WHERE isActive = 1 ORDER BY code, name")
    fun observeActiveFaculties(): Flow<List<FacultyEntity>>

    @Query("SELECT * FROM faculties WHERE id = :id LIMIT 1")
    suspend fun getFacultyById(id: String): FacultyEntity?

    @Query("SELECT id FROM faculties WHERE coordinatorUserId = :userId AND isActive = 1 ORDER BY code, name")
    fun observeFacultyIdsAssignedToCoordinator(userId: String): Flow<List<String>>

    @Query("SELECT id FROM faculties WHERE coordinatorUserId = :userId AND isActive = 1 ORDER BY code, name")
    suspend fun getFacultyIdsAssignedToCoordinator(userId: String): List<String>

    @Query("SELECT * FROM faculties WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getFacultyByRemoteId(remoteId: String): FacultyEntity?

    @Query("SELECT * FROM faculties WHERE isSynced = 0")
    suspend fun getUnsyncedFaculties(): List<FacultyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaculty(faculty: FacultyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaculties(faculties: List<FacultyEntity>)

    @Transaction
    suspend fun insertFacultyWithDefaultBuildings(
        faculty: FacultyEntity,
        defaultBuildings: List<BuildingEntity>,
    ) {
        val existing = getFacultyById(faculty.id)
        insertFaculty(faculty)
        if (existing == null) insertBuildings(defaultBuildings)
    }

    @Transaction
    suspend fun upsertRemoteFaculty(remote: FacultyEntity) {
        val existing = getFacultyById(remote.id)
            ?: if (remote.remoteId != null) getFacultyByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertFaculty(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("UPDATE faculties SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markFacultySynced(id: String, remoteId: String)

    @Query("SELECT * FROM buildings WHERE facultyId = :facultyId AND isActive = 1 ORDER BY code, name")
    fun observeActiveBuildingsByFaculty(facultyId: String): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings WHERE isActive = 1 ORDER BY code, name")
    fun observeActiveBuildings(): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings ORDER BY code, name")
    fun observeAllBuildings(): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings WHERE id = :id LIMIT 1")
    suspend fun getBuildingById(id: String): BuildingEntity?

    @Query("SELECT * FROM buildings WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getBuildingByRemoteId(remoteId: String): BuildingEntity?

    @Query("SELECT * FROM buildings WHERE isSynced = 0")
    suspend fun getUnsyncedBuildings(): List<BuildingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuilding(building: BuildingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildings(buildings: List<BuildingEntity>)

    @Transaction
    suspend fun upsertRemoteBuilding(remote: BuildingEntity) {
        val existing = getBuildingById(remote.id)
            ?: if (remote.remoteId != null) getBuildingByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertBuilding(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query(
        "UPDATE spaces SET isActive = 0, isSynced = 0 " +
            "WHERE floorId IN (SELECT id FROM floors WHERE buildingId = :buildingId)",
    )
    suspend fun deactivateSpacesForBuilding(buildingId: String)

    @Transaction
    suspend fun deleteFaculty(id: String) {
        deleteBuildingsForFaculty(id)
        deleteFacultyRecord(id)
    }

    @Query("DELETE FROM buildings WHERE facultyId = :facultyId")
    suspend fun deleteBuildingsForFaculty(facultyId: String)

    @Query("DELETE FROM faculties WHERE id = :id")
    suspend fun deleteFacultyRecord(id: String)

    @Query("UPDATE floors SET isActive = 0, isSynced = 0 WHERE buildingId = :buildingId")
    suspend fun deactivateFloorsForBuilding(buildingId: String)

    @Query("UPDATE buildings SET isActive = 0, isSynced = 0 WHERE id = :id")
    suspend fun deactivateBuilding(id: String)

    @Transaction
    suspend fun deleteBuilding(id: String) {
        deactivateSpacesForBuilding(id)
        deactivateFloorsForBuilding(id)
        deactivateBuilding(id)
    }

    @Query("UPDATE buildings SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markBuildingSynced(id: String, remoteId: String)

    @Query("SELECT * FROM floors WHERE buildingId = :buildingId AND isActive = 1 ORDER BY level, name")
    fun observeActiveFloors(buildingId: String): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE buildingId = :buildingId ORDER BY level, name")
    fun observeAllFloors(buildingId: String): Flow<List<FloorEntity>>

    @Query("SELECT * FROM floors WHERE id = :id LIMIT 1")
    suspend fun getFloorById(id: String): FloorEntity?

    @Query("SELECT * FROM floors WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getFloorByRemoteId(remoteId: String): FloorEntity?

    @Query("SELECT * FROM floors WHERE isSynced = 0")
    suspend fun getUnsyncedFloors(): List<FloorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloor(floor: FloorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloors(floors: List<FloorEntity>)

    @Transaction
    suspend fun upsertRemoteFloor(remote: FloorEntity) {
        val existing = getFloorById(remote.id)
            ?: if (remote.remoteId != null) getFloorByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertFloor(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("UPDATE spaces SET isActive = 0, isSynced = 0 WHERE floorId = :floorId")
    suspend fun deactivateSpacesForFloor(floorId: String)

    @Query("UPDATE floors SET isActive = 0, isSynced = 0 WHERE id = :id")
    suspend fun deactivateFloor(id: String)

    @Transaction
    suspend fun deleteFloor(id: String) {
        deactivateSpacesForFloor(id)
        deactivateFloor(id)
    }

    @Query("UPDATE floors SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markFloorSynced(id: String, remoteId: String)

    @Query("SELECT * FROM spaces WHERE floorId = :floorId AND isActive = 1 ORDER BY name")
    fun observeActiveSpaces(floorId: String): Flow<List<SpaceEntity>>

    @Query("SELECT * FROM spaces WHERE floorId = :floorId ORDER BY name")
    fun observeAllSpaces(floorId: String): Flow<List<SpaceEntity>>

    @Query("SELECT * FROM spaces WHERE id = :id LIMIT 1")
    suspend fun getSpaceById(id: String): SpaceEntity?

    @Query("SELECT * FROM spaces WHERE qrCode = :qrCode LIMIT 1")
    suspend fun findSpaceByQrCode(qrCode: String): SpaceEntity?

    @Query("SELECT * FROM spaces WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSpaceByRemoteId(remoteId: String): SpaceEntity?

    @Query("SELECT * FROM spaces WHERE isSynced = 0")
    suspend fun getUnsyncedSpaces(): List<SpaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpace(space: SpaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpaces(spaces: List<SpaceEntity>)

    @Transaction
    suspend fun upsertRemoteSpace(remote: SpaceEntity) {
        val existing = getSpaceById(remote.id)
            ?: if (remote.remoteId != null) getSpaceByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertSpace(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("UPDATE spaces SET isActive = 0, isSynced = 0 WHERE id = :id")
    suspend fun deleteSpace(id: String)

    @Query("UPDATE spaces SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markSpaceSynced(id: String, remoteId: String)

    @Query("SELECT * FROM exterior_zones WHERE isActive = 1 ORDER BY name")
    fun observeActiveExteriorZones(): Flow<List<ExteriorZoneEntity>>

    @Query("SELECT * FROM exterior_zones ORDER BY name")
    fun observeAllExteriorZones(): Flow<List<ExteriorZoneEntity>>

    @Query("SELECT * FROM exterior_zones WHERE id = :id LIMIT 1")
    suspend fun getExteriorZoneById(id: String): ExteriorZoneEntity?

    @Query("SELECT * FROM exterior_zones WHERE qrCode = :qrCode LIMIT 1")
    suspend fun findExteriorZoneByQrCode(qrCode: String): ExteriorZoneEntity?

    @Query("SELECT * FROM exterior_zones WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getExteriorZoneByRemoteId(remoteId: String): ExteriorZoneEntity?

    @Query("SELECT * FROM exterior_zones WHERE isSynced = 0")
    suspend fun getUnsyncedExteriorZones(): List<ExteriorZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExteriorZone(zone: ExteriorZoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExteriorZones(zones: List<ExteriorZoneEntity>)

    @Transaction
    suspend fun upsertRemoteExteriorZone(remote: ExteriorZoneEntity) {
        val existing = getExteriorZoneById(remote.id)
            ?: if (remote.remoteId != null) getExteriorZoneByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertExteriorZone(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("UPDATE exterior_zones SET isActive = 0, isSynced = 0 WHERE id = :id")
    suspend fun deleteExteriorZone(id: String)

    @Query("UPDATE exterior_zones SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markExteriorZoneSynced(id: String, remoteId: String)
}
