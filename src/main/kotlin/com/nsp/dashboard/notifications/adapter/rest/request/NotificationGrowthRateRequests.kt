package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateNotificationGrowthRateRequest(
    val sectorId: UUID,
    @field:Min(2000, message = "deve ser maior ou igual a 2000")
    @field:Max(2100, message = "deve ser menor ou igual a 2100")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val year: Int,
    @field:FiniteNumber
    val growthPercentage: Double,
)

data class UpdateNotificationGrowthRateRequest(
    @field:FiniteNumber
    val growthPercentage: Double? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class NotificationGrowthRateBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateNotificationGrowthRateRequest>)
