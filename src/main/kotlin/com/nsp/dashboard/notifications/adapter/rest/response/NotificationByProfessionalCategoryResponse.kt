package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "professionalCategoryId", "professionalCategory", "professionalQuantity", "createdBy", "createdAt", "updatedAt")
data class NotificationByProfessionalCategoryResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val professionalCategoryId: UUID,
    val professionalCategory: String,
    val professionalQuantity: Int,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
