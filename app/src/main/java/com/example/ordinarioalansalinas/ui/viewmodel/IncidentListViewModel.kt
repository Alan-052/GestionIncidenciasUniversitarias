package com.example.ordinarioalansalinas.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ordinarioalansalinas.domain.model.Incident
import com.example.ordinarioalansalinas.domain.model.IncidentHistoryEntry
import com.example.ordinarioalansalinas.domain.model.IncidentStatus
import com.example.ordinarioalansalinas.domain.model.canTransitionTo
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import com.example.ordinarioalansalinas.domain.repository.IncidentRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IncidentListUiState(
    val activeUser: User? = null,
    val incidents: List<Incident> = emptyList(),
    val selectedIncident: Incident? = null,
    val history: List<IncidentHistoryEntry> = emptyList(),
    val workers: List<User> = emptyList(),
    val users: List<User> = emptyList(),
    val selectedWorkerId: String? = null,
    val observation: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
) {
    val canDeleteSelectedIncident: Boolean
        get() = activeUser?.isActive == true &&
            (activeUser.role == UserRole.SUPERADMIN || activeUser.role == UserRole.COORDINATOR) &&
            (selectedIncident?.status == IncidentStatus.RESOLVED ||
                selectedIncident?.status == IncidentStatus.CANCELLED)
}

