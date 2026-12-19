package com.example.ordinarioalansalinas.data.remote.dto

data class IncidentDto(
    val id: String,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val location: Map<String, Any?>,
    val reportedByUserId: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val status: String,
    val assignedWorkerUserId: String?,
    val photoBase64: String?,
    val videoLocalUri: String? = null,
    val videoDurationSec: Int? = null,
) {
    init {
        require(id.isNotBlank()) { "Incident id must not be blank" }
        require(photoBase64 == null || photoBase64.length <= MAX_PHOTO_BASE64_CHARS) {
            "Incident photo exceeds the configured Firestore payload limit"
        }
    }

    // Local video paths are intentionally kept out of Firestore documents.
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "description" to description,
        "categoryId" to categoryId,
        "categoryName" to categoryName,
        "location" to location,
        "reportedByUserId" to reportedByUserId,
        "createdAtEpochMillis" to createdAtEpochMillis,
        "updatedAtEpochMillis" to updatedAtEpochMillis,
        "status" to status,
        "assignedWorkerUserId" to assignedWorkerUserId,
        "photoBase64" to photoBase64,
    )

    private companion object {
        const val MAX_PHOTO_BASE64_CHARS = 512 * 1024
    }
}
