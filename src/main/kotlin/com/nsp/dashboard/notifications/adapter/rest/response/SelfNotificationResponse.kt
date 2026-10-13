package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "notificationQuantity", "notificationPercentage", "createdBy", "createdAt", "updatedAt")
data class SelfNotificationResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val notificationQuantity: Int,
    val notificationPercentage: Double,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
