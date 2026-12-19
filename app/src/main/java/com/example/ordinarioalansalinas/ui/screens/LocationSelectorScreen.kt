package com.example.ordinarioalansalinas.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import com.example.ordinarioalansalinas.ui.components.LocationMapDialog
import com.example.ordinarioalansalinas.ui.components.displayLabelWithCoordinates
import com.example.ordinarioalansalinas.ui.components.QrScannerSheet
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentFormViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LocationSelectorScreen(
    viewModel: IncidentFormViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var isExteriorLocation by rememberSaveable {
        mutableStateOf(state.selectedLocation is LocationSelection.OutdoorZone)
    }
    var showQrScanner by remember { mutableStateOf(false) }
    var showMapDialog by remember { mutableStateOf(false) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        viewModel.onLocationPermissionResult(
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Seleccionar ubicación") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Volver") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                listOf("QR", "Manual", "GPS / OSM").forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                    )
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        Text(
                            "Escanea un QR de espacio, planta o zona exterior. El código solo identifica lo registrado en el catálogo.",
                        )
                        Button(onClick = { showQrScanner = true }) { Text("Abrir escáner QR") }
                        state.pendingQrLocation?.let { location ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Ubicación detectada: ${location.displayName}")
                                    Text(
                                        "Confirma esta ubicación. Si el QR corresponde solo a un edificio, selecciona planta y espacio en modo manual.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Button(onClick = viewModel::confirmQrLocation) { Text("Confirmar ubicación QR") }
                                    OutlinedButton(onClick = viewModel::rejectQrLocation) {
                                        Text("Complementar manualmente")
                                    }
                                }
                            }
                        }
                        state.pendingQrFloor?.let { floor ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Planta detectada: ${floor.buildingName} · ${floor.floorName}")
                                    Text(
                                        "El QR identifica la planta. Puedes usarla como ubicación parcial o completar el espacio manualmente.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = viewModel::useDetectedQrFloor,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Usar planta")
                                        }
                                        OutlinedButton(
                                            onClick = { selectedTab = 1 },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Elegir espacio")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        Text("Tipo de ubicación", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(false to "Edificio", true to "Ubicación exterior").forEach { (exterior, label) ->
                                FilterChip(
                                    selected = isExteriorLocation == exterior,
                                    onClick = {
                                        if (isExteriorLocation != exterior) {
                                            isExteriorLocation = exterior
                                            viewModel.clearSelectedLocation()
                                        }
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }
                        if (isExteriorLocation) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            ) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text("Ubicación exterior", style = MaterialTheme.typography.titleMedium)
                                    SelectMenu(
                                        label = "Zona exterior",
                                        selectedText = state.exteriorZones
                                            .firstOrNull {
                                                it.id == (state.selectedLocation as? LocationSelection.OutdoorZone)?.zoneId
                                            }?.name,
                                        options = state.exteriorZones.map { it.id to it.name },
                                        selectedId = (state.selectedLocation as? LocationSelection.OutdoorZone)?.zoneId,
                                        onSelected = viewModel::onExteriorZoneSelected,
                                    )
                                }
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            ) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text("Ubicación de edificio", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Selecciona facultad, edificio, planta y espacio en orden.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    SelectMenu(
                                        label = "Facultad / Centro universitario",
                                        selectedText = state.faculties
                                            .firstOrNull { it.id == state.selectedFacultyId }?.name,
                                        options = state.faculties.map { it.id to "${it.code} · ${it.name}" },
                                        selectedId = state.selectedFacultyId,
                                        onSelected = viewModel::onFacultySelected,
                                    )
                                    SelectMenu(
                                        label = "Edificio",
                                        selectedText = state.buildings
                                            .firstOrNull { it.id == state.selectedBuildingId }?.name,
                                        options = state.buildings.map { it.id to "${it.code} · ${it.name}" },
                                        enabled = state.selectedFacultyId != null,
                                        selectedId = state.selectedBuildingId,
                                        onSelected = viewModel::onBuildingSelected,
                                    )
                                    SelectMenu(
                                        label = "Planta",
                                        selectedText = state.floors
                                            .firstOrNull { it.id == state.selectedFloorId }?.name,
                                        options = state.floors.map { it.id to it.name },
                                        enabled = state.selectedBuildingId != null,
                                        selectedId = state.selectedFloorId,
                                        onSelected = viewModel::onFloorSelected,
                                    )
                                    SelectMenu(
                                        label = "Espacio",
                                        selectedText = state.spaces
                                            .firstOrNull {
                                                it.id == (state.selectedLocation as? LocationSelection.IndoorSpace)?.spaceId
                                            }?.let { "${it.name} · ${it.type}" },
                                        options = state.spaces.map { it.id to "${it.name} · ${it.type}" },
                                        enabled = state.selectedFloorId != null && state.spaces.isNotEmpty(),
                                        selectedId = (state.selectedLocation as? LocationSelection.IndoorSpace)?.spaceId,
                                        onSelected = viewModel::onSpaceSelected,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text("El GPS es una referencia aproximada. Puedes ajustar el punto en el mapa.")
                        val selectedLocation = state.selectedLocation
                        val gpsLocation = selectedLocation as? LocationSelection.GpsReference
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    gpsLocation?.displayLabelWithCoordinates()
                                        ?: "Aún no se ha obtenido una ubicación GPS",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    if (state.isLocationConfirmed) "Ubicación confirmada"
                                    else "Confirma la ubicación para usarla en la incidencia",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Button(
                            onClick = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ),
                                )
                            },
                            enabled = !state.isLocationLoading,
                        ) {
                            Text(if (state.isLocationLoading) "Buscando GPS…" else "Obtener ubicación GPS")
                        }
                        OutlinedButton(
                            onClick = { showMapDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Abrir mapa para ajustar punto")
                        }
                    }
                }

                state.selectedLocation?.let { location ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Ubicación seleccionada: ${location.displayLabelWithCoordinates()}")
                            Text("Método: ${location.source.name}")
                            Text(if (state.isLocationConfirmed) "Confirmada" else "Pendiente de confirmación")
                        }
                    }
                }
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.infoMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            }
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Button(
                    onClick = {
                        if (!state.isLocationConfirmed) viewModel.confirmSelectedLocation()
                        onBack()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = state.selectedLocation != null,
                ) {
                    Text(if (state.isLocationConfirmed) "Usar ubicación" else "Confirmar y usar")
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerSheet(
            onQrCodeScanned = { code ->
                showQrScanner = false
                viewModel.lookupQrCode(code)
            },
            onDismiss = { showQrScanner = false },
        )
    }

    if (showMapDialog) {
        val selectedLocation = state.selectedLocation
        LocationMapDialog(
            title = "Ajustar ubicación",
            latitude = selectedLocation?.latitude,
            longitude = selectedLocation?.longitude,
            exteriorZones = state.exteriorZones,
            onConfirm = { latitude, longitude ->
                viewModel.adjustGpsCoordinates(latitude, longitude)
                viewModel.confirmSelectedLocation()
                showMapDialog = false
            },
            onDismiss = { showMapDialog = false },
        )
    }
}

@Composable
private fun SelectMenu(
    label: String,
    selectedText: String?,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    enabled: Boolean = true,
    selectedId: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = selectedText != null
    Column {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                containerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
                disabledContainerColor = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            ),
        ) {
            Text("$label: ${selectedText ?: "Seleccionar"}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    colors = androidx.compose.material3.MenuDefaults.itemColors(
                        textColor = if (selectedId == id) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ),
                    onClick = {
                        expanded = false
                        onSelected(id)
                    },
                )
            }
        }
    }
}
