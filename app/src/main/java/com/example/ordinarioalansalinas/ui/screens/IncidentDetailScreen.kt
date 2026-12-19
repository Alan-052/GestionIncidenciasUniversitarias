package com.example.ordinarioalansalinas.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.core.media.LocalVideoEvidence
import com.example.ordinarioalansalinas.domain.model.IncidentStatus
import com.example.ordinarioalansalinas.domain.model.canTransitionTo
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.ui.components.Base64ImageView
import com.example.ordinarioalansalinas.ui.components.LocationMapDialog
import com.example.ordinarioalansalinas.ui.components.OsmMapMarker
import com.example.ordinarioalansalinas.ui.components.OsmMapView
import com.example.ordinarioalansalinas.ui.components.displayLabelWithCoordinates
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentListViewModel
import java.text.DateFormat
import java.util.Date

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun IncidentDetailScreen(
    incidentId: String,
    viewModel: IncidentListViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showMapDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showVideoPlayer by remember(incidentId) { mutableStateOf(false) }
    var showReporterId by remember(incidentId) { mutableStateOf(false) }
    var showWorkerId by remember(incidentId) { mutableStateOf(false) }
    LaunchedEffect(incidentId) { viewModel.selectIncident(incidentId) }
    LaunchedEffect(state.infoMessage) {
        if (state.infoMessage == "Incidencia eliminada definitivamente") onBack()
    }
    val incident = state.selectedIncident
    val activeUser = state.activeUser
    val canAssign = activeUser?.role == UserRole.SUPERADMIN ||
        activeUser?.role == UserRole.COORDINATOR && activeUser.canManageCatalog
    val canUpdate = activeUser?.role == UserRole.SUPERADMIN ||
        activeUser?.role == UserRole.COORDINATOR ||
        activeUser?.role == UserRole.WORKER && incident?.assignedWorkerUserId == activeUser.id

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle de incidencia") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Volver") } },
            )
        },
    ) { padding ->
        if (incident == null) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(state.errorMessage ?: "Cargando incidencia…")
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            return@Scaffold
        }

        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(incident.title, style = MaterialTheme.typography.headlineSmall)
            Text("${incident.categoryName} · ${incident.status.displayName}")
            Text(incident.description)
            Text("Ubicación: ${incident.location.displayLabelWithCoordinates()}")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Reportante: " +
                        (state.users.firstOrNull { it.id == incident.reportedByUserId }?.name
                            ?: "Usuario reportante"),
                )
                IconButton(onClick = { showReporterId = !showReporterId }) {
                    Icon(Icons.Rounded.Info, contentDescription = "Mostrar ID del reportante")
                }
            }
            if (showReporterId) {
                Text(
                    "ID del reportante: ${incident.reportedByUserId}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("Creada: ${formatTimestamp(incident.createdAtEpochMillis)}")
            incident.assignedWorkerUserId?.let { workerId ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Trabajador asignado: " +
                            (state.users.firstOrNull { it.id == workerId }?.name
                                ?: "Trabajador asignado"),
                    )
                    IconButton(onClick = { showWorkerId = !showWorkerId }) {
                        Icon(Icons.Rounded.Info, contentDescription = "Mostrar ID del trabajador")
                    }
                }
                if (showWorkerId) {
                    Text("ID del trabajador: $workerId", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (incident.photoLocalUri != null || incident.photoBase64 != null) {
                Base64ImageView(
                    uri = incident.photoLocalUri?.let(android.net.Uri::parse),
                    base64 = incident.photoBase64,
                    contentDescription = "Fotografía de evidencia",
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                )
            }

            incident.videoLocalUri?.let { videoPath ->
                val videoUri = Uri.parse(videoPath)
                if (LocalVideoEvidence.exists(context, videoUri)) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Evidencia de video local" +
                                    (incident.videoDurationSec?.let { " · $it s" } ?: ""),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            OutlinedButton(
                                onClick = { showVideoPlayer = !showVideoPlayer },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (showVideoPlayer) "Cerrar reproductor" else "Reproducir video")
                            }
                            if (showVideoPlayer) {
                                LocalVideoPlayer(
                                    uri = videoUri,
                                    modifier = Modifier.fillMaxWidth().height(220.dp),
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        "La incidencia tiene evidencia de video local, pero el archivo no está disponible en este dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            val coords = incident.location
            val latitude = coords.latitude
            val longitude = coords.longitude
            if (latitude != null && longitude != null) {
                Card(
                    onClick = { showMapDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OsmMapView(
                        latitude = latitude,
                        longitude = longitude,
                        markers = listOf(
                            OsmMapMarker(
                                id = incident.id,
                                title = incident.title,
                                latitude = latitude,
                                longitude = longitude,
                                snippet = incident.status.displayName,
                            ),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        height = 190,
                    )
                }
                OutlinedButton(
                    onClick = { showMapDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Abrir mapa ampliado")
                }
            }

            if (canAssign) {
                WorkerPicker(
                    workers = state.workers,
                    selectedWorkerId = state.selectedWorkerId,
                    onSelected = viewModel::onWorkerSelected,
                )
                Button(
                    onClick = viewModel::assignSelectedWorker,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isLoading,
                ) {
                    Text("Guardar asignación")
                }
            }

            if (canUpdate) {
                OutlinedTextField(
                    value = state.observation,
                    onValueChange = viewModel::onObservationChanged,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Observaciones del cambio") },
                    minLines = 2,
                )
                Text("Cambiar estado", style = MaterialTheme.typography.titleMedium)
                IncidentStatus.entries.filter(incident.status::canTransitionTo).forEach { status ->
                    OutlinedButton(
                        onClick = { viewModel.updateStatus(status) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isLoading,
                    ) {
                        Text(status.displayName)
                    }
                }
            }

            if (state.canDeleteSelectedIncident) {
                OutlinedButton(
                    onClick = { showDeleteConfirmation = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isLoading,
                ) {
                    Text("Eliminar incidencia")
                }
            }

            Text("Historial", style = MaterialTheme.typography.titleLarge)
            if (state.history.isEmpty()) {
                Text("Aún no hay cambios de estado registrados.")
            } else {
                state.history.forEach { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${entry.previousStatus?.displayName ?: "Creada"} → ${entry.newStatus.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text("Por ${entry.changedByUserId} · ${formatTimestamp(entry.changedAtEpochMillis)}")
                            entry.observation?.let { Text(it) }
                        }
                    }
                }
            }
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.infoMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        }

        if (showMapDialog) {
            LocationMapDialog(
                title = "Ubicación de la incidencia",
                latitude = incident.location.latitude,
                longitude = incident.location.longitude,
                confirmLabel = null,
                allowPointSelection = false,
                onDismiss = { showMapDialog = false },
            )
        }
        if (showDeleteConfirmation) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmation = false },
                title = { Text("Eliminar incidencia") },
                text = {
                    Text(
                        "Esta incidencia está ${incident.status.displayName.lowercase()}. " +
                            "Se eliminará junto con su historial de Room y Firestore. Esta acción es permanente.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirmation = false
                            viewModel.deleteSelectedIncident()
                        },
                        enabled = !state.isLoading,
                    ) {
                        Text("Eliminar definitivamente")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmation = false }) {
                        Text("Cancelar")
                    }
                },
            )
        }
    }
}

@Composable
private fun LocalVideoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val videoView = remember(context, uri) { VideoView(context) }
    AndroidView(
        factory = {
            videoView.apply {
                setMediaController(MediaController(context).also { controller -> controller.setAnchorView(this) })
                setVideoURI(uri)
                setOnPreparedListener { player -> player.start() }
            }
        },
        modifier = modifier,
    )
    DisposableEffect(videoView) {
        onDispose { videoView.stopPlayback() }
    }
}

@Composable
private fun WorkerPicker(
    workers: List<com.example.ordinarioalansalinas.domain.model.User>,
    selectedWorkerId: String?,
    onSelected: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(workers.firstOrNull { it.id == selectedWorkerId }?.name ?: "Seleccionar trabajador")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Sin asignar") },
                onClick = {
                    expanded = false
                    onSelected(null)
                },
            )
            workers.forEach { worker ->
                DropdownMenuItem(
                    text = { Text("${worker.name} · ${worker.email}") },
                    onClick = {
                        expanded = false
                        onSelected(worker.id)
                    },
                )
            }
        }
    }
}

private fun formatTimestamp(epochMillis: Long): String =
    DateFormat.getDateTimeInstance().format(Date(epochMillis))
