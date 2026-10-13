package com.nsp.dashboard.identity.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("id", "name", "description", "active")
data class PermissionResponse(
    val id: UUID,
    val name: String,
    val description: String,
    val active: Boolean,
)
