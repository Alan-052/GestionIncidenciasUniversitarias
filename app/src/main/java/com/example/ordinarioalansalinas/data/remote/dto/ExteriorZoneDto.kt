package com.example.ordinarioalansalinas.data.remote.dto

data class ExteriorZoneDto(
    val id: String,
    val name: String,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    val qrCode: String?,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "description" to description,
        "latitude" to latitude,
        "longitude" to longitude,
        "qrCode" to qrCode,
        "isActive" to isActive,
    )
}
