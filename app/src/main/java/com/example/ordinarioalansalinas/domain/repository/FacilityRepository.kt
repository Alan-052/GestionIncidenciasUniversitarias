package com.example.ordinarioalansalinas.domain.repository

import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.FloorQrLocation
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.domain.model.Space
import com.example.ordinarioalansalinas.domain.model.User
import kotlinx.coroutines.flow.Flow

interface FacilityRepository {
    fun observeFaculties(): Flow<List<Faculty>>

    fun observeBuildings(): Flow<List<Building>>

    fun observeBuildingsByFaculty(facultyId: String): Flow<List<Building>>

    fun observeFloors(buildingId: String): Flow<List<Floor>>

    fun observeSpaces(floorId: String): Flow<List<Space>>

    fun observeExteriorZones(): Flow<List<ExteriorZone>>

    fun observeCategories(): Flow<List<IncidentCategory>>

    suspend fun findLocationByQrCode(qrCode: String): LocationSelection?

    suspend fun findFloorByQrCode(qrCode: String): FloorQrLocation?

    suspend fun isQrCodeInUse(qrCode: String): Boolean

    suspend fun saveFaculty(faculty: Faculty)

    suspend fun saveBuilding(building: Building, requestingUser: User)

    suspend fun saveFloor(floor: Floor)

    suspend fun saveSpace(space: Space)

    suspend fun saveExteriorZone(zone: ExteriorZone, requestingUser: User)

    suspend fun saveCategory(category: IncidentCategory)

    suspend fun deleteBuilding(buildingId: String)

    suspend fun deleteFaculty(facultyId: String)

    suspend fun deleteFloor(floorId: String)

    suspend fun deleteSpace(spaceId: String)

    suspend fun deleteExteriorZone(zoneId: String)

    suspend fun deleteCategory(categoryId: String)

    suspend fun synchronizePendingChanges()
}
