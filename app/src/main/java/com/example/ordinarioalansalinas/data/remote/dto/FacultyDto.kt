package com.example.ordinarioalansalinas.data.remote.dto

data class FacultyDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val latitude: Double?,
    val longitude: Double?,
    val coordinatorUserId: String? = null,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "code" to code,
        "name" to name,
        "description" to description,
        "latitude" to latitude,
        "longitude" to longitude,
        "coordinatorUserId" to coordinatorUserId,
        "isActive" to isActive,
    )
}
