package com.example.ordinarioalansalinas.data.repository

import android.content.Context
import android.net.Uri
import com.example.ordinarioalansalinas.core.media.Base64ImageConverter
import com.example.ordinarioalansalinas.core.media.LocalVideoEvidence
import com.example.ordinarioalansalinas.data.local.dao.IncidentDao
import com.example.ordinarioalansalinas.data.local.entity.IncidentEntity
import com.example.ordinarioalansalinas.data.mapper.toDomain
import com.example.ordinarioalansalinas.data.mapper.toDto
import com.example.ordinarioalansalinas.data.mapper.toEntity
import com.example.ordinarioalansalinas.data.remote.FirebaseDataSource
import com.example.ordinarioalansalinas.domain.model.Incident
import com.example.ordinarioalansalinas.domain.model.IncidentHistoryEntry
import com.example.ordinarioalansalinas.domain.model.IncidentStatus
import com.example.ordinarioalansalinas.domain.model.canTransitionTo
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.IncidentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class IncidentRepositoryImpl(
    context: Context,
    private val incidentDao: IncidentDao,
    private val firebaseDataSource: FirebaseDataSource,
) : IncidentRepository {
    private val appContext = context.applicationContext

    override fun observeIncidentsVisibleTo(user: User): Flow<List<Incident>> {
        if (!user.isActive) return flowOf(emptyList())
        val source = when (user.role) {
            UserRole.REPORTER -> incidentDao.observeIncidentsReportedBy(user.id)
            UserRole.WORKER -> incidentDao.observeIncidentsAssignedTo(user.id)
            UserRole.SUPERADMIN -> incidentDao.observeAllIncidents()
            UserRole.COORDINATOR -> incidentDao.observeAllIncidents()
        }
        return source.map { incidents -> incidents.map { it.toDomain() } }
    }

    override fun observeIncident(incidentId: String, requestingUser: User): Flow<Incident?> {
        val source = incidentDao.observeIncident(incidentId)
        return source.map { entity ->
            entity?.takeIf { canViewIncidentWithoutFacultyScope(requestingUser, it) }?.toDomain()
        }
    }

    override fun observeIncidentHistory(
        incidentId: String,
        requestingUser: User,
    ): Flow<List<IncidentHistoryEntry>> =
        combine(
            observeIncident(incidentId, requestingUser),
            incidentDao.observeHistory(incidentId),
        ) { incident, entries ->
            if (incident == null) emptyList() else entries.map { it.toDomain() }
        }

    override suspend fun createIncident(incident: Incident): String {
        val preparedIncident = preparePhoto(incident)
        val pendingEntity = preparedIncident.toEntity(isSynced = false)
        incidentDao.insertIncident(pendingEntity)
        synchronizeIfOnline()
        return preparedIncident.id
    }

    override suspend fun updateStatus(
        incidentId: String,
        newStatus: IncidentStatus,
        changedByUserId: String,
        requestingUser: User,
        observation: String?,
    ) {
        require(changedByUserId.isNotBlank()) { "Status change user id must not be blank" }
        require(requestingUser.isActive && requestingUser.id == changedByUserId) {
            "An active user may only change incidents as themselves"
        }
        val previousIncident = incidentDao.observeIncident(incidentId).first()
            ?: error("Incident not found: $incidentId")
        require(canManageIncident(requestingUser, previousIncident)) {
            "No tienes permiso para gestionar esta incidencia"
        }
        val previousStatus = IncidentStatus.valueOf(previousIncident.status)
        require(previousStatus.canTransitionTo(newStatus)) {
            "Cannot move an incident from ${previousStatus.displayName} to ${newStatus.displayName}"
        }

        val changedAt = System.currentTimeMillis()
        val historyEntry = IncidentHistoryEntry(
            id = UUID.randomUUID().toString(),
            incidentId = incidentId,
            previousStatus = previousStatus,
            newStatus = newStatus,
            changedByUserId = changedByUserId,
            changedAtEpochMillis = changedAt,
            observation = observation?.trim()?.takeIf(String::isNotEmpty),
        )
        incidentDao.updateStatusAndAppendHistory(
            incidentId = incidentId,
            status = newStatus.name,
            updatedAtEpochMillis = changedAt,
            historyEntry = historyEntry.toEntity(),
        )
        synchronizeIfOnline()
    }

    override suspend fun assignWorker(
        incidentId: String,
        workerUserId: String?,
        requestingUser: User,
    ) {
        val incident = incidentDao.observeIncident(incidentId).first()
            ?: error("Incident not found: $incidentId")
        require(
            requestingUser.isActive &&
                (requestingUser.role == UserRole.SUPERADMIN ||
                    requestingUser.role == UserRole.COORDINATOR &&
                    requestingUser.hasCatalogManagementAccess) &&
                canViewIncident(requestingUser, incident)
        ) { "No tienes permiso para asignar trabajadores a esta incidencia" }
        require(workerUserId == null || workerUserId.isNotBlank()) {
            "Worker user id must not be blank"
        }
        incidentDao.assignWorker(incidentId, workerUserId)
        synchronizeIfOnline()
    }

    override suspend fun deleteIncident(incidentId: String, requestingUser: User) {
        require(requestingUser.isActive &&
            (requestingUser.role == UserRole.SUPERADMIN || requestingUser.role == UserRole.COORDINATOR)
        ) { "Only an active coordinator or superadministrator can delete incidents" }
        val incident = requireNotNull(incidentDao.getIncidentById(incidentId)) {
            "Incident not found: $incidentId"
        }
        require(canViewIncident(requestingUser, incident)) {
            "No tienes permiso para eliminar incidencias fuera de tu facultad asignada"
        }
        require(
            incident.status == IncidentStatus.RESOLVED.name ||
                incident.status == IncidentStatus.CANCELLED.name,
        ) { "Only resolved or cancelled incidents can be deleted" }
        require(firebaseDataSource.isNetworkAvailable()) {
            "An internet connection is required to delete the incident from Firestore"
        }

        firebaseDataSource.deleteIncidentAndHistory(incident.remoteId ?: incident.id)
        incidentDao.deleteIncident(incident.id)
        LocalVideoEvidence.deleteOwnedVideo(appContext, incident.videoLocalUri?.let(Uri::parse))
        Base64ImageConverter.deleteCachedImage(appContext, incident.photoLocalUri?.let(Uri::parse))
    }

    override suspend fun synchronizePendingChanges() {
        if (!firebaseDataSource.isNetworkAvailable()) return

        incidentDao.getUnsyncedIncidents().forEach { entity ->
            val remoteId = firebaseDataSource.saveIncident(entity.id, entity.toDomain().toDto())
            incidentDao.markIncidentSynced(entity.id, remoteId)
        }
        incidentDao.getUnsyncedHistory().forEach { entity ->
            val remoteId = firebaseDataSource.saveIncidentHistory(entity.id, entity.toDomain().toDto())
            incidentDao.markHistorySynced(entity.id, remoteId)
        }

        firebaseDataSource.getIncidents().forEach { remote ->
            incidentDao.upsertRemoteIncident(remote.toEntity())
        }
        firebaseDataSource.getIncidentHistory().forEach { remote ->
            incidentDao.upsertRemoteHistory(remote.toEntity())
        }
    }

    private suspend fun preparePhoto(incident: Incident): Incident {
        val existingBase64 = incident.photoBase64
        if (existingBase64 != null) {
            require(existingBase64.length <= MAX_PHOTO_BASE64_CHARS) {
                "Photo Base64 exceeds the Firestore document size limit"
            }
            return incident
        }

        val localUri = incident.photoLocalUri ?: return incident
        val base64 = withContext(Dispatchers.IO) {
            Base64ImageConverter.uriToBase64(
                context = appContext,
                uri = Uri.parse(localUri),
                maxBase64Bytes = MAX_PHOTO_BASE64_CHARS,
            )
        }
        return incident.copy(photoBase64 = base64)
    }

    private suspend fun synchronizeIfOnline() {
        if (firebaseDataSource.isNetworkAvailable()) synchronizePendingChanges()
    }

    private suspend fun canViewIncident(user: User, incident: IncidentEntity): Boolean {
        if (!user.isActive) return false
        return when (user.role) {
            UserRole.SUPERADMIN -> true
            UserRole.COORDINATOR -> true
            UserRole.WORKER -> incident.assignedWorkerUserId == user.id
            UserRole.REPORTER -> incident.reportedByUserId == user.id
        }
    }

    private fun canViewIncidentWithoutFacultyScope(
        user: User,
        incident: IncidentEntity,
    ): Boolean = user.isActive && when (user.role) {
        UserRole.SUPERADMIN -> true
        UserRole.COORDINATOR -> true
        UserRole.WORKER -> incident.assignedWorkerUserId == user.id
        UserRole.REPORTER -> incident.reportedByUserId == user.id
    }

    private suspend fun canManageIncident(
        user: User,
        incident: IncidentEntity,
    ): Boolean = when (user.role) {
        UserRole.SUPERADMIN, UserRole.COORDINATOR -> canViewIncident(user, incident)
        UserRole.WORKER -> canViewIncident(user, incident)
        UserRole.REPORTER -> false
    }

    private companion object {
        const val MAX_PHOTO_BASE64_CHARS = 512 * 1024
    }
}
