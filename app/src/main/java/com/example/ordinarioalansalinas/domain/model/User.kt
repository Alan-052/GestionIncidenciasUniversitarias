package com.example.ordinarioalansalinas.domain.model

enum class UserRole {
    SUPERADMIN,
    COORDINATOR,
    WORKER,
    REPORTER,
}

data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val canManageCatalog: Boolean = false,
    val canCreateWorkers: Boolean = false,
    val isActive: Boolean = true,
) {
    val hasCatalogManagementAccess: Boolean
        get() = role == UserRole.SUPERADMIN ||
            (role == UserRole.COORDINATOR && canManageCatalog)

    val canManageUsers: Boolean
        get() = role == UserRole.SUPERADMIN ||
            (role == UserRole.COORDINATOR && canCreateWorkers)

    val canManageIncidents: Boolean
        get() = role == UserRole.SUPERADMIN ||
            role == UserRole.COORDINATOR ||
            role == UserRole.WORKER
}
