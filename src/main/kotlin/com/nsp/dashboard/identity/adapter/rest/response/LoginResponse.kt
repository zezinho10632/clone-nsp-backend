package com.nsp.dashboard.identity.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import com.nsp.dashboard.identity.domain.Role
import java.util.UUID

/** Os 8 campos observados em `POST /auth/login`, nesta ordem. */
@JsonPropertyOrder("token", "refreshToken", "type", "userId", "name", "email", "role", "profileImageUrl")
data class LoginResponse(
    val token: String,
    val refreshToken: String,
    val type: String,
    val userId: UUID,
    val name: String,
    val email: String,
    val role: Role,
    val profileImageUrl: String?,
)
