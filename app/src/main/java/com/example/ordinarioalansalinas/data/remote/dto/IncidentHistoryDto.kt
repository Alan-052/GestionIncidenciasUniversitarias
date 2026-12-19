package com.example.ordinarioalansalinas.data.remote.dto

data class IncidentHistoryDto(
    val id: String,
    val incidentId: String,
    val previousStatus: String?,
    val newStatus: String,
    val changedByUserId: String,
    val changedAtEpochMillis: Long,
    val observation: String?,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "incidentId" to incidentId,
        "previousStatus" to previousStatus,
        "newStatus" to newStatus,
        "changedByUserId" to changedByUserId,
        "changedAtEpochMillis" to changedAtEpochMillis,
        "observation" to observation,
    )
}
