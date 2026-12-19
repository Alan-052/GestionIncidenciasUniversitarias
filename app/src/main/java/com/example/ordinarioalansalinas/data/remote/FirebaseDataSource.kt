package com.example.ordinarioalansalinas.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.ordinarioalansalinas.data.remote.dto.BuildingDto
import com.example.ordinarioalansalinas.data.remote.dto.CategoryDto
import com.example.ordinarioalansalinas.data.remote.dto.ExteriorZoneDto
import com.example.ordinarioalansalinas.data.remote.dto.FacultyDto
import com.example.ordinarioalansalinas.data.remote.dto.FloorDto
import com.example.ordinarioalansalinas.data.remote.dto.IncidentDto
import com.example.ordinarioalansalinas.data.remote.dto.IncidentHistoryDto
import com.example.ordinarioalansalinas.data.remote.dto.SpaceDto
import com.example.ordinarioalansalinas.data.remote.dto.UserDto
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirebaseDataSource(
    context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isNetworkAvailable(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    suspend fun saveUser(user: UserDto): String =
        save(COLLECTION_USERS, user.id, user.toFirestoreMap())

    suspend fun getUser(userId: String): UserDto? {
        require(userId.isNotBlank()) { "User id must not be blank" }
        val snapshot = firestore.collection(COLLECTION_USERS).document(userId).get().await()
        val data = snapshot.data ?: return null
        return UserDto.fromFirestore(snapshot.id, data)
    }

    suspend fun getUsers(): List<UserDto> =
        firestore.collection(COLLECTION_USERS).get().await().documents.mapNotNull { document ->
            document.data?.let { UserDto.fromFirestore(document.id, it) }
        }

    suspend fun getBuildings(): List<BuildingDto> =
        firestore.collection(COLLECTION_BUILDINGS).get().await().documents.mapNotNull { document ->
            document.data?.toBuildingDto(document.id)
        }

    suspend fun getFaculties(): List<FacultyDto> =
        firestore.collection(COLLECTION_FACULTIES).get().await().documents.mapNotNull { document ->
            document.data?.toFacultyDto(document.id)
        }

    suspend fun getFloors(): List<FloorDto> =
        firestore.collection(COLLECTION_FLOORS).get().await().documents.mapNotNull { document ->
            document.data?.toFloorDto(document.id)
        }

    suspend fun getSpaces(): List<SpaceDto> =
        firestore.collection(COLLECTION_SPACES).get().await().documents.mapNotNull { document ->
            document.data?.toSpaceDto(document.id)
        }

    suspend fun getExteriorZones(): List<ExteriorZoneDto> =
        firestore.collection(COLLECTION_EXTERIOR_ZONES).get().await().documents.mapNotNull { document ->
            document.data?.toExteriorZoneDto(document.id)
        }

    suspend fun getCategories(): List<CategoryDto> =
        firestore.collection(COLLECTION_CATEGORIES).get().await().documents.mapNotNull { document ->
            document.data?.toCategoryDto(document.id)
        }

    suspend fun getIncidents(): List<IncidentDto> =
        firestore.collection(COLLECTION_INCIDENTS).get().await().documents.mapNotNull { document ->
            document.data?.toIncidentDto(document.id)
        }

    suspend fun getIncidentHistory(): List<IncidentHistoryDto> =
        firestore.collection(COLLECTION_INCIDENT_HISTORY).get().await().documents.mapNotNull { document ->
            document.data?.toIncidentHistoryDto(document.id)
        }

    suspend fun saveBuilding(building: BuildingDto): String =
        save(COLLECTION_BUILDINGS, building.id, building.toFirestoreMap())

    suspend fun saveBuilding(id: String, data: Map<String, Any?>): String =
        save(COLLECTION_BUILDINGS, id, data)

    suspend fun saveFaculty(faculty: FacultyDto): String =
        save(COLLECTION_FACULTIES, faculty.id, faculty.toFirestoreMap())

    suspend fun saveFaculty(id: String, data: Map<String, Any?>): String =
        save(COLLECTION_FACULTIES, id, data)

    suspend fun saveFloor(floor: FloorDto): String =
        save(COLLECTION_FLOORS, floor.id, floor.toFirestoreMap())

    suspend fun saveFloor(id: String, data: Map<String, Any?>): String =
        save(COLLECTION_FLOORS, id, data)

    suspend fun saveSpace(space: SpaceDto): String =
        save(COLLECTION_SPACES, space.id, space.toFirestoreMap())

    suspend fun saveSpace(id: String, data: Map<String, Any?>): String =
        save(COLLECTION_SPACES, id, data)

    suspend fun saveExteriorZone(zone: ExteriorZoneDto): String =
        save(COLLECTION_EXTERIOR_ZONES, zone.id, zone.toFirestoreMap())

    suspend fun saveExteriorZone(id: String, data: Map<String, Any?>): String =
        save(COLLECTION_EXTERIOR_ZONES, id, data)

    suspend fun saveCategory(category: CategoryDto): String =
        save(COLLECTION_CATEGORIES, category.id, category.toFirestoreMap())

    suspend fun saveCategory(categoryId: String, data: Map<String, Any?>): String =
        save(COLLECTION_CATEGORIES, categoryId, data)

    suspend fun saveIncident(incident: IncidentDto): String =
        save(COLLECTION_INCIDENTS, incident.id, incident.toFirestoreMap())

    suspend fun saveIncident(incidentId: String, data: Map<String, Any?>): String =
        save(COLLECTION_INCIDENTS, incidentId, data)

    suspend fun saveIncidentHistory(entry: IncidentHistoryDto): String =
        save(COLLECTION_INCIDENT_HISTORY, entry.id, entry.toFirestoreMap())

    suspend fun saveIncidentHistory(entryId: String, data: Map<String, Any?>): String =
        save(COLLECTION_INCIDENT_HISTORY, entryId, data)

    suspend fun deleteIncidentAndHistory(incidentId: String) {
        require(incidentId.isNotBlank()) { "Incident id must not be blank" }
        val historyDocuments = firestore.collection(COLLECTION_INCIDENT_HISTORY)
            .whereEqualTo("incidentId", incidentId)
            .get()
            .await()
            .documents
        val documents = historyDocuments.map { it.reference } +
            firestore.collection(COLLECTION_INCIDENTS).document(incidentId)
        documents.chunked(MAX_BATCH_DELETE_DOCUMENTS).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach(batch::delete)
            batch.commit().await()
        }
    }

    suspend fun deleteFacultyHierarchy(facultyId: String, facultyDocumentId: String = facultyId) {
        require(facultyId.isNotBlank()) { "Faculty id must not be blank" }
        require(facultyDocumentId.isNotBlank()) { "Faculty document id must not be blank" }
        val buildings = firestore.collection(COLLECTION_BUILDINGS)
            .whereEqualTo("facultyId", facultyId)
            .get()
            .await()
            .documents
        val buildingIds = buildings.map { it.id }
        val floors = buildingIds.chunked(MAX_WHERE_IN_DOCUMENTS).flatMap { ids ->
            firestore.collection(COLLECTION_FLOORS)
                .whereIn("buildingId", ids)
                .get()
                .await()
                .documents
        }
        val floorIds = floors.map { it.id }
        val spaces = floorIds.chunked(MAX_WHERE_IN_DOCUMENTS).flatMap { ids ->
            firestore.collection(COLLECTION_SPACES)
                .whereIn("floorId", ids)
                .get()
                .await()
                .documents
        }
        val references = spaces.map { it.reference } +
            floors.map { it.reference } +
            buildings.map { it.reference } +
            firestore.collection(COLLECTION_FACULTIES).document(facultyDocumentId)
        references.chunked(MAX_BATCH_DELETE_DOCUMENTS).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach(batch::delete)
            batch.commit().await()
        }
    }

    private suspend fun save(
        collection: String,
        documentId: String,
        data: Map<String, Any?>,
    ): String {
        require(documentId.isNotBlank()) { "Firestore document id must not be blank" }
        firestore.collection(collection).document(documentId).set(data).await()
        return documentId
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_BUILDINGS = "buildings"
        const val COLLECTION_FACULTIES = "faculties"
        const val COLLECTION_FLOORS = "floors"
        const val COLLECTION_SPACES = "spaces"
        const val COLLECTION_EXTERIOR_ZONES = "exterior_zones"
        const val COLLECTION_CATEGORIES = "categories"
        const val COLLECTION_INCIDENTS = "incidents"
        const val COLLECTION_INCIDENT_HISTORY = "incident_history"
        const val MAX_WHERE_IN_DOCUMENTS = 30
        const val MAX_BATCH_DELETE_DOCUMENTS = 450
    }
}

