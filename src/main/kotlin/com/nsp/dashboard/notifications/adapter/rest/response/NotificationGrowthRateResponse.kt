package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "sectorId", "year", "growthPercentage", "createdBy", "createdAt", "updatedAt")
data class NotificationGrowthRateResponse(
    val id: UUID,
    val sectorId: UUID,
    val year: Int,
    val growthPercentage: Double,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
