package com.example.ordinarioalansalinas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.ordinarioalansalinas.data.local.entity.IncidentEntity
import com.example.ordinarioalansalinas.data.local.entity.IncidentHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    @Query("SELECT * FROM incidents ORDER BY createdAtEpochMillis DESC")
    fun observeAllIncidents(): Flow<List<IncidentEntity>>

    @Query(
        "SELECT i.* FROM incidents AS i " +
            "LEFT JOIN buildings AS directBuilding ON directBuilding.id = i.buildingId " +
            "LEFT JOIN floors AS incidentFloor ON incidentFloor.id = i.floorId " +
            "LEFT JOIN buildings AS floorBuilding ON floorBuilding.id = incidentFloor.buildingId " +
            "LEFT JOIN spaces AS incidentSpace ON incidentSpace.id = i.spaceId " +
            "LEFT JOIN floors AS spaceFloor ON spaceFloor.id = incidentSpace.floorId " +
            "LEFT JOIN buildings AS spaceBuilding ON spaceBuilding.id = spaceFloor.buildingId " +
            "WHERE COALESCE(spaceBuilding.facultyId, floorBuilding.facultyId, directBuilding.facultyId) " +
            "IN (:facultyIds) ORDER BY i.createdAtEpochMillis DESC",
    )
    fun observeIncidentsForFaculties(facultyIds: List<String>): Flow<List<IncidentEntity>>

    @Query(
        "SELECT COALESCE(" +
            "(SELECT buildings.facultyId FROM spaces INNER JOIN floors ON floors.id = spaces.floorId " +
            "INNER JOIN buildings ON buildings.id = floors.buildingId WHERE spaces.id = incidents.spaceId), " +
            "(SELECT buildings.facultyId FROM floors INNER JOIN buildings " +
            "ON buildings.id = floors.buildingId WHERE floors.id = incidents.floorId), " +
            "(SELECT facultyId FROM buildings WHERE id = incidents.buildingId)" +
            ") FROM incidents WHERE id = :incidentId LIMIT 1",
    )
    suspend fun getIncidentFacultyId(incidentId: String): String?

    @Query("SELECT * FROM incidents WHERE id = :id LIMIT 1")
    fun observeIncident(id: String): Flow<IncidentEntity?>

    @Query("SELECT * FROM incidents WHERE id = :id LIMIT 1")
    suspend fun getIncidentById(id: String): IncidentEntity?

    @Query("SELECT * FROM incident_history WHERE incidentId = :incidentId")
    suspend fun getHistoryForIncident(incidentId: String): List<IncidentHistoryEntity>

    @Query("SELECT * FROM incidents WHERE reportedByUserId = :userId ORDER BY createdAtEpochMillis DESC")
    fun observeIncidentsReportedBy(userId: String): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM incidents WHERE assignedWorkerUserId = :workerUserId ORDER BY createdAtEpochMillis DESC")
    fun observeIncidentsAssignedTo(workerUserId: String): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM incidents WHERE status = :status ORDER BY createdAtEpochMillis DESC")
    fun observeIncidentsByStatus(status: String): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM incidents WHERE isSynced = 0 ORDER BY createdAtEpochMillis")
    suspend fun getUnsyncedIncidents(): List<IncidentEntity>

    @Query("SELECT * FROM incidents WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getIncidentByRemoteId(remoteId: String): IncidentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncident(incident: IncidentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncidents(incidents: List<IncidentEntity>)

    @Transaction
    suspend fun upsertRemoteIncident(remote: IncidentEntity) {
        val existing = getIncidentById(remote.id)
            ?: if (remote.remoteId != null) getIncidentByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertIncident(
            remote.copy(
                id = existing?.id ?: remote.id,
                videoLocalUri = existing?.videoLocalUri ?: remote.videoLocalUri,
                videoDurationSec = existing?.videoDurationSec ?: remote.videoDurationSec,
                isSynced = true,
            ),
        )
    }

    @Query("DELETE FROM incidents WHERE id = :id")
    suspend fun deleteIncident(id: String)

    @Query(
        "UPDATE incidents SET status = :status, updatedAtEpochMillis = :updatedAtEpochMillis, isSynced = 0 " +
            "WHERE id = :incidentId",
    )
    suspend fun updateStatus(
        incidentId: String,
        status: String,
        updatedAtEpochMillis: Long,
    )

    @Transaction
    suspend fun updateStatusAndAppendHistory(
        incidentId: String,
        status: String,
        updatedAtEpochMillis: Long,
        historyEntry: IncidentHistoryEntity,
    ) {
        updateStatus(incidentId, status, updatedAtEpochMillis)
        insertHistoryEntry(historyEntry)
    }

    @Query("UPDATE incidents SET assignedWorkerUserId = :workerUserId, isSynced = 0 WHERE id = :incidentId")
    suspend fun assignWorker(incidentId: String, workerUserId: String?)

    @Query("UPDATE incidents SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markIncidentSynced(id: String, remoteId: String)

    @Query("UPDATE incidents SET isSynced = 1 WHERE id = :id")
    suspend fun markIncidentSyncedWithoutRemoteId(id: String)

    @Query(
        "SELECT * FROM incident_history WHERE incidentId = :incidentId " +
            "ORDER BY changedAtEpochMillis ASC",
    )
    fun observeHistory(incidentId: String): Flow<List<IncidentHistoryEntity>>

    @Query("SELECT * FROM incident_history WHERE isSynced = 0 ORDER BY changedAtEpochMillis")
    suspend fun getUnsyncedHistory(): List<IncidentHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntry(entry: IncidentHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntries(entries: List<IncidentHistoryEntity>)

    @Transaction
    suspend fun upsertRemoteHistory(remote: IncidentHistoryEntity) {
        val existing = getHistoryById(remote.id)
            ?: if (remote.remoteId != null) getHistoryByRemoteId(remote.remoteId) else null
        if (existing?.isSynced == false) return
        insertHistoryEntry(remote.copy(id = existing?.id ?: remote.id, isSynced = true))
    }

    @Query("SELECT * FROM incident_history WHERE id = :id LIMIT 1")
    suspend fun getHistoryById(id: String): IncidentHistoryEntity?

    @Query("SELECT * FROM incident_history WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getHistoryByRemoteId(remoteId: String): IncidentHistoryEntity?

    @Query("UPDATE incident_history SET remoteId = :remoteId, isSynced = 1 WHERE id = :id")
    suspend fun markHistorySynced(id: String, remoteId: String)

    @Query("UPDATE incident_history SET isSynced = 1 WHERE id = :id")
    suspend fun markHistorySyncedWithoutRemoteId(id: String)
}
