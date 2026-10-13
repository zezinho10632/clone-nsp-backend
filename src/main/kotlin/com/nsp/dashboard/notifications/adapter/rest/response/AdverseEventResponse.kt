package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "quantityCases", "quantityNotifications", "createdAt", "updatedAt")
data class AdverseEventResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val quantityCases: Int,
    val quantityNotifications: Int,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
