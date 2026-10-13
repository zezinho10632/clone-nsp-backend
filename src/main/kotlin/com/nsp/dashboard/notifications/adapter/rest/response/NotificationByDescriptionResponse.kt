package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "description", "descriptionQuantity", "createdBy", "createdAt", "updatedAt")
data class NotificationByDescriptionResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val description: String,
    val descriptionQuantity: Int,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
