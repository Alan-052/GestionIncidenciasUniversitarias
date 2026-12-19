package com.example.ordinarioalansalinas.data.remote.dto

data class SpaceDto(
    val id: String,
    val floorId: String,
    val name: String,
    val type: String,
    val qrCode: String?,
    val coordinatorUserId: String? = null,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "floorId" to floorId,
        "name" to name,
        "type" to type,
        "qrCode" to qrCode,
        "coordinatorUserId" to coordinatorUserId,
        "isActive" to isActive,
    )
}
