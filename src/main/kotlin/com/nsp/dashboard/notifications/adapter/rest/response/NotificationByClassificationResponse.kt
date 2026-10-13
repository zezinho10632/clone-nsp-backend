package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "classificationId", "classificationName", "classificationQuantity", "createdBy", "createdAt", "updatedAt")
data class NotificationByClassificationResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val classificationId: UUID,
    val classificationName: String,
    val classificationQuantity: Int,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
