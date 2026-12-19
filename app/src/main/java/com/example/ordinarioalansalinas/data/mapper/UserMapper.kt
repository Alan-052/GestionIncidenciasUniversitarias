package com.example.ordinarioalansalinas.data.mapper

import com.example.ordinarioalansalinas.data.local.entity.UserEntity
import com.example.ordinarioalansalinas.data.remote.dto.UserDto
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole

fun UserDto.toDomain(): User = User(
    id = id,
    name = name,
    email = email,
    role = UserRole.valueOf(role),
    canManageCatalog = canManageCatalog,
    canCreateWorkers = canCreateWorkers,
    isActive = isActive,
)

fun UserDto.toEntity(): UserEntity = UserEntity(
    id = id,
    remoteId = id,
    name = name,
    email = email,
    role = role,
    canManageCatalog = canManageCatalog,
    canCreateWorkers = canCreateWorkers,
    isActive = isActive,
    isSynced = true,
)

fun UserEntity.toDomain(): User = User(
    id = id,
    name = name,
    email = email,
    role = UserRole.valueOf(role),
    canManageCatalog = canManageCatalog,
    canCreateWorkers = canCreateWorkers,
    isActive = isActive,
)

fun User.toEntity(
    remoteId: String? = id,
    isSynced: Boolean = false,
): UserEntity = UserEntity(
    id = id,
    remoteId = remoteId,
    name = name,
    email = email,
    role = role.name,
    canManageCatalog = canManageCatalog,
    canCreateWorkers = canCreateWorkers,
    isActive = isActive,
    isSynced = isSynced,
)

fun User.toDto(): Map<String, Any?> = mapOf(
    "id" to id,
    "name" to name,
    "email" to email,
    "role" to role.name,
    "canManageCatalog" to canManageCatalog,
    "canCreateWorkers" to canCreateWorkers,
    "isActive" to isActive,
)
