package com.nsp.dashboard.organization.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "name", "active", "createdAt", "updatedAt")
data class ProfessionalCategoryResponse(
    val id: UUID,
    val name: String,
    val active: Boolean,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
