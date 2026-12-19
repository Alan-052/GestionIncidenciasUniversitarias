package com.example.ordinarioalansalinas.domain.repository

import com.example.ordinarioalansalinas.domain.model.Incident
import com.example.ordinarioalansalinas.domain.model.IncidentHistoryEntry
import com.example.ordinarioalansalinas.domain.model.IncidentStatus
import com.example.ordinarioalansalinas.domain.model.User
import kotlinx.coroutines.flow.Flow

interface IncidentRepository {
    fun observeIncidentsVisibleTo(user: User): Flow<List<Incident>>

    fun observeIncident(incidentId: String, requestingUser: User): Flow<Incident?>

    fun observeIncidentHistory(incidentId: String, requestingUser: User): Flow<List<IncidentHistoryEntry>>

    suspend fun createIncident(incident: Incident): String

    suspend fun updateStatus(
        incidentId: String,
        newStatus: IncidentStatus,
        changedByUserId: String,
        requestingUser: User,
        observation: String? = null,
    )

    suspend fun assignWorker(incidentId: String, workerUserId: String?, requestingUser: User)

    suspend fun deleteIncident(incidentId: String, requestingUser: User)

    suspend fun synchronizePendingChanges()
}
