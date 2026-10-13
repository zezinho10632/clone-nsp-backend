package com.nsp.dashboard.organization.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import com.nsp.dashboard.organization.domain.PeriodStatus
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "sectorId", "month", "year", "active", "status", "createdAt", "updatedAt", "sectorName")
data class PeriodResponse(
    val id: UUID, val sectorId: UUID, val month: Int, val year: Int, val active: Boolean,
    val status: PeriodStatus, val createdAt: Instant?, val updatedAt: Instant?, val sectorName: String?,
)
