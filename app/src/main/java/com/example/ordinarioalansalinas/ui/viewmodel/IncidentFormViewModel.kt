package com.example.ordinarioalansalinas.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ordinarioalansalinas.core.location.LocationHelper
import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.FloorQrLocation
import com.example.ordinarioalansalinas.domain.model.Incident
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.domain.model.LocationSelectionSource
import com.example.ordinarioalansalinas.domain.model.Space
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import com.example.ordinarioalansalinas.domain.repository.FacilityRepository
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
import java.util.UUID

data class IncidentFormUiState(
    val activeUser: User? = null,
    val title: String = "",
    val description: String = "",
    val categories: List<IncidentCategory> = emptyList(),
    val faculties: List<Faculty> = emptyList(),
    val selectedCategoryId: String? = null,
    val buildings: List<Building> = emptyList(),
    val floors: List<Floor> = emptyList(),
    val spaces: List<Space> = emptyList(),
    val exteriorZones: List<ExteriorZone> = emptyList(),
    val selectedBuildingId: String? = null,
    val selectedFacultyId: String? = null,
    val selectedFloorId: String? = null,
    val selectedLocation: LocationSelection? = null,
    val pendingQrLocation: LocationSelection? = null,
    val pendingQrFloor: FloorQrLocation? = null,
    val photoUri: Uri? = null,
    val videoUri: Uri? = null,
    val videoDurationSec: Int? = null,
    val isLoading: Boolean = false,
    val isLocationLoading: Boolean = false,
    val isLocationConfirmed: Boolean = false,
    val mapCenterRequestId: Int = 0,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val createdIncidentId: String? = null,
)

