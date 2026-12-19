package com.example.ordinarioalansalinas.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ordinarioalansalinas.core.location.LocationHelper
import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.Space
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import com.example.ordinarioalansalinas.domain.repository.FacilityRepository
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val activeUser: User? = null,
    val buildings: List<Building> = emptyList(),
    val faculties: List<Faculty> = emptyList(),
    val floors: List<Floor> = emptyList(),
    val spaces: List<Space> = emptyList(),
    val exteriorZones: List<ExteriorZone> = emptyList(),
    val categories: List<IncidentCategory> = emptyList(),
    val coordinators: List<User> = emptyList(),
    val selectedBuildingId: String? = null,
    val selectedFacultyId: String? = null,
    val selectedFloorId: String? = null,
    val isLoading: Boolean = false,
    val isLocationLoading: Boolean = false,
    val currentCoordinates: LocationHelper.LocationReference? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
) {
    val canManageCatalog: Boolean
        get() = activeUser?.hasCatalogManagementAccess == true
}

class CatalogViewModel(
    private val facilityRepository: FacilityRepository,
    private val authRepository: AuthRepository,
    private val locationHelper: LocationHelper,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()
    private var floorsJob: Job? = null
    private var spacesJob: Job? = null
    private var buildingsJob: Job? = null
    private var allFaculties: List<Faculty> = emptyList()

    init {
        viewModelScope.launch {
            authRepository.activeUser.collect { user ->
                _uiState.update { it.copy(activeUser = user) }
                refreshFacultyScope()
            }
        }
        viewModelScope.launch {
            authRepository.observeUsers().collect { users ->
                _uiState.update {
                    it.copy(
                        coordinators = users.filter { user ->
                            user.isActive && user.role == UserRole.COORDINATOR
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            facilityRepository.observeFaculties().collect { faculties ->
                allFaculties = faculties
                refreshFacultyScope()
            }
        }
        viewModelScope.launch {
            facilityRepository.observeExteriorZones().collect { zones ->
                _uiState.update { it.copy(exteriorZones = zones) }
            }
        }
        viewModelScope.launch {
            facilityRepository.observeCategories().collect { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
    }

    fun selectFaculty(facultyId: String?) {
        if (facultyId != null && uiState.value.faculties.none { it.id == facultyId }) {
            _uiState.update {
                it.copy(errorMessage = "Solo puedes administrar las facultades asignadas a tu cuenta")
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedFacultyId = facultyId,
                selectedBuildingId = null,
                selectedFloorId = null,
                buildings = emptyList(),
                floors = emptyList(),
                spaces = emptyList(),
            )
        }
        buildingsJob?.cancel()
        floorsJob?.cancel()
        spacesJob?.cancel()
        if (facultyId == null) return
        buildingsJob = viewModelScope.launch {
            facilityRepository.observeBuildingsByFaculty(facultyId).collect { buildings ->
                val selected = uiState.value.selectedBuildingId
                    ?.takeIf { id -> buildings.any { it.id == id } }
                    ?: buildings.firstOrNull()?.id
                _uiState.update { it.copy(buildings = buildings) }
                if (selected != uiState.value.selectedBuildingId) selectBuilding(selected)
            }
        }
    }

    fun selectBuilding(buildingId: String?) {
        if (buildingId != null &&
            (uiState.value.selectedFacultyId == null ||
                uiState.value.buildings.none { it.id == buildingId })
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y un edificio válido") }
            return
        }
        _uiState.update {
            it.copy(selectedBuildingId = buildingId, selectedFloorId = null, floors = emptyList(), spaces = emptyList())
        }
        floorsJob?.cancel()
        spacesJob?.cancel()
        if (buildingId == null) return

        floorsJob = viewModelScope.launch {
            facilityRepository.observeFloors(buildingId).collect { floors ->
                val selection = uiState.value.selectedFloorId
                    ?.takeIf { id -> floors.any { it.id == id } }
                    ?: floors.firstOrNull()?.id
                _uiState.update { it.copy(floors = floors) }
                if (selection != uiState.value.selectedFloorId) selectFloor(selection)
            }
        }
    }

    fun selectFloor(floorId: String?) {
        if (floorId != null &&
            (uiState.value.selectedFacultyId == null ||
                uiState.value.floors.none { it.id == floorId })
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y una planta válida") }
            return
        }
        _uiState.update { it.copy(selectedFloorId = floorId, spaces = emptyList()) }
        spacesJob?.cancel()
        if (floorId == null) return

        spacesJob = viewModelScope.launch {
            facilityRepository.observeSpaces(floorId).collect { spaces ->
                _uiState.update { it.copy(spaces = spaces) }
            }
        }
    }

    fun saveBuilding(building: Building) {
        val state = uiState.value
        val user = state.activeUser
        if (state.selectedFacultyId == null || state.selectedFacultyId != building.facultyId) {
            _uiState.update {
                it.copy(errorMessage = "Selecciona la facultad a la que pertenece el edificio")
            }
            return
        }
        if (user?.role == UserRole.COORDINATOR) {
            val assignedFacultyIds = state.faculties
                .filter { it.coordinatorUserId == user.id }
                .map { it.id }
            if (assignedFacultyIds.isEmpty()) {
                _uiState.update {
                    it.copy(errorMessage = "Tu cuenta no tiene una facultad asignada; no puedes crear edificios")
                }
                return
            }
            if (building.facultyId !in assignedFacultyIds) {
                _uiState.update {
                    it.copy(errorMessage = "Solo puedes crear edificios dentro de tu facultad asignada")
                }
                return
            }
        }
        if (user == null) {
            _uiState.update { it.copy(errorMessage = "Inicia sesión para administrar edificios") }
            return
        }
        performCatalogAction("Edificio guardado") {
            facilityRepository.saveBuilding(building, user)
        }
    }

    fun saveFaculty(faculty: Faculty) = performSuperadminCatalogAction("Facultad guardada") {
        facilityRepository.saveFaculty(faculty)
    }

    fun assignFacultyCoordinator(facultyId: String, coordinatorUserId: String?) {
        val faculty = uiState.value.faculties.firstOrNull { it.id == facultyId } ?: run {
            _uiState.update { it.copy(errorMessage = "La facultad seleccionada ya no está disponible") }
            return
        }
        if (coordinatorUserId != null &&
            uiState.value.coordinators.none { it.id == coordinatorUserId }
        ) {
            _uiState.update { it.copy(errorMessage = "El coordinador seleccionado no está disponible") }
            return
        }
        saveFaculty(faculty.copy(coordinatorUserId = coordinatorUserId))
    }

    fun saveFloor(floor: Floor) {
        if (uiState.value.selectedFacultyId == null ||
            uiState.value.buildings.none { it.id == floor.buildingId }
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y un edificio antes de administrar plantas") }
            return
        }
        performCatalogAction("Planta guardada") {
            facilityRepository.saveFloor(floor)
        }
    }

    fun saveSpace(space: Space) {
        if (uiState.value.selectedFacultyId == null ||
            uiState.value.floors.none { it.id == space.floorId }
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y una planta antes de administrar espacios") }
            return
        }
        performCatalogAction("Espacio guardado") {
            val qrCode = space.qrCode?.takeIf { it.isNotBlank() }
                ?: generateUniqueQrCode(spaceQrPrefix(space), space.id)
            facilityRepository.saveSpace(space.copy(qrCode = qrCode))
        }
    }

    fun assignSpaceCoordinator(spaceId: String, coordinatorUserId: String?) {
        val space = uiState.value.spaces.firstOrNull { it.id == spaceId } ?: run {
            _uiState.update { it.copy(errorMessage = "El espacio seleccionado ya no está disponible") }
            return
        }
        if (coordinatorUserId != null &&
            uiState.value.coordinators.none { it.id == coordinatorUserId }
        ) {
            _uiState.update { it.copy(errorMessage = "El coordinador seleccionado no está disponible") }
            return
        }
        saveSpace(space.copy(coordinatorUserId = coordinatorUserId))
    }

    fun saveExteriorZone(zone: ExteriorZone) = performCatalogAction("Zona exterior guardada") {
        val qrCode = zone.qrCode?.takeIf { it.isNotBlank() }
            ?: generateUniqueQrCode("ORD-EXT-${qrSegment(zone.name)}", zone.id)
        val user = uiState.value.activeUser
            ?: error("Inicia sesión para administrar zonas exteriores")
        if (user.role == UserRole.COORDINATOR &&
            uiState.value.faculties.none { it.coordinatorUserId == user.id }
        ) {
            val existingZone = uiState.value.exteriorZones.any { it.id == zone.id }
            if (existingZone) {
                error("Necesitas tener una facultad asignada para editar zonas exteriores")
            }
        }
        facilityRepository.saveExteriorZone(zone.copy(qrCode = qrCode), user)
    }

    fun requestCurrentLocation() {
        if (!requireCatalogPermission()) return
        if (!locationHelper.hasLocationPermission()) {
            _uiState.update { it.copy(errorMessage = "Se requiere permiso de ubicación para obtener el GPS") }
            return
        }
        if (uiState.value.isLocationLoading) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLocationLoading = true,
                    currentCoordinates = null,
                    errorMessage = null,
                    infoMessage = null,
                )
            }
            try {
                when (val result = locationHelper.getCurrentCoordinates()) {
                    is LocationHelper.LocationResult.Available -> {
                        _uiState.update {
                            it.copy(
                                currentCoordinates = result.location,
                                infoMessage = "Ubicación actual obtenida",
                            )
                        }
                    }
                    LocationHelper.LocationResult.PermissionRequired ->
                        _uiState.update { it.copy(errorMessage = "Se requiere permiso de ubicación para obtener el GPS") }
                    LocationHelper.LocationResult.Unavailable ->
                        _uiState.update { it.copy(errorMessage = "No se pudo obtener una ubicación actual") }
                    is LocationHelper.LocationResult.Failure ->
                        _uiState.update {
                            it.copy(errorMessage = result.cause.message ?: "No se pudo obtener una ubicación actual")
                        }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "No se pudo obtener una ubicación actual")
                }
            } finally {
                _uiState.update { it.copy(isLocationLoading = false) }
            }
        }
    }

    fun saveCategory(category: IncidentCategory) = performCatalogAction("Categoría guardada") {
        facilityRepository.saveCategory(category)
    }

    fun deleteBuilding(buildingId: String) {
        if (uiState.value.selectedFacultyId == null ||
            uiState.value.buildings.none { it.id == buildingId }
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y un edificio válido") }
            return
        }
        performCatalogAction("Edificio desactivado") {
            facilityRepository.deleteBuilding(buildingId)
        }
    }

    fun deleteFaculty(facultyId: String) = performSuperadminCatalogAction("Facultad y su contenido desactivados") {
        facilityRepository.deleteFaculty(facultyId)
    }

    fun deleteFloor(floorId: String) {
        if (uiState.value.selectedFacultyId == null ||
            uiState.value.floors.none { it.id == floorId }
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y una planta válida") }
            return
        }
        performCatalogAction("Planta desactivada") {
            facilityRepository.deleteFloor(floorId)
        }
    }

    fun deleteSpace(spaceId: String) {
        if (uiState.value.selectedFacultyId == null ||
            uiState.value.spaces.none { it.id == spaceId }
        ) {
            _uiState.update { it.copy(errorMessage = "Selecciona una facultad y un espacio válido") }
            return
        }
        performCatalogAction("Espacio desactivado") {
            facilityRepository.deleteSpace(spaceId)
        }
    }

    fun deleteExteriorZone(zoneId: String) = performCatalogAction("Zona exterior desactivada") {
        facilityRepository.deleteExteriorZone(zoneId)
    }

    fun deleteCategory(categoryId: String) = performCatalogAction("Categoría desactivada") {
        facilityRepository.deleteCategory(categoryId)
    }

    fun synchronize() = performCatalogAction("Sincronización completada") {
        facilityRepository.synchronizePendingChanges()
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun performCatalogAction(
        successMessage: String,
        action: suspend () -> Unit,
    ) {
        if (!requireCatalogPermission()) return
        if (uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                action()
                _uiState.update { it.copy(infoMessage = successMessage) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "No se pudo actualizar el catálogo")
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun performSuperadminCatalogAction(
        successMessage: String,
        action: suspend () -> Unit,
    ) {
        if (uiState.value.activeUser?.let { it.isActive && it.role == UserRole.SUPERADMIN } != true) {
            _uiState.update { it.copy(errorMessage = "La administración de facultades es exclusiva del superadministrador") }
            return
        }
        if (uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                action()
                _uiState.update { it.copy(infoMessage = successMessage) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "No se pudo actualizar la facultad")
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun spaceQrPrefix(space: Space): String {
        val state = uiState.value
        val floor = state.floors.firstOrNull { it.id == space.floorId }
        val building = state.buildings.firstOrNull { it.id == floor?.buildingId }
        val buildingPart = qrSegment(building?.code ?: building?.name.orEmpty())
        val floorPart = qrSegment(floor?.level?.toString() ?: floor?.name.orEmpty())
        return "ORD-$buildingPart-$floorPart-${qrSegment(space.name)}"
    }

    private suspend fun generateUniqueQrCode(prefix: String, id: String): String {
        val suffix = id.filter(Char::isLetterOrDigit).takeLast(12)
            .ifBlank { "000000000000" }
            .uppercase(Locale.ROOT)
        var candidate = "$prefix-$suffix"
        var collisionIndex = 2
        while (facilityRepository.isQrCodeInUse(candidate)) {
            candidate = "$prefix-$suffix-$collisionIndex"
            collisionIndex += 1
        }
        return candidate
    }

    private fun qrSegment(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .uppercase(Locale.ROOT)
            .replace("[^A-Z0-9]+".toRegex(), "-")
            .trim('-')
            .take(16)
            .trimEnd('-')
            .ifBlank { "X" }

    private fun requireCatalogPermission(): Boolean {
        val user = uiState.value.activeUser
        val allowed = user?.isActive == true &&
            (user.role == UserRole.SUPERADMIN ||
                user.role == UserRole.COORDINATOR && user.canManageCatalog)
        if (!allowed) {
            _uiState.update {
                it.copy(errorMessage = "No tienes permiso para administrar el catálogo")
            }
        }
        return allowed
    }

    private fun refreshFacultyScope() {
        val state = uiState.value
        val user = state.activeUser
        val visibleFaculties = if (user?.role == UserRole.COORDINATOR) {
            allFaculties.filter { it.coordinatorUserId == user.id }
        } else {
            allFaculties
        }
        _uiState.update { it.copy(faculties = visibleFaculties) }
        val selection = state.selectedFacultyId
            ?.takeIf { id -> visibleFaculties.any { it.id == id } }
            ?: visibleFaculties.firstOrNull()?.id
        if (selection != state.selectedFacultyId) selectFaculty(selection)
    }

}
