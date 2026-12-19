package com.example.ordinarioalansalinas.domain.model

data class IncidentHistoryEntry(
    val id: String,
    val incidentId: String,
    val previousStatus: IncidentStatus?,
    val newStatus: IncidentStatus,
    val changedByUserId: String,
    val changedAtEpochMillis: Long,
    val observation: String? = null,
)
