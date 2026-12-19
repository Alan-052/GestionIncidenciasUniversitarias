package com.example.ordinarioalansalinas.domain.model

enum class IncidentStatus(val displayName: String) {
    PENDING("Pendiente"),
    UNDER_REVIEW("En revisión"),
    IN_PROGRESS("En proceso"),
    RESOLVED("Resuelta"),
    CANCELLED("Cancelada"),
}

fun IncidentStatus.canTransitionTo(next: IncidentStatus): Boolean = when (this) {
    IncidentStatus.PENDING ->
        next == IncidentStatus.UNDER_REVIEW ||
            next == IncidentStatus.RESOLVED ||
            next == IncidentStatus.CANCELLED
    IncidentStatus.UNDER_REVIEW ->
        next == IncidentStatus.IN_PROGRESS ||
            next == IncidentStatus.RESOLVED ||
            next == IncidentStatus.CANCELLED
    IncidentStatus.IN_PROGRESS -> next == IncidentStatus.RESOLVED || next == IncidentStatus.CANCELLED
    IncidentStatus.RESOLVED, IncidentStatus.CANCELLED -> false
}

data class Incident(
    val id: String,
    val title: String,
    val description: String,
    val categoryId: String,
    val categoryName: String,
    val location: LocationSelection,
    val reportedByUserId: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val status: IncidentStatus = IncidentStatus.PENDING,
    val assignedWorkerUserId: String? = null,
    val photoLocalUri: String? = null,
    val photoBase64: String? = null,
    val videoLocalUri: String? = null,
    val videoDurationSec: Int? = null,
)