class IncidentListViewModel(
    private val authRepository: AuthRepository,
    private val incidentRepository: IncidentRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(IncidentListUiState())
    val uiState: StateFlow<IncidentListUiState> = _uiState.asStateFlow()
    private var incidentsJob: Job? = null
    private var detailJob: Job? = null
    private var historyJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.activeUser.collect { user ->
                val previousUser = uiState.value.activeUser
                _uiState.update { it.copy(activeUser = user) }
                if (previousUser?.id != user?.id ||
                    previousUser?.role != user?.role ||
                    previousUser?.isActive != user?.isActive
                ) {
                    observeIncidentsFor(user)
                }
            }
        }
        viewModelScope.launch {
            authRepository.observeUsers().collect { users ->
                _uiState.update {
                    it.copy(
                        users = users,
                        workers = users.filter { user ->
                            user.isActive && user.role == UserRole.WORKER
                        },
                    )
                }
            }
        }
    }

    fun selectIncident(incidentId: String?) {
        detailJob?.cancel()
        historyJob?.cancel()
        if (incidentId == null) {
            _uiState.update {
                it.copy(selectedIncident = null, history = emptyList(), selectedWorkerId = null)
            }
            return
        }
        val user = uiState.value.activeUser
        if (user == null || !user.isActive) {
            showError("Inicia sesión con una cuenta activa para consultar incidencias")
            return
        }
        _uiState.update {
            it.copy(selectedIncident = null, history = emptyList(), selectedWorkerId = null)
        }

        detailJob = viewModelScope.launch {
            val initialIncident = incidentRepository.observeIncident(incidentId, user).first()
            if (initialIncident == null) {
                showError("Incidencia no encontrada o no tienes permiso para consultarla")
                return@launch
            }
            if (!canView(user, initialIncident)) {
                showError("No tienes permiso para consultar esta incidencia")
                _uiState.update { it.copy(selectedIncident = null, history = emptyList()) }
                return@launch
            }
            _uiState.update {
                it.copy(
                    selectedIncident = initialIncident,
                    selectedWorkerId = initialIncident.assignedWorkerUserId,
                    history = emptyList(),
                )
            }
            historyJob = viewModelScope.launch {
                incidentRepository.observeIncidentHistory(incidentId, user).collect { history ->
                    if (uiState.value.selectedIncident?.id == incidentId) {
                        _uiState.update { it.copy(history = history) }
                    }
                }
            }
            incidentRepository.observeIncident(incidentId, user).collect { incident ->
                if (incident == null) {
                    if (uiState.value.selectedIncident?.id == incidentId) {
                        _uiState.update {
                            it.copy(
                                selectedIncident = null,
                                selectedWorkerId = null,
                                history = emptyList(),
                            )
                        }
                    }
                } else if (canView(user, incident)) {
                    _uiState.update {
                        it.copy(
                            selectedIncident = incident,
                            selectedWorkerId = incident.assignedWorkerUserId,
                        )
                    }
                }
            }
        }
    }

    fun onObservationChanged(value: String) {
        _uiState.update { it.copy(observation = value, errorMessage = null) }
    }

    fun onWorkerSelected(workerUserId: String?) {
        if (workerUserId != null && uiState.value.workers.none { it.id == workerUserId }) {
            showError("El trabajador seleccionado no está disponible")
            return
        }
        _uiState.update { it.copy(selectedWorkerId = workerUserId, errorMessage = null) }
    }

    fun updateStatus(status: IncidentStatus) {
        val state = uiState.value
        val user = state.activeUser
        val incident = state.selectedIncident
        if (user?.isActive != true || incident == null || !canChangeStatus(user, incident)) {
            showError("No tienes permiso para cambiar el estado de esta incidencia")
            return
        }
        if (!incident.status.canTransitionTo(status)) {
            showError("No se permiten retrocesos ni cambios desde un estado final")
            return
        }
        performAction("Estado actualizado") {
            incidentRepository.updateStatus(
                incidentId = incident.id,
                newStatus = status,
                changedByUserId = user.id,
                requestingUser = user,
                observation = state.observation.trim().takeIf(String::isNotEmpty),
            )
            _uiState.update { it.copy(observation = "") }
        }
    }

    fun assignSelectedWorker() {
        val state = uiState.value
        val user = state.activeUser
        val incident = state.selectedIncident
        if (user?.isActive != true || incident == null ||
            !(user.role == UserRole.SUPERADMIN ||
                user.role == UserRole.COORDINATOR && user.canManageCatalog)
        ) {
            showError("Se requiere superadministración o permiso delegado de catálogo para asignar trabajadores")
            return
        }
        performAction("Asignación actualizada") {
            incidentRepository.assignWorker(incident.id, state.selectedWorkerId, user)
        }
    }

    fun deleteSelectedIncident() {
        val state = uiState.value
        val user = state.activeUser
        val incident = state.selectedIncident
        if (!state.canDeleteSelectedIncident || user == null || incident == null) {
            showError("Solo coordinación o superadministración puede eliminar incidencias resueltas o canceladas")
            return
        }
        performAction("Incidencia eliminada definitivamente") {
            incidentRepository.deleteIncident(incident.id, user)
            detailJob?.cancel()
            historyJob?.cancel()
            _uiState.update {
                it.copy(selectedIncident = null, history = emptyList(), selectedWorkerId = null)
            }
        }
    }

    fun synchronize() = performAction("Sincronización completada") {
        incidentRepository.synchronizePendingChanges()
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun observeIncidentsFor(user: User?) {
        incidentsJob?.cancel()
        detailJob?.cancel()
        historyJob?.cancel()
        _uiState.update {
            it.copy(
                incidents = emptyList(),
                selectedIncident = null,
                history = emptyList(),
                selectedWorkerId = null,
            )
        }
        if (user == null || !user.isActive) {
            return
        }
        incidentsJob = viewModelScope.launch {
            incidentRepository.observeIncidentsVisibleTo(user).collect { incidents ->
                var selectedIncidentWasRemoved = false
                _uiState.update { state ->
                    val selected = state.selectedIncident?.let { current ->
                        incidents.firstOrNull { it.id == current.id }
                    }
                    selectedIncidentWasRemoved = state.selectedIncident != null && selected == null
                    state.copy(
                        incidents = incidents,
                        selectedIncident = selected,
                        history = if (selected == null) emptyList() else state.history,
                        selectedWorkerId = if (selected == null) null else state.selectedWorkerId,
                    )
                }
                if (selectedIncidentWasRemoved) {
                    detailJob?.cancel()
                    historyJob?.cancel()
                }
            }
        }
    }

    private fun canView(user: User, incident: Incident): Boolean = user.isActive && when (user.role) {
        UserRole.SUPERADMIN, UserRole.COORDINATOR -> true
        UserRole.WORKER -> incident.assignedWorkerUserId == user.id
        UserRole.REPORTER -> incident.reportedByUserId == user.id
    }

    private fun canChangeStatus(user: User, incident: Incident): Boolean = when (user.role) {
        UserRole.SUPERADMIN, UserRole.COORDINATOR -> true
        UserRole.WORKER -> incident.assignedWorkerUserId == user.id
        UserRole.REPORTER -> false
    }

    private fun performAction(successMessage: String, action: suspend () -> Unit) {
        if (uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                action()
                _uiState.update { it.copy(infoMessage = successMessage) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError(exception.message ?: "No se pudo completar la operación")
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }
}