private fun Map<String, Any>.toFacultyDto(documentId: String) = FacultyDto(
    id = documentId,
    code = requiredString("code"),
    name = requiredString("name"),
    description = optionalString("description"),
    latitude = optionalDouble("latitude"),
    longitude = optionalDouble("longitude"),
    coordinatorUserId = optionalString("coordinatorUserId"),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toBuildingDto(documentId: String) = BuildingDto(
    id = documentId,
    facultyId = optionalString("facultyId") ?: "cu-toluca-faculty-unassigned",
    code = requiredString("code"),
    name = requiredString("name"),
    description = optionalString("description"),
    latitude = optionalDouble("latitude"),
    longitude = optionalDouble("longitude"),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toFloorDto(documentId: String) = FloorDto(
    id = documentId,
    buildingId = requiredString("buildingId"),
    name = requiredString("name"),
    level = optionalLong("level")?.toInt(),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toSpaceDto(documentId: String) = SpaceDto(
    id = documentId,
    floorId = requiredString("floorId"),
    name = requiredString("name"),
    type = requiredString("type"),
    qrCode = optionalString("qrCode"),
    coordinatorUserId = optionalString("coordinatorUserId"),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toExteriorZoneDto(documentId: String) = ExteriorZoneDto(
    id = documentId,
    name = requiredString("name"),
    description = optionalString("description"),
    latitude = requiredDouble("latitude"),
    longitude = requiredDouble("longitude"),
    qrCode = optionalString("qrCode"),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toCategoryDto(documentId: String) = CategoryDto(
    id = documentId,
    name = requiredString("name"),
    description = optionalString("description"),
    isActive = optionalBoolean("isActive") ?: true,
)

private fun Map<String, Any>.toIncidentDto(documentId: String): IncidentDto {
    val location = this["location"] as? Map<*, *>
        ?: error("Firestore incident document '$documentId' has no location map")
    return IncidentDto(
        id = documentId,
        title = requiredString("title"),
        description = requiredString("description"),
        categoryId = requiredString("categoryId"),
        categoryName = requiredString("categoryName"),
        location = location.entries.associate { (key, value) ->
            (key as? String ?: error("Incident location contains a non-string key")) to value
        },
        reportedByUserId = requiredString("reportedByUserId"),
        createdAtEpochMillis = requiredLong("createdAtEpochMillis"),
        updatedAtEpochMillis = requiredLong("updatedAtEpochMillis"),
        status = requiredString("status"),
        assignedWorkerUserId = optionalString("assignedWorkerUserId"),
        photoBase64 = optionalString("photoBase64"),
    )
}

private fun Map<String, Any>.toIncidentHistoryDto(documentId: String) = IncidentHistoryDto(
    id = documentId,
    incidentId = requiredString("incidentId"),
    previousStatus = optionalString("previousStatus"),
    newStatus = requiredString("newStatus"),
    changedByUserId = requiredString("changedByUserId"),
    changedAtEpochMillis = requiredLong("changedAtEpochMillis"),
    observation = optionalString("observation"),
)

private fun Map<String, Any>.requiredString(key: String): String =
    optionalString(key) ?: error("Firestore document is missing string field '$key'")

private fun Map<String, Any>.optionalString(key: String): String? =
    when (val value = this[key]) {
        null -> null
        is String -> value
        else -> error("Firestore field '$key' is not a string")
    }

private fun Map<String, Any>.requiredLong(key: String): Long =
    optionalLong(key) ?: error("Firestore document is missing numeric field '$key'")

private fun Map<String, Any>.optionalLong(key: String): Long? =
    when (val value = this[key]) {
        null -> null
        is Number -> value.toLong()
        else -> error("Firestore field '$key' is not numeric")
    }

private fun Map<String, Any>.requiredDouble(key: String): Double =
    optionalDouble(key) ?: error("Firestore document is missing numeric field '$key'")

private fun Map<String, Any>.optionalDouble(key: String): Double? =
    when (val value = this[key]) {
        null -> null
        is Number -> value.toDouble()
        else -> error("Firestore field '$key' is not numeric")
    }

private fun Map<String, Any>.optionalBoolean(key: String): Boolean? =
    when (val value = this[key]) {
        null -> null
        is Boolean -> value
        else -> error("Firestore field '$key' is not boolean")
    }
