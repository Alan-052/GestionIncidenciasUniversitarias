package com.example.ordinarioalansalinas.data.remote.dto

data class FloorDto(
    val id: String,
    val buildingId: String,
    val name: String,
    val level: Int?,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "buildingId" to buildingId,
        "name" to name,
        "level" to level,
        "isActive" to isActive,
    )
}
