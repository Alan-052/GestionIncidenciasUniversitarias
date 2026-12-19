package com.example.ordinarioalansalinas.data.remote.dto

data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    val role: String,
    val canManageCatalog: Boolean,
    val canCreateWorkers: Boolean = false,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "name" to name,
        "email" to email,
        "role" to role,
        "canManageCatalog" to canManageCatalog,
        "canCreateWorkers" to canCreateWorkers,
        "isActive" to isActive,
    )

    companion object {
        fun fromFirestore(id: String, data: Map<String, Any>): UserDto = UserDto(
            id = id,
            name = data.requiredString("name"),
            email = data.requiredString("email"),
            role = data.requiredString("role"),
            canManageCatalog = data.optionalBoolean("canManageCatalog") ?: false,
            canCreateWorkers = data.optionalBoolean("canCreateWorkers") ?: false,
            isActive = data.requiredBoolean("isActive"),
        )
    }
}

private fun Map<String, Any>.requiredString(key: String): String =
    this[key] as? String ?: error("Firestore user document is missing string field '$key'")

private fun Map<String, Any>.requiredBoolean(key: String): Boolean =
    this[key] as? Boolean ?: error("Firestore user document is missing boolean field '$key'")

private fun Map<String, Any>.optionalBoolean(key: String): Boolean? =
    this[key] as? Boolean