class IncidentFormViewModel(
    private val authRepository: AuthRepository,
    private val facilityRepository: FacilityRepository,
    private val incidentRepository: IncidentRepository,
    private val locationHelper: LocationHelper,
) : ViewModel() {
    private val _uiState = MutableStateFlow(IncidentFormUiState())
    val uiState: StateFlow<IncidentFormUiState> = _uiState.asStateFlow()
    private var floorsJob: Job? = null
    private var spacesJob: Job? = null
    private var buildingsJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.activeUser.collect { user -> _uiState.update { it.copy(activeUser = user) } }
        }
        viewModelScope.launch {
            facilityRepository.observeCategories().collect { categories ->
                _uiState.update { state ->
                    state.copy(
                        categories = categories,
                        selectedCategoryId = state.selectedCategoryId
                            ?.takeIf { id -> categories.any { it.id == id } }
                            ?: categories.firstOrNull()?.id,
                    )
                }
            }
        }
        viewModelScope.launch {
            facilityRepository.observeFaculties().collect { faculties ->
                _uiState.update { state ->
                    state.copy(
                        faculties = faculties,
                        selectedFacultyId = state.selectedFacultyId
                            ?.takeIf { id -> faculties.any { it.id == id } },
                    )
                }
                val selection = uiState.value.selectedFacultyId
                    ?: faculties.firstOrNull()?.id
                if (selection != uiState.value.selectedFacultyId) onFacultySelected(selection)
            }
        }
        viewModelScope.launch {
            facilityRepository.observeExteriorZones().collect { zones ->
                _uiState.update { it.copy(exteriorZones = zones) }
            }
        }
    }

    fun onTitleChanged(value: String) = updateForm { copy(title = value, errorMessage = null) }

    fun onDescriptionChanged(value: String) = updateForm { copy(description = value, errorMessage = null) }

    fun onFacultySelected(facultyId: String?) {
        if (facultyId != null && uiState.value.faculties.none { it.id == facultyId }) {
            showError("La facultad seleccionada no está disponible")
            return
        }
        _uiState.update {
            val updated = it.copy(
                selectedFacultyId = facultyId,
                buildings = emptyList(),
                selectedBuildingId = null,
                floors = emptyList(),
                selectedFloorId = null,
                spaces = emptyList(),
                selectedLocation = null,
                pendingQrFloor = null,
                isLocationConfirmed = false,
                errorMessage = null,
            )
            updated.copy(selectedLocation = manualIndoorSelection(updated))
        }
        buildingsJob?.cancel()
        floorsJob?.cancel()
        spacesJob?.cancel()
        if (facultyId == null) return
        buildingsJob = viewModelScope.launch {
            facilityRepository.observeBuildingsByFaculty(facultyId).collect { buildings ->
                _uiState.update { state ->
                    state.copy(
                        buildings = buildings,
                        selectedBuildingId = state.selectedBuildingId
                            ?.takeIf { id -> buildings.any { it.id == id } },
                    )
                }
            }
        }
    }

    fun onCategorySelected(categoryId: String) {
        if (uiState.value.categories.none { it.id == categoryId }) {
            showError("La categoría seleccionada ya no está disponible")
            return
        }
        _uiState.update { it.copy(selectedCategoryId = categoryId, errorMessage = null) }
    }

    fun onBuildingSelected(buildingId: String?) {
        if (buildingId != null && uiState.value.buildings.none { it.id == buildingId }) {
            showError("El edificio seleccionado no está disponible")
            return
        }
        _uiState.update {
            val updated = it.copy(
                selectedBuildingId = buildingId,
                selectedFloorId = null,
                floors = emptyList(),
                spaces = emptyList(),
                selectedLocation = null,
                pendingQrFloor = null,
                isLocationConfirmed = false,
                errorMessage = null,
            )
            updated.copy(selectedLocation = manualIndoorSelection(updated))
        }
        floorsJob?.cancel()
        spacesJob?.cancel()
        if (buildingId == null) return
        floorsJob = viewModelScope.launch {
            facilityRepository.observeFloors(buildingId).collect { floors ->
                _uiState.update { it.copy(floors = floors) }
            }
        }
    }

    fun onFloorSelected(floorId: String?) {
        if (floorId != null && uiState.value.floors.none { it.id == floorId }) {
            showError("La planta seleccionada no está disponible")
            return
        }
        _uiState.update {
            val updated = it.copy(
                selectedFloorId = floorId,
                spaces = emptyList(),
                selectedLocation = null,
                pendingQrFloor = null,
                isLocationConfirmed = false,
                errorMessage = null,
            )
            updated.copy(selectedLocation = manualIndoorSelection(updated))
        }
        spacesJob?.cancel()
        if (floorId == null) return
        spacesJob = viewModelScope.launch {
            facilityRepository.observeSpaces(floorId).collect { spaces ->
                _uiState.update { it.copy(spaces = spaces) }
            }
        }
    }

    fun onSpaceSelected(spaceId: String) {
        val state = uiState.value
        val space = state.spaces.firstOrNull { it.id == spaceId }
        val building = state.buildings.firstOrNull { it.id == state.selectedBuildingId }
        val floor = state.floors.firstOrNull { it.id == state.selectedFloorId }
        if (space == null || building == null || floor == null) {
            showError("Selecciona edificio, planta y espacio")
            return
        }
        _uiState.update {
            it.copy(
                selectedLocation = LocationSelection.IndoorSpace(
                    buildingId = building.id,
                    floorId = floor.id,
                    spaceId = space.id,
                    displayName = "${building.name} · ${floor.name} · ${space.name}",
                    source = LocationSelectionSource.MANUAL,
                    latitude = building.latitude,
                    longitude = building.longitude,
                    qrCode = space.qrCode,
                ),
                isLocationConfirmed = true,
                errorMessage = null,
                mapCenterRequestId = it.mapCenterRequestId + 1,
            )
        }
    }

    fun useDetectedQrFloor() {
        val floor = uiState.value.pendingQrFloor ?: return
        _uiState.update {
            it.copy(
                selectedLocation = LocationSelection.IndoorSpace(
                    buildingId = floor.buildingId,
                    floorId = floor.floorId,
                    spaceId = null,
                    displayName = "${floor.buildingName} · ${floor.floorName}",
                    source = LocationSelectionSource.QR,
                    qrCode = "ORD-FLOOR:${floor.floorId}",
                ),
                pendingQrFloor = null,
                isLocationConfirmed = true,
                infoMessage = "Ubicación parcial de planta seleccionada",
                errorMessage = null,
            )
        }
    }

    fun clearSelectedLocation() {
        _uiState.update {
            it.copy(
                selectedLocation = null,
                isLocationConfirmed = false,
                errorMessage = null,
            )
        }
    }

    fun onExteriorZoneSelected(zoneId: String) {
        val zone = uiState.value.exteriorZones.firstOrNull { it.id == zoneId }
        if (zone == null) {
            showError("La zona exterior seleccionada no está disponible")
            return
        }
        _uiState.update {
            it.copy(
                selectedLocation = LocationSelection.OutdoorZone(
                    zoneId = zone.id,
                    displayName = zone.name,
                    source = LocationSelectionSource.MANUAL,
                    latitude = zone.latitude,
                    longitude = zone.longitude,
                    qrCode = zone.qrCode,
                ),
                isLocationConfirmed = true,
                errorMessage = null,
                mapCenterRequestId = it.mapCenterRequestId + 1,
            )
        }
    }

    fun lookupQrCode(qrCode: String) {
        if (qrCode.isBlank()) {
            showError("El código QR está vacío")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLocationLoading = true, pendingQrLocation = null, errorMessage = null)
            }
            try {
                val floorLocation = facilityRepository.findFloorByQrCode(qrCode.trim())
                if (floorLocation != null) {
                    val buildings = facilityRepository.observeBuildingsByFaculty(floorLocation.facultyId).first()
                    require(buildings.any { it.id == floorLocation.buildingId }) {
                        "El edificio asociado al QR de planta ya no está disponible"
                    }
                    val floors = facilityRepository.observeFloors(floorLocation.buildingId).first()
                    require(floors.any { it.id == floorLocation.floorId }) {
                        "La planta asociada al código QR ya no está disponible"
                    }
                    buildingsJob?.cancel()
                    floorsJob?.cancel()
                    spacesJob?.cancel()
                    _uiState.update {
                        it.copy(
                            selectedFacultyId = floorLocation.facultyId,
                            buildings = buildings,
                            selectedBuildingId = floorLocation.buildingId,
                            floors = floors,
                            selectedFloorId = floorLocation.floorId,
                            spaces = emptyList(),
                            selectedLocation = null,
                            pendingQrFloor = floorLocation,
                            isLocationConfirmed = false,
                            infoMessage = "Planta detectada. Selecciona un espacio en la pestaña Manual.",
                            errorMessage = null,
                        )
                    }
                    buildingsJob = viewModelScope.launch {
                        facilityRepository.observeBuildingsByFaculty(floorLocation.facultyId).collect { values ->
                            _uiState.update { it.copy(buildings = values) }
                        }
                    }
                    floorsJob = viewModelScope.launch {
                        facilityRepository.observeFloors(floorLocation.buildingId).collect { values ->
                            _uiState.update { it.copy(floors = values) }
                        }
                    }
                    spacesJob = viewModelScope.launch {
                        facilityRepository.observeSpaces(floorLocation.floorId).collect { spaces ->
                            _uiState.update { it.copy(spaces = spaces) }
                        }
                    }
                    return@launch
                }
                val location = facilityRepository.findLocationByQrCode(qrCode.trim())
                if (location == null) {
                    _uiState.update {
                        it.copy(
                            pendingQrLocation = LocationSelection.IndoorSpace(
                                buildingId = null,
                                floorId = null,
                                spaceId = null,
                                displayName = "Código QR: ${qrCode.trim()}",
                                source = LocationSelectionSource.QR,
                                qrCode = qrCode.trim(),
                            ),
                            pendingQrFloor = null,
                            infoMessage = "Código QR detectado. Puedes usarlo como ubicación parcial o completar los niveles manualmente.",
                            errorMessage = null,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            pendingQrLocation = location,
                            pendingQrFloor = null,
                            infoMessage = "Verifica la ubicación QR y confírmala para continuar",
                        )
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError(exception.message ?: "No se pudo consultar el código QR")
            } finally {
                _uiState.update { it.copy(isLocationLoading = false) }
            }
        }
    }

    fun confirmQrLocation() {
        val location = uiState.value.pendingQrLocation ?: run {
            showError("No hay una ubicación QR pendiente de confirmar")
            return
        }
        _uiState.update {
            it.copy(
                selectedLocation = location,
                pendingQrLocation = null,
                pendingQrFloor = null,
                isLocationConfirmed = true,
                infoMessage = "Ubicación QR confirmada",
                errorMessage = null,
                mapCenterRequestId = it.mapCenterRequestId + 1,
            )
        }
    }

    fun rejectQrLocation() {
        _uiState.update {
            it.copy(
                pendingQrLocation = null,
                pendingQrFloor = null,
                selectedLocation = null,
                isLocationConfirmed = false,
                infoMessage = "Completa la ubicación manualmente",
            )
        }
    }

    fun requestGpsLocation() {
        if (!locationHelper.hasLocationPermission()) {
            showError("Se requiere permiso de ubicación para obtener el GPS")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLocationLoading = true, errorMessage = null) }
            try {
                when (val result = locationHelper.getCurrentCoordinates()) {
                    is LocationHelper.LocationResult.Available -> {
                        val gps = result.location
                        _uiState.update {
                            it.copy(
                                selectedLocation = LocationSelection.GpsReference(
                                    latitude = gps.latitude,
                                    longitude = gps.longitude,
                                    accuracyMeters = gps.accuracyMeters,
                                ),
                                isLocationConfirmed = false,
                                infoMessage = "GPS aproximado obtenido. Confirma o ajusta el punto en el mapa.",
                                mapCenterRequestId = it.mapCenterRequestId + 1,
                            )
                        }
                    }
                    LocationHelper.LocationResult.PermissionRequired ->
                        showError("Se requiere permiso de ubicación para obtener el GPS")
                    LocationHelper.LocationResult.Unavailable ->
                        selectTestLocation()
                    is LocationHelper.LocationResult.Failure ->
                        selectTestLocation(result.cause.message)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                selectTestLocation(exception.message)
            } finally {
                _uiState.update { it.copy(isLocationLoading = false) }
            }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) requestGpsLocation() else showError("Permiso de ubicación denegado")
    }

    fun adjustGpsCoordinates(latitude: Double, longitude: Double) {
        if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
            !longitude.isFinite() || longitude !in -180.0..180.0
        ) {
            showError("Las coordenadas no son válidas")
            return
        }
        val current = uiState.value.selectedLocation as? LocationSelection.GpsReference
        val adjusted = LocationSelection.GpsReference(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = current?.accuracyMeters,
            displayName = "Punto ajustado manualmente en el mapa",
            source = LocationSelectionSource.MANUAL,
        )
        _uiState.update {
            it.copy(
                selectedLocation = adjusted,
                isLocationConfirmed = false,
                infoMessage = "Punto ajustado. Confírmalo para guardar la incidencia.",
                errorMessage = null,
            )
        }
    }

    fun confirmSelectedLocation() {
        val state = uiState.value
        if (state.selectedLocation == null && state.pendingQrFloor != null) {
            useDetectedQrFloor()
            return
        }
        if (state.selectedLocation == null) {
            showError("Selecciona una ubicación antes de confirmarla")
            return
        }
        _uiState.update { it.copy(isLocationConfirmed = true, errorMessage = null) }
    }

    fun onPhotoSelected(uri: Uri?) {
        _uiState.update { it.copy(photoUri = uri, errorMessage = null) }
    }

    fun resetAfterSuccessfulSubmission() {
        floorsJob?.cancel()
        spacesJob?.cancel()
        buildingsJob?.cancel()
        _uiState.update {
            it.copy(
                title = "",
                description = "",
                selectedCategoryId = null,
                buildings = emptyList(),
                floors = emptyList(),
                spaces = emptyList(),
                selectedBuildingId = null,
                selectedFacultyId = null,
                selectedFloorId = null,
                selectedLocation = null,
                pendingQrLocation = null,
                pendingQrFloor = null,
                photoUri = null,
                videoUri = null,
                videoDurationSec = null,
                isLoading = false,
                isLocationLoading = false,
                isLocationConfirmed = false,
                errorMessage = null,
                infoMessage = null,
                createdIncidentId = null,
            )
        }
    }

    fun onVideoSelected(uri: Uri?, durationSec: Int?) {
        _uiState.update {
            it.copy(
                videoUri = uri,
                videoDurationSec = if (uri == null) null else durationSec,
                errorMessage = null,
            )
        }
    }

    fun submitIncident() {
        val state = uiState.value
        val reporter = state.activeUser
        if (reporter == null || !reporter.isActive || reporter.role != UserRole.REPORTER) {
            showError("Inicia sesión con una cuenta activa para reportar")
            return
        }
        val category = state.categories.firstOrNull { it.id == state.selectedCategoryId }
        val location = state.selectedLocation
        if (state.title.isBlank()) {
            showError("El título es obligatorio")
            return
        }
        if (category == null) {
            showError("Selecciona una categoría")
            return
        }
        if (location == null || !state.isLocationConfirmed) {
            showError("Selecciona y confirma la ubicación antes de guardar")
            return
        }
        if (state.photoUri == null) {
            showError("Adjunta una fotografía de evidencia antes de guardar")
            return
        }
        if (state.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                val now = System.currentTimeMillis()
                val incidentId = UUID.randomUUID().toString()
                incidentRepository.createIncident(
                    Incident(
                        id = incidentId,
                        title = state.title.trim(),
                        description = state.description.trim(),
                        categoryId = category.id,
                        categoryName = category.name,
                        location = location,
                        reportedByUserId = reporter.id,
                        createdAtEpochMillis = now,
                        photoLocalUri = state.photoUri.toString(),
                        videoLocalUri = state.videoUri?.toString(),
                        videoDurationSec = state.videoDurationSec,
                    ),
                )
                _uiState.update {
                    it.copy(
                        title = "",
                        description = "",
                        photoUri = null,
                        videoUri = null,
                        videoDurationSec = null,
                        selectedLocation = null,
                        isLocationConfirmed = false,
                        createdIncidentId = incidentId,
                        infoMessage = "Incidencia guardada; se sincronizará cuando haya conexión",
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError(exception.message ?: "No se pudo guardar la incidencia")
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null, createdIncidentId = null) }
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    private fun manualIndoorSelection(state: IncidentFormUiState): LocationSelection.IndoorSpace? {
        val faculty = state.faculties.firstOrNull { it.id == state.selectedFacultyId }
        val building = state.buildings.firstOrNull { it.id == state.selectedBuildingId }
        val floor = state.floors.firstOrNull { it.id == state.selectedFloorId }
        val space = state.spaces.firstOrNull {
            it.id == (state.selectedLocation as? LocationSelection.IndoorSpace)?.spaceId
        }
        val labels = listOfNotNull(faculty?.name, building?.name, floor?.name, space?.name)
        if (labels.isEmpty()) return null
        return LocationSelection.IndoorSpace(
            buildingId = building?.id,
            floorId = floor?.id,
            spaceId = space?.id,
            displayName = labels.joinToString(" · "),
            source = LocationSelectionSource.MANUAL,
            latitude = building?.latitude ?: faculty?.latitude,
            longitude = building?.longitude ?: faculty?.longitude,
            qrCode = space?.qrCode,
        )
    }

    private fun selectTestLocation(reason: String? = null) {
        val detail = reason?.takeIf(String::isNotBlank)?.let { " ($it)" }.orEmpty()
        _uiState.update {
            it.copy(
                selectedLocation = LocationSelection.GpsReference(
                    latitude = TEST_LOCATION_LATITUDE,
                    longitude = TEST_LOCATION_LONGITUDE,
                    displayName = "Ubicación de prueba (no es lectura GPS)",
                    source = LocationSelectionSource.TEST_REFERENCE,
                ),
                isLocationConfirmed = false,
                infoMessage = "No se detectó señal GPS; se muestra ubicación de prueba para ajustar en el mapa$detail.",
                errorMessage = null,
                mapCenterRequestId = it.mapCenterRequestId + 1,
            )
        }
    }

    private inline fun updateForm(crossinline update: IncidentFormUiState.() -> IncidentFormUiState) {
        _uiState.update { it.update() }
    }

    private companion object {
        const val TEST_LOCATION_LATITUDE = 19.4326
        const val TEST_LOCATION_LONGITUDE = -99.1332
    }
}
