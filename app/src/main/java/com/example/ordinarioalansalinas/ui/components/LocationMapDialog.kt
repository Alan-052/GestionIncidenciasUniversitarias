package com.example.ordinarioalansalinas.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import com.example.ordinarioalansalinas.domain.model.LocationSelection
import java.util.Locale

@Composable
fun LocationMapDialog(
    title: String,
    latitude: Double?,
    longitude: Double?,
    exteriorZones: List<ExteriorZone> = emptyList(),
    confirmLabel: String? = "Confirmar punto",
    onConfirm: ((Double, Double) -> Unit)? = null,
    allowPointSelection: Boolean = true,
    onDismiss: () -> Unit,
) {
    var selectedLatitude by remember(latitude, longitude) { mutableStateOf(latitude) }
    var selectedLongitude by remember(latitude, longitude) { mutableStateOf(longitude) }
    val canConfirm = selectedLatitude != null && selectedLongitude != null &&
        selectedLatitude!!.isFinite() && selectedLatitude!! in -90.0..90.0 &&
        selectedLongitude!!.isFinite() && selectedLongitude!! in -180.0..180.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (allowPointSelection) "Toca el mapa para seleccionar el punto." else "Ubicación de la incidencia.")
                OsmMapView(
                    latitude = selectedLatitude,
                    longitude = selectedLongitude,
                    exteriorZones = exteriorZones,
                    onMapTap = if (allowPointSelection) {
                        { lat, lon ->
                            selectedLatitude = lat
                            selectedLongitude = lon
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = 340,
                )
                if (canConfirm) {
                    Text(
                        formatCoordinates(selectedLatitude!!, selectedLongitude!!),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            if (confirmLabel != null && onConfirm != null) {
                TextButton(
                    onClick = {
                        if (canConfirm) onConfirm(selectedLatitude!!, selectedLongitude!!)
                    },
                    enabled = canConfirm,
                ) {
                    Text(confirmLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

fun LocationSelection.displayLabelWithCoordinates(): String =
    if (this is LocationSelection.GpsReference) {
        "$displayName (${formatCoordinates(latitude, longitude)})"
    } else {
        displayName
    }

private fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
