package com.example.ordinarioalansalinas.domain.model

enum class LocationType {
    INDOOR_SPACE,
    EXTERIOR_ZONE,
    GPS_REFERENCE,
}

enum class LocationSelectionSource {
    QR,
    MANUAL,
    GPS,
    TEST_REFERENCE,
}

data class Faculty(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val coordinatorUserId: String? = null,
    val isActive: Boolean = true,
)

data class Building(
    val id: String,
    val facultyId: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isActive: Boolean = true,
)

data class Floor(
    val id: String,
    val buildingId: String,
    val name: String,
    val level: Int? = null,
    val isActive: Boolean = true,
)

data class FloorQrLocation(
    val facultyId: String,
    val buildingId: String,
    val buildingName: String,
    val floorId: String,
    val floorName: String,
)

data class Space(
    val id: String,
    val floorId: String,
    val name: String,
    val type: String,
    val qrCode: String? = null,
    val coordinatorUserId: String? = null,
    val isActive: Boolean = true,
)

data class ExteriorZone(
    val id: String,
    val name: String,
    val description: String? = null,
    val latitude: Double,
    val longitude: Double,
    val qrCode: String? = null,
    val isActive: Boolean = true,
)

data class IncidentCategory(
    val id: String,
    val name: String,
    val description: String? = null,
    val isActive: Boolean = true,
)

sealed interface LocationSelection {
    val type: LocationType
    val source: LocationSelectionSource
    val displayName: String
    val latitude: Double?
    val longitude: Double?

    data class IndoorSpace(
        val buildingId: String?,
        val floorId: String?,
        val spaceId: String?,
        override val displayName: String,
        override val source: LocationSelectionSource,
        override val latitude: Double? = null,
        override val longitude: Double? = null,
        val qrCode: String? = null,
    ) : LocationSelection {
        override val type: LocationType = LocationType.INDOOR_SPACE
    }

    data class OutdoorZone(
        val zoneId: String,
        override val displayName: String,
        override val source: LocationSelectionSource,
        override val latitude: Double? = null,
        override val longitude: Double? = null,
        val qrCode: String? = null,
    ) : LocationSelection {
        override val type: LocationType = LocationType.EXTERIOR_ZONE
    }

    data class GpsReference(
        override val latitude: Double,
        override val longitude: Double,
        val accuracyMeters: Float? = null,
        override val displayName: String = "Ubicación aproximada por GPS",
        override val source: LocationSelectionSource = LocationSelectionSource.GPS,
    ) : LocationSelection {
        override val type: LocationType = LocationType.GPS_REFERENCE
    }
}
