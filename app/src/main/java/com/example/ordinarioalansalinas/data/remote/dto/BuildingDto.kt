package com.example.ordinarioalansalinas.data.remote.dto

data class BuildingDto(
    val id: String,
    val facultyId: String,
    val code: String,
    val name: String,
    val description: String?,
    val latitude: Double?,
    val longitude: Double?,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "facultyId" to facultyId,
        "code" to code,
        "name" to name,
        "description" to description,
        "latitude" to latitude,
        "longitude" to longitude,
        "isActive" to isActive,
    )
}
