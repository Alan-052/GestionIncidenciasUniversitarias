package com.example.ordinarioalansalinas.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.People
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.domain.model.Building
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.Floor
import com.example.ordinarioalansalinas.domain.model.Faculty
import com.example.ordinarioalansalinas.domain.model.IncidentCategory
import com.example.ordinarioalansalinas.domain.model.Space
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.ui.components.LocationMapDialog
import com.example.ordinarioalansalinas.ui.components.QrCodeDialog
import com.example.ordinarioalansalinas.ui.viewmodel.AuthViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.CatalogViewModel
import java.util.Locale
import java.util.UUID

private data class CatalogConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val action: () -> Unit,
)

private val floorLevelOptions = buildList {
    add("" to "Sin nivel")
    add("0" to "Planta baja")
    (-3 downTo -1).forEach { add(it.toString() to "Sótano ${-it}") }
    (1..10).forEach { add(it.toString() to "Planta $it") }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CatalogAdminScreen(
    catalogViewModel: CatalogViewModel,
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
) {
    val catalog by catalogViewModel.uiState.collectAsStateWithLifecycle()
    val auth by authViewModel.uiState.collectAsStateWithLifecycle()
    var buildingCode by remember { mutableStateOf("") }
    var buildingName by remember { mutableStateOf("") }
    var editingBuilding by remember { mutableStateOf<Building?>(null) }
    var facultyCode by remember { mutableStateOf("") }
    var facultyName by remember { mutableStateOf("") }
    var facultyDescription by remember { mutableStateOf("") }
    var floorName by remember { mutableStateOf("") }
    var floorLevel by remember { mutableStateOf<Int?>(null) }
    var spaceName by remember { mutableStateOf("") }
    var spaceType by remember { mutableStateOf("") }
    var spaceQr by remember { mutableStateOf("") }
    var zoneName by remember { mutableStateOf("") }
    var zoneLatitude by remember { mutableStateOf("") }
    var zoneLongitude by remember { mutableStateOf("") }
    var editingZone by remember { mutableStateOf<ExteriorZone?>(null) }
    var qrLocation by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingConfirmation by remember { mutableStateOf<CatalogConfirmation?>(null) }
    var showZoneMapDialog by remember { mutableStateOf(false) }
    var categoryName by remember { mutableStateOf("") }
    var categoryDescription by remember { mutableStateOf("") }
    var selectedSection by rememberSaveable {
        mutableStateOf(if (auth.activeUser?.role == UserRole.SUPERADMIN) "Facultades" else "Edificios")
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        catalogViewModel.requestCurrentLocation()
    }

    LaunchedEffect(catalog.currentCoordinates) {
        catalog.currentCoordinates?.let { location ->
            zoneLatitude = String.format(Locale.US, "%.6f", location.latitude)
            zoneLongitude = String.format(Locale.US, "%.6f", location.longitude)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Administrar catálogo") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Volver") } },
                actions = {
                    IconButton(
                        onClick = {
                            if (catalog.canManageCatalog) catalogViewModel.synchronize()
                            authViewModel.synchronize()
                        },
                        enabled = !catalog.isLoading && !auth.isLoading,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sincronizar",
                        )
                    }
                },
            )
        },
        bottomBar = {
            val sections = buildList {
                if (auth.activeUser?.role == UserRole.SUPERADMIN) add("Facultades")
                add("Edificios")
                add("Plantas/Espacios")
                add("Zonas/Cat.")
                if (auth.activeUser?.canManageUsers == true) add("Usuarios")
            }
            NavigationBar {
                sections.forEach { section ->
                    val icon = when (section) {
                        "Facultades" -> Icons.Rounded.School
                        "Edificios" -> Icons.Rounded.Business
                        "Plantas/Espacios" -> Icons.Rounded.MeetingRoom
                        "Zonas/Cat." -> Icons.Rounded.Category
                        else -> Icons.Rounded.People
                    }
                    NavigationBarItem(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        icon = { Icon(icon, contentDescription = section) },
                        label = { Text(section) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                when {
                    catalog.canManageCatalog ->
                        "Administración local; los cambios se sincronizan con Firestore."
                    auth.activeUser?.canManageUsers == true ->
                        "Puedes crear cuentas de trabajador; el resto del catálogo no está delegado."
                    else -> "Tu cuenta no tiene permisos de administración del catálogo."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            catalog.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            catalog.infoMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            if (selectedSection == "Facultades" && auth.activeUser?.role == UserRole.SUPERADMIN) {
                SectionCard("Facultades / Centros universitarios") {
                    OutlinedTextField(
                        facultyCode,
                        { facultyCode = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("Código") },
                    )
                    OutlinedTextField(
                        facultyName,
                        { facultyName = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("Nombre") },
                    )
                    OutlinedTextField(
                        facultyDescription,
                        { facultyDescription = it },
                        Modifier.fillMaxWidth(),
                        label = { Text("Descripción (opcional)") },
                    )
                    Button(
                        onClick = {
                            catalogViewModel.saveFaculty(
                                Faculty(
                                    id = UUID.randomUUID().toString(),
                                    code = facultyCode.trim(),
                                    name = facultyName.trim(),
                                    description = facultyDescription.trim().ifBlank { null },
                                ),
                            )
                            facultyCode = ""
                            facultyName = ""
                            facultyDescription = ""
                        },
                        enabled = auth.activeUser?.role == UserRole.SUPERADMIN &&
                            facultyCode.isNotBlank() && facultyName.isNotBlank() && !catalog.isLoading,
                    ) { Text("Agregar facultad") }
                    catalog.faculties.forEach { faculty ->
                        var expanded by remember(faculty.id) { mutableStateOf(false) }
                        Card(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                            Column(
                                Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("${faculty.code} · ${faculty.name}")
                                if (expanded) {
                                    faculty.description?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (faculty.latitude != null && faculty.longitude != null) {
                                        Text("${faculty.latitude}, ${faculty.longitude}")
                                    }
                                    CoordinatorPicker(
                                        selectedName = catalog.coordinators
                                            .firstOrNull { it.id == faculty.coordinatorUserId }?.name,
                                        coordinators = catalog.coordinators,
                                        enabled = catalog.canManageCatalog && !catalog.isLoading,
                                        onSelected = { coordinatorId ->
                                            pendingConfirmation = CatalogConfirmation(
                                                title = "Confirmar edición",
                                                message = "¿Estás seguro de editar este elemento?",
                                                confirmLabel = "Confirmar",
                                                action = {
                                                    catalogViewModel.assignFacultyCoordinator(faculty.id, coordinatorId)
                                                },
                                            )
                                        },
                                    )
                                    TextButton(
                                        onClick = {
                                            pendingConfirmation = CatalogConfirmation(
                                                title = "Eliminar facultad",
                                                message = "¿Eliminar esta facultad y todo su catálogo? Esta acción también elimina los registros de Firestore.",
                                                confirmLabel = "Eliminar",
                                                action = { catalogViewModel.deleteFaculty(faculty.id) },
                                            )
                                        },
                                        enabled = !catalog.isLoading,
                                    ) { Text("Eliminar facultad y catálogo") }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedSection == "Edificios") SectionCard("Edificios por facultad") {
                if (auth.activeUser?.role == UserRole.COORDINATOR && catalog.faculties.isEmpty()) {
                    Text(
                        "Tu cuenta no tiene una facultad asignada; no puedes crear edificios.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                EntityPicker(
                    label = "Facultad / Centro",
                    selected = catalog.faculties.firstOrNull { it.id == catalog.selectedFacultyId }?.name,
                    items = catalog.faculties.map { it.id to "${it.code} · ${it.name}" },
                    onSelect = catalogViewModel::selectFaculty,
                )
                OutlinedTextField(buildingCode, { buildingCode = it }, Modifier.fillMaxWidth(), label = { Text("Código") })
                OutlinedTextField(buildingName, { buildingName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") })
                Button(
                    onClick = {
                        val currentBuilding = editingBuilding
                        val facultyId = catalog.selectedFacultyId ?: return@Button
                        if (buildingCode.isBlank() || buildingName.isBlank()) return@Button
                        val action = {
                            catalogViewModel.saveBuilding(
                                currentBuilding?.copy(
                                    code = buildingCode.trim(),
                                    name = buildingName.trim(),
                                ) ?: Building(
                                    id = UUID.randomUUID().toString(),
                                    facultyId = facultyId,
                                    code = buildingCode.trim(),
                                    name = buildingName.trim(),
                                ),
                            )
                            buildingCode = ""
                            buildingName = ""
                            editingBuilding = null
                        }
                        if (currentBuilding != null) {
                            pendingConfirmation = CatalogConfirmation(
                                title = "Confirmar edición",
                                message = "¿Estás seguro de editar este elemento?",
                                confirmLabel = "Confirmar",
                                action = action,
                            )
                        } else {
                            action()
                        }
                    },
                    enabled = catalog.canManageCatalog && catalog.selectedFacultyId != null &&
                        buildingCode.isNotBlank() && buildingName.isNotBlank() && !catalog.isLoading &&
                        (auth.activeUser?.role != UserRole.COORDINATOR || catalog.faculties.any {
                            it.id == catalog.selectedFacultyId && it.coordinatorUserId == auth.activeUser?.id
                        }),
                ) { Text(if (editingBuilding == null) "Agregar edificio" else "Guardar edificio") }
                if (editingBuilding != null) {
                    TextButton(
                        onClick = {
                            editingBuilding = null
                            buildingCode = ""
                            buildingName = ""
                        },
                    ) { Text("Cancelar edición") }
                }
                catalog.buildings.forEach { building ->
                    var expanded by remember(building.id) { mutableStateOf(false) }
                    Card(
                        Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${building.code} · ${building.name}")
                            if (expanded) {
                                building.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                if (building.latitude != null && building.longitude != null) {
                                    Text("${building.latitude}, ${building.longitude}")
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextButton(
                                        onClick = { qrLocation = building.name to building.code },
                                        enabled = building.code.isNotBlank(),
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Ver QR") }
                                    TextButton(
                                        onClick = {
                                            editingBuilding = building
                                            buildingCode = building.code
                                            buildingName = building.name
                                        },
                                        enabled = catalog.canManageCatalog && !catalog.isLoading,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Editar") }
                                }
                                TextButton(
                                    onClick = { catalogViewModel.deleteBuilding(building.id) },
                                    enabled = catalog.canManageCatalog && !catalog.isLoading,
                                ) { Text("Desactivar") }
                            }
                        }
                    }
                }
            }

            if (selectedSection == "Plantas/Espacios") SectionCard("Plantas y espacios") {
                EntityPicker(
                    label = "Facultad / Centro",
                    selected = catalog.faculties.firstOrNull { it.id == catalog.selectedFacultyId }?.name,
                    items = catalog.faculties.map { it.id to "${it.code} · ${it.name}" },
                    onSelect = catalogViewModel::selectFaculty,
                )
                if (catalog.selectedFacultyId == null) {
                    Text(
                        "Selecciona una facultad antes de administrar edificios, plantas o espacios.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                EntityPicker(
                    label = "Edificio",
                    selected = catalog.buildings.firstOrNull { it.id == catalog.selectedBuildingId }?.name,
                    items = catalog.buildings.map { it.id to it.name },
                    onSelect = catalogViewModel::selectBuilding,
                )
                OutlinedTextField(floorName, { floorName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre de planta") })
                EntityPicker(
                    label = "Nivel de planta",
                    selected = floorLevelOptions.firstOrNull { it.first == floorLevel?.toString() }?.second,
                    items = floorLevelOptions,
                    onSelect = { floorLevel = it.toIntOrNull() },
                )
                Button(
                    onClick = {
                        val buildingId = catalog.selectedBuildingId ?: return@Button
                        catalogViewModel.saveFloor(
                            Floor(
                                id = UUID.randomUUID().toString(),
                                buildingId = buildingId,
                                name = floorName.trim(),
                                level = floorLevel,
                            ),
                        )
                        floorName = ""
                        floorLevel = null
                    },
                    enabled = catalog.canManageCatalog && catalog.selectedBuildingId != null && floorName.isNotBlank(),
                ) { Text("Agregar planta") }
                catalog.floors.forEach { floor ->
                    var expanded by remember(floor.id) { mutableStateOf(false) }
                    Card(
                        Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(floor.name)
                            if (expanded) {
                                Text("Nivel: ${floor.level ?: "Sin nivel"}", style = MaterialTheme.typography.bodySmall)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextButton(
                                    onClick = { qrLocation = floor.name to "ORD-FLOOR:${floor.id}" },
                                    enabled = catalog.canManageCatalog,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Ver QR") }
                                TextButton(
                                    onClick = { catalogViewModel.deleteFloor(floor.id) },
                                    enabled = catalog.canManageCatalog && !catalog.isLoading,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Desactivar planta") }
                            }
                            }
                        }
                    }
                }

                EntityPicker(
                    label = "Planta",
                    selected = catalog.floors.firstOrNull { it.id == catalog.selectedFloorId }?.name,
                    items = catalog.floors.map { it.id to it.name },
                    onSelect = catalogViewModel::selectFloor,
                )
                OutlinedTextField(spaceName, { spaceName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre de espacio") })
                EntityPicker(
                    label = "Tipo de espacio",
                    selected = spaceType.takeIf(String::isNotBlank),
                    items = listOf(
                        "Salón",
                        "Laboratorio",
                        "Oficina",
                        "Baño",
                        "Gimnasio",
                        "Área común",
                        "Otro",
                    ).map { it to it },
                    onSelect = { spaceType = it },
                )
                OutlinedTextField(
                    spaceQr,
                    { spaceQr = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Código QR (vacío = generar)") },
                )
                Button(
                    onClick = {
                        val floorId = catalog.selectedFloorId ?: return@Button
                        catalogViewModel.saveSpace(
                            Space(
                                id = UUID.randomUUID().toString(),
                                floorId = floorId,
                                name = spaceName.trim(),
                                type = spaceType.trim(),
                                qrCode = spaceQr.trim(),
                            ),
                        )
                        spaceName = ""
                        spaceType = ""
                        spaceQr = ""
                    },
                    enabled = catalog.canManageCatalog && catalog.selectedFloorId != null &&
                        spaceName.isNotBlank() && spaceType.isNotBlank(),
                ) { Text("Agregar espacio con QR") }
                catalog.spaces.forEach { space ->
                    var expanded by remember(space.id) { mutableStateOf(false) }
                    Card(
                        Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${space.name} · ${space.type}")
                            if (expanded) {
                                Text("QR: ${space.qrCode.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                                val assignedCoordinator = auth.users
                                    .firstOrNull { it.id == space.coordinatorUserId }
                                val assignedCoordinatorName = when {
                                    assignedCoordinator == null && space.coordinatorUserId == null -> null
                                    assignedCoordinator == null -> "Cuenta no disponible"
                                    !assignedCoordinator.isActive -> "${assignedCoordinator.name} (inactivo)"
                                    assignedCoordinator.role != UserRole.COORDINATOR ->
                                        "${assignedCoordinator.name} (no es coordinador)"
                                    else -> assignedCoordinator.name
                                }
                                CoordinatorPicker(
                                    selectedName = assignedCoordinatorName,
                                    coordinators = catalog.coordinators,
                                    enabled = catalog.canManageCatalog && !catalog.isLoading,
                                    onSelected = { coordinatorId ->
                                        pendingConfirmation = CatalogConfirmation(
                                            title = "Confirmar edición",
                                            message = "¿Estás seguro de editar este elemento?",
                                            confirmLabel = "Confirmar",
                                            action = {
                                                catalogViewModel.assignSpaceCoordinator(space.id, coordinatorId)
                                            },
                                        )
                                    },
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = { qrLocation = space.name to space.qrCode.orEmpty() },
                                        enabled = !space.qrCode.isNullOrBlank(),
                                    ) { Text("Ver QR") }
                                    TextButton(
                                        onClick = { catalogViewModel.deleteSpace(space.id) },
                                        enabled = catalog.canManageCatalog,
                                    ) { Text("Desactivar") }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedSection == "Zonas/Cat.") SectionCard("Zonas exteriores") {
                if (auth.activeUser?.role == UserRole.COORDINATOR && catalog.faculties.isEmpty()) {
                    Text(
                        "No tienes una facultad asignada; puedes consultar las zonas, pero no editarlas.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(zoneName, { zoneName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") })
                OutlinedTextField(zoneLatitude, { zoneLatitude = it }, Modifier.fillMaxWidth(), label = { Text("Latitud") })
                OutlinedTextField(zoneLongitude, { zoneLongitude = it }, Modifier.fillMaxWidth(), label = { Text("Longitud") })
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                        enabled = catalog.canManageCatalog && !catalog.isLocationLoading,
                    ) {
                        Text(if (catalog.isLocationLoading) "Buscando GPS…" else "Usar ubicación actual")
                    }
                    OutlinedButton(
                        onClick = { showZoneMapDialog = true },
                        modifier = Modifier.weight(1f),
                        enabled = catalog.canManageCatalog,
                    ) {
                        Text("Elegir en mapa")
                    }
                }
                val parsedLatitude = zoneLatitude.toDoubleOrNull()
                val parsedLongitude = zoneLongitude.toDoubleOrNull()
                val validCoordinates = parsedLatitude?.let { it.isFinite() && it in -90.0..90.0 } == true &&
                    parsedLongitude?.let { it.isFinite() && it in -180.0..180.0 } == true
                Button(
                    onClick = {
                        val latitude = parsedLatitude ?: return@Button
                        val longitude = parsedLongitude ?: return@Button
                        val zoneBeingEdited = editingZone
                        val action = {
                            catalogViewModel.saveExteriorZone(
                                ExteriorZone(
                                    id = zoneBeingEdited?.id ?: UUID.randomUUID().toString(),
                                    name = zoneName.trim(),
                                    latitude = latitude,
                                    longitude = longitude,
                                    qrCode = zoneBeingEdited?.qrCode.orEmpty(),
                                    description = zoneBeingEdited?.description,
                                ),
                            )
                            zoneName = ""
                            zoneLatitude = ""
                            zoneLongitude = ""
                            editingZone = null
                        }
                        if (zoneBeingEdited != null) {
                            pendingConfirmation = CatalogConfirmation(
                                title = "Confirmar edición",
                                message = "¿Estás seguro de editar este elemento?",
                                confirmLabel = "Confirmar",
                                action = action,
                            )
                        } else {
                            action()
                        }
                    },
                    enabled = catalog.canManageCatalog && !catalog.isLoading &&
                        zoneName.isNotBlank() && validCoordinates,
                ) { Text(if (editingZone == null) "Agregar zona exterior" else "Guardar cambios") }
                if (editingZone != null) {
                    TextButton(
                        onClick = {
                            editingZone = null
                            zoneName = ""
                            zoneLatitude = ""
                            zoneLongitude = ""
                        },
                    ) {
                        Text("Cancelar edición")
                    }
                }
                catalog.exteriorZones.forEach { zone ->
                    var expanded by remember(zone.id) { mutableStateOf(false) }
                    Card(
                        Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(zone.name)
                            if (expanded) {
                                zone.description?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("${zone.latitude}, ${zone.longitude}", style = MaterialTheme.typography.bodySmall)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextButton(
                                        onClick = { qrLocation = zone.name to zone.qrCode.orEmpty() },
                                        enabled = !zone.qrCode.isNullOrBlank(),
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Ver QR") }
                                    TextButton(
                                        onClick = {
                                            editingZone = zone
                                            zoneName = zone.name
                                            zoneLatitude = zone.latitude.toString()
                                            zoneLongitude = zone.longitude.toString()
                                        },
                                        enabled = catalog.canManageCatalog && !catalog.isLoading &&
                                            (auth.activeUser?.role != UserRole.COORDINATOR ||
                                                catalog.faculties.any {
                                                    it.coordinatorUserId == auth.activeUser?.id
                                                }),
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Editar") }
                                }
                                TextButton(
                                    onClick = { catalogViewModel.deleteExteriorZone(zone.id) },
                                    enabled = catalog.canManageCatalog && !catalog.isLoading,
                                ) { Text("Desactivar") }
                            }
                        }
                    }
                }
            }

            if (selectedSection == "Zonas/Cat.") SectionCard("Categorías") {
                OutlinedTextField(categoryName, { categoryName = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") })
                OutlinedTextField(
                    categoryDescription,
                    { categoryDescription = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Descripción") },
                )
                Button(
                    onClick = {
                        catalogViewModel.saveCategory(
                            IncidentCategory(
                                id = UUID.randomUUID().toString(),
                                name = categoryName.trim(),
                                description = categoryDescription.trim().ifBlank { null },
                            ),
                        )
                        categoryName = ""
                        categoryDescription = ""
                    },
                    enabled = catalog.canManageCatalog && categoryName.isNotBlank(),
                ) { Text("Agregar categoría") }
                catalog.categories.forEach { category ->
                    var expanded by remember(category.id) { mutableStateOf(false) }
                    Card(
                        Modifier.fillMaxWidth().clickable { expanded = !expanded },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(category.name)
                            if (expanded) {
                                category.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                TextButton(
                                    onClick = { catalogViewModel.deleteCategory(category.id) },
                                    enabled = catalog.canManageCatalog,
                                ) { Text("Desactivar") }
                            }
                        }
                    }
                }
            }

            if (selectedSection == "Usuarios" && auth.activeUser?.canManageUsers == true) {
                SectionCard("Crear cuenta y delegar catálogo") {
                    OutlinedTextField(
                        auth.name,
                        authViewModel::onNameChanged,
                        Modifier.fillMaxWidth(),
                        label = { Text("Nombre") },
                    )
                    OutlinedTextField(
                        auth.email,
                        authViewModel::onEmailChanged,
                        Modifier.fillMaxWidth(),
                        label = { Text("Correo") },
                        supportingText = { Text("Usa una dirección institucional @uamex.mx") },
                    )
                    OutlinedTextField(
                        auth.password,
                        authViewModel::onPasswordChanged,
                        Modifier.fillMaxWidth(),
                        label = { Text("Contraseña inicial") },
                    )
                    if (auth.activeUser?.role == UserRole.SUPERADMIN) {
                        RolePicker(auth.selectedRole, authViewModel::onRoleSelected)
                    } else {
                        Text("Rol asignado: Trabajador")
                    }
                    if (auth.activeUser?.role == UserRole.SUPERADMIN &&
                        auth.selectedRole == UserRole.COORDINATOR
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Puede administrar catálogo")
                            Switch(
                                checked = auth.delegateCatalogManagement,
                                onCheckedChange = authViewModel::onCatalogDelegationChanged,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Puede crear cuentas de trabajador")
                            Switch(
                                checked = auth.delegateWorkerCreation,
                                onCheckedChange = authViewModel::onWorkerCreationDelegationChanged,
                            )
                        }
                    }
                    Button(onClick = authViewModel::createAccount, enabled = !auth.isLoading) {
                        Text("Crear usuario")
                    }
                    if (auth.activeUser?.role == UserRole.SUPERADMIN) {
                        auth.users.forEach { user ->
                            UserRoleRow(
                                name = user.name,
                                email = user.email,
                                role = user.role,
                                canManageCatalog = user.canManageCatalog,
                                canCreateWorkers = user.canCreateWorkers,
                                isActive = user.isActive,
                                onRoleSelected = { authViewModel.updateUserRole(user.id, it) },
                                onDelegationChanged = { authViewModel.setCatalogDelegation(user.id, it) },
                                onWorkerCreationChanged = {
                                    authViewModel.setWorkerCreationDelegation(user.id, it)
                                },
                                onActiveChanged = { authViewModel.setUserActive(user.id, it) },
                            )
                        }
                    }
                }
            }
            pendingConfirmation?.let { confirmation ->
                AlertDialog(
                    onDismissRequest = { pendingConfirmation = null },
                    title = { Text(confirmation.title) },
                    text = { Text(confirmation.message) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingConfirmation = null
                                confirmation.action()
                            },
                            enabled = !catalog.isLoading,
                        ) { Text(confirmation.confirmLabel) }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingConfirmation = null }) { Text("Cancelar") }
                    },
                )
            }
            if (showZoneMapDialog) {
                LocationMapDialog(
                    title = "Elegir ubicación de zona exterior",
                    latitude = zoneLatitude.toDoubleOrNull(),
                    longitude = zoneLongitude.toDoubleOrNull(),
                    exteriorZones = catalog.exteriorZones,
                    onConfirm = { latitude, longitude ->
                        zoneLatitude = String.format(Locale.US, "%.6f", latitude)
                        zoneLongitude = String.format(Locale.US, "%.6f", longitude)
                        showZoneMapDialog = false
                    },
                    onDismiss = { showZoneMapDialog = false },
                )
            }
            qrLocation?.let { (name, code) ->
                QrCodeDialog(
                    locationName = name,
                    qrCode = code,
                    onDismiss = { qrLocation = null },
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun EntityPicker(
    label: String,
    selected: String?,
    items: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = items.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("$label: ${selected ?: "Seleccionar"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

@Composable
private fun CoordinatorPicker(
    selectedName: String?,
    coordinators: List<com.example.ordinarioalansalinas.domain.model.User>,
    enabled: Boolean,
    onSelected: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Coordinador: ${selectedName ?: "Sin asignar"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Sin asignar") },
                onClick = {
                    expanded = false
                    onSelected(null)
                },
            )
            coordinators.forEach { coordinator ->
                DropdownMenuItem(
                    text = { Text(coordinator.name) },
                    onClick = {
                        expanded = false
                        onSelected(coordinator.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun RolePicker(
    selected: UserRole,
    onSelected: (UserRole) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Rol: ${selected.name}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            UserRole.entries.forEach { role ->
                DropdownMenuItem(
                    text = { Text(role.name) },
                    onClick = {
                        expanded = false
                        onSelected(role)
                    },
                )
            }
        }
    }
}

@Composable
private fun UserRoleRow(
    name: String,
    email: String,
    role: UserRole,
    canManageCatalog: Boolean,
    canCreateWorkers: Boolean,
    isActive: Boolean,
    onRoleSelected: (UserRole) -> Unit,
    onDelegationChanged: (Boolean) -> Unit,
    onWorkerCreationChanged: (Boolean) -> Unit,
    onActiveChanged: (Boolean) -> Unit,
) {
    var expanded by remember(name) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name)
                    Text("$role · ${if (isActive) "Activo" else "Inactivo"}", style = MaterialTheme.typography.bodySmall)
                    Text(email, style = MaterialTheme.typography.bodySmall)
                }
                Text(if (expanded) "−" else "+")
            }
            if (expanded) {
                RolePicker(role, onRoleSelected)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isActive) "Cuenta activa" else "Cuenta inactiva")
                    Switch(checked = isActive, onCheckedChange = onActiveChanged)
                }
                if (role == UserRole.COORDINATOR) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Puede administrar catálogo", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = canManageCatalog, onCheckedChange = onDelegationChanged)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Puede crear cuentas de trabajador", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = canCreateWorkers, onCheckedChange = onWorkerCreationChanged)
                    }
                }
            }
        }
    }
}
