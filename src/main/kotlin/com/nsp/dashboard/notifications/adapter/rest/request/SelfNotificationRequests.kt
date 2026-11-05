package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateSelfNotificationRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val notificationQuantity: Int,
    @field:DecimalMin("0.0", message = "deve ser maior ou igual a 0.0")
    @field:DecimalMax("100.0", message = "deve ser menor ou igual a 100.0")
    @field:FiniteNumber
    val notificationPercentage: Double,
)

data class UpdateSelfNotificationRequest(
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val notificationQuantity: Int? = null,
    @field:DecimalMin("0.0", message = "deve ser maior ou igual a 0.0")
    @field:DecimalMax("100.0", message = "deve ser menor ou igual a 100.0")
    @field:FiniteNumber
    val notificationPercentage: Double? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class SelfNotificationBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateSelfNotificationRequest>)
