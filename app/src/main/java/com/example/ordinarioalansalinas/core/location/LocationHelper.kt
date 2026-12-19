package com.example.ordinarioalansalinas.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.location.Location
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.tasks.await
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class LocationHelper(context: Context) {
    private val appContext = context.applicationContext
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext)
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(appContext)

    enum class Source {
        GPS,
        MANUAL,
    }

    data class LocationReference(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float?,
        val capturedAtEpochMillis: Long,
        val source: Source,
        val isConfirmed: Boolean = false,
    )

    sealed interface LocationResult {
        data class Available(val location: LocationReference) : LocationResult
        data object PermissionRequired : LocationResult
        data object Unavailable : LocationResult
        data class Failure(val cause: Exception) : LocationResult
    }

    fun requiredPermissions(): Array<String> = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

    fun hasLocationPermission(): Boolean =
        hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)

    suspend fun getCurrentCoordinates(): LocationResult {
        if (!hasLocationPermission()) return LocationResult.PermissionRequired

        return try {
            val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val eligibleProviders = buildList {
                if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                add(LocationManager.NETWORK_PROVIDER)
            }
            val providers = eligibleProviders
                .filter(locationManager::isProviderEnabled)
            var acquisitionFailure: Exception? = null
            val fusedLocation = try {
                getFusedCurrentLocation()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: SecurityException) {
                throw exception
            } catch (exception: Exception) {
                acquisitionFailure = exception
                null
            }
            val providerLocation = if (fusedLocation == null && providers.isNotEmpty()) {
                try {
                    getProviderCurrentLocation(locationManager, providers)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: SecurityException) {
                    throw exception
                } catch (exception: Exception) {
                    acquisitionFailure = exception
                    null
                }
            } else {
                null
            }
            val location = fusedLocation ?: providerLocation ?: lastKnownLocation(locationManager, providers)
            if (location == null || !location.isValidCoordinate()) {
                acquisitionFailure?.let(LocationResult::Failure) ?: LocationResult.Unavailable
            } else {
                LocationResult.Available(location.toReference())
            }
        } catch (exception: SecurityException) {
            LocationResult.PermissionRequired
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            LocationResult.Failure(exception)
        }
    }

    suspend fun getApproximateLocation(): LocationResult = getCurrentCoordinates()

    private suspend fun getFusedCurrentLocation(): Location? {
        val tokenSource = CancellationTokenSource()
        return try {
            withTimeoutOrNull(FUSED_LOCATION_TIMEOUT_MILLIS) {
                    fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.token,
                    ).await()
            }
        } finally {
            tokenSource.cancel()
        }
    }

    private suspend fun getProviderCurrentLocation(
        locationManager: LocationManager,
        providers: List<String>,
    ): Location? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var lastFailure: Exception? = null
            for (provider in providers) {
                val location = try {
                    withTimeoutOrNull(PLATFORM_PROVIDER_TIMEOUT_MILLIS) {
                        awaitCurrentLocation(locationManager, provider)
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    lastFailure = exception
                    null
                }
                if (location != null) return location
            }
            lastFailure?.let { throw it }
            return null
        }
        return withTimeoutOrNull(PLATFORM_PROVIDER_TIMEOUT_MILLIS) {
            awaitLegacyLocationUpdate(locationManager, providers)
        }
    }

    private suspend fun awaitCurrentLocation(
        locationManager: LocationManager,
        provider: String,
    ): Location? = suspendCancellableCoroutine { continuation ->
        val cancellationSignal = CancellationSignal()
        continuation.invokeOnCancellation { cancellationSignal.cancel() }
        locationManager.getCurrentLocation(provider, cancellationSignal, mainExecutor) { location ->
            if (continuation.isActive) continuation.resume(location)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun awaitLegacyLocationUpdate(
        locationManager: LocationManager,
        providers: List<String>,
    ): Location {
        var listener: LocationListener? = null
        return try {
            suspendCancellableCoroutine { continuation ->
                val locationListener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (continuation.isActive) continuation.resume(location)
                    }
                    @Deprecated("Deprecated in Android")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                listener = locationListener
                continuation.invokeOnCancellation { locationManager.removeUpdates(locationListener) }
                var registered = false
                var registrationFailure: Exception? = null
                providers.forEach { provider ->
                    try {
                        locationManager.requestLocationUpdates(
                            provider,
                            0L,
                            0f,
                            locationListener,
                            Looper.getMainLooper(),
                        )
                        registered = true
                    } catch (exception: Exception) {
                        registrationFailure = exception
                    }
                }
                if (!registered && continuation.isActive) {
                    continuation.resumeWithException(
                        registrationFailure ?: IllegalStateException("No location provider is available"),
                    )
                }
            }
        } finally {
            listener?.let(locationManager::removeUpdates)
        }
    }

    private fun lastKnownLocation(
        locationManager: LocationManager,
        providers: List<String>,
    ): Location? =
        providers.mapNotNull(locationManager::getLastKnownLocation)
            .filter { it.isValidCoordinate() && it.time >= System.currentTimeMillis() - LAST_KNOWN_MAX_AGE_MILLIS }
            .maxByOrNull(Location::getTime)

    private fun Location.isValidCoordinate(): Boolean =
        latitude.isFinite() && latitude in -90.0..90.0 &&
            longitude.isFinite() && longitude in -180.0..180.0

    fun confirmGpsLocation(location: LocationReference): LocationReference {
        require(location.source == Source.GPS) { "Only a GPS location can be confirmed as GPS" }
        validateCoordinates(location.latitude, location.longitude)
        return location.copy(isConfirmed = true)
    }

    fun createManualReference(
        latitude: Double,
        longitude: Double,
    ): LocationReference {
        validateCoordinates(latitude, longitude)
        return LocationReference(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = null,
            capturedAtEpochMillis = System.currentTimeMillis(),
            source = Source.MANUAL,
            isConfirmed = true,
        )
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun Location.toReference(): LocationReference = LocationReference(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy.takeIf { it > 0f },
        capturedAtEpochMillis = time,
        source = Source.GPS,
    )

    private fun validateCoordinates(latitude: Double, longitude: Double) {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "Latitude must be finite and between -90 and 90 degrees"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "Longitude must be finite and between -180 and 180 degrees"
        }
    }

    private companion object {
        const val FUSED_LOCATION_TIMEOUT_MILLIS = 8_000L
        const val PLATFORM_PROVIDER_TIMEOUT_MILLIS = 3_000L
        const val LAST_KNOWN_MAX_AGE_MILLIS = 5 * 60_000L
    }
}
