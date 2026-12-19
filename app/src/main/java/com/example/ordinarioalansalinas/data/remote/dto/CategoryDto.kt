package com.example.ordinarioalansalinas.data.remote.dto

data class CategoryDto(
    val id: String,
    val name: String,
    val description: String?,
    val isActive: Boolean,
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "name" to name,
        "description" to description,
        "isActive" to isActive,
    )
}
