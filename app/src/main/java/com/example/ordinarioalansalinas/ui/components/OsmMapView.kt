package com.example.ordinarioalansalinas.ui.components

import android.content.Context
import android.view.MotionEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ordinarioalansalinas.domain.model.ExteriorZone
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

private data class MapMarkerData(
    val latitude: Double,
    val longitude: Double,
    val title: String,
    val snippet: String,
)

enum class MapMarkerKind {
    INCIDENT,
    EXTERIOR_ZONE,
}

data class OsmMapMarker(
    val id: String,
    val title: String,
    val latitude: Double,
    val longitude: Double,
    val kind: MapMarkerKind = MapMarkerKind.INCIDENT,
    val snippet: String? = null,
)

@Composable
fun OsmMapView(
    latitude: Double? = null,
    longitude: Double? = null,
    exteriorZones: List<ExteriorZone> = emptyList(),
    markers: List<OsmMapMarker> = emptyList(),
    onMapTap: ((latitude: Double, longitude: Double) -> Unit)? = null,
    modifier: Modifier = Modifier,
    height: Int = 280,
    initialZoom: Double = 17.0,
    recenterRequestId: Int = 0,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tapCallback = remember { mutableStateOf(onMapTap) }
    val userInteracted = remember { mutableStateOf(false) }
    val cameraInitialized = remember { mutableStateOf(false) }
    val lastRecenterRequestId = remember { mutableStateOf(recenterRequestId) }
    val appliedMarkers = remember { mutableStateOf<List<MapMarkerData>?>(null) }
    SideEffect { tapCallback.value = onMapTap }
    val mapView = remember(context) {
        createMapView(
            context,
            onUserInteraction = { userInteracted.value = true },
        ) { lat, lon ->
            userInteracted.value = true
            tapCallback.value?.invoke(lat, lon)
        }
    }
    val markerData = buildList {
        validGeoPoint(latitude, longitude)?.let { point ->
            add(MapMarkerData(point.latitude, point.longitude, "Ubicación seleccionada", "GPS / punto confirmado"))
        }
        exteriorZones.forEach { zone ->
            validGeoPoint(zone.latitude, zone.longitude)?.let { point ->
                add(MapMarkerData(point.latitude, point.longitude, zone.name, zone.description ?: "Zona exterior"))
            }
        }
        markers.forEach { marker ->
            validGeoPoint(marker.latitude, marker.longitude)?.let { point ->
                add(MapMarkerData(point.latitude, point.longitude, marker.title, marker.snippet ?: marker.kind.name))
            }
        }
    }

    DisposableEffect(mapView, lifecycleOwner) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> mapView.onDetach()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Column(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxWidth().height(height.dp),
            update = { map ->
                val selectionPoint = validGeoPoint(latitude, longitude)
                val center = selectionPoint ?: markerData.firstOrNull()?.let { data ->
                    GeoPoint(data.latitude, data.longitude)
                }
                val shouldRecenter = !cameraInitialized.value && !userInteracted.value ||
                    lastRecenterRequestId.value != recenterRequestId
                if (shouldRecenter && center != null) {
                    map.controller.setZoom(initialZoom.coerceIn(3.0, 20.0))
                    map.controller.setCenter(center)
                    cameraInitialized.value = true
                    lastRecenterRequestId.value = recenterRequestId
                }

                if (appliedMarkers.value != markerData) {
                    map.overlays.removeAll { it is Marker }
                    markerData.forEach { data ->
                        map.overlays.add(
                            map.createMarker(
                                GeoPoint(data.latitude, data.longitude),
                                data.title,
                                data.snippet,
                            ),
                        )
                    }
                    appliedMarkers.value = markerData
                }
                map.invalidate()
            },
        )
    }
}

private fun createMapView(
    context: Context,
    onUserInteraction: () -> Unit,
    onMapTap: (latitude: Double, longitude: Double) -> Unit,
): MapView {
    configureMapCache(context)
    return MapView(context).apply {
        setTileSource(OSMFR_TILE_SOURCE)
        setMultiTouchControls(true)
        controller.setZoom(17.0)
        controller.setCenter(GeoPoint(DEFAULT_LATITUDE, DEFAULT_LONGITUDE))
        setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) onUserInteraction()
            false
        }
        overlays.add(
            MapEventsOverlay(
                object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(point: GeoPoint): Boolean {
                        onMapTap(point.latitude, point.longitude)
                        return false
                    }

                    override fun longPressHelper(point: GeoPoint): Boolean {
                        onMapTap(point.latitude, point.longitude)
                        return true
                    }
                },
            ),
        )
    }
}

private fun configureMapCache(context: Context) {
    val appContext = context.applicationContext
    val cacheDirectory = File(appContext.cacheDir, "osmdroid")
    val tileCacheDirectory = File(cacheDirectory, "tiles")
    ensureDirectory(cacheDirectory)
    ensureDirectory(tileCacheDirectory)
    synchronized(Configuration.getInstance()) {
        Configuration.getInstance().apply {
            load(appContext, appContext.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            osmdroidBasePath = cacheDirectory
            osmdroidTileCache = tileCacheDirectory
            userAgentValue = "OrdinarioAlanSalinas/1.0 (Android App)"
        }
    }
}

private fun ensureDirectory(directory: File) {
    if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory) {
        error("Unable to create osmdroid cache directory: ${directory.absolutePath}")
    }
}

private fun MapView.createMarker(point: GeoPoint, title: String, snippet: String): Marker =
    Marker(this).apply {
        position = point
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        this.title = title
        this.snippet = snippet
    }

private fun validGeoPoint(latitude: Double?, longitude: Double?): GeoPoint? {
    if (latitude == null || longitude == null ||
        !latitude.isFinite() || latitude !in -90.0..90.0 ||
        !longitude.isFinite() || longitude !in -180.0..180.0
    ) return null
    return GeoPoint(latitude, longitude)
}

private const val DEFAULT_LATITUDE = 19.4326
private const val DEFAULT_LONGITUDE = -99.1332
private val OSMFR_TILE_SOURCE = XYTileSource(
    "OSMFR",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.tile.openstreetmap.fr/osmfr/",
        "https://b.tile.openstreetmap.fr/osmfr/",
        "https://c.tile.openstreetmap.fr/osmfr/",
    ),
)
