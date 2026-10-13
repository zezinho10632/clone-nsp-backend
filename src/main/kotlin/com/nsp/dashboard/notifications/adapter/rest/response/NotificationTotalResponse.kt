package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "totalQuantity", "createdBy", "createdAt", "updatedAt")
data class NotificationTotalResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val totalQuantity: Int,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
