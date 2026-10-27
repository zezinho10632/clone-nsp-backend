package com.nsp.dashboard.identity.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import com.nsp.dashboard.identity.domain.Role
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "name", "email", "role", "active", "createdAt", "updatedAt", "createdBy", "profileImageUrl", "screens")
data class CurrentUserResponse(
    val id: UUID,
    val name: String,
    val email: String,
    val role: Role,
    val active: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val createdBy: UUID?,
    val profileImageUrl: String?,
    val lastAccessAt: Instant?,
    val screens: Set<String>,
)
