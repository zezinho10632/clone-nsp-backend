package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateNotificationTotalRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val totalQuantity: Int,
)

data class UpdateNotificationTotalRequest(
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val totalQuantity: Int? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class NotificationTotalBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateNotificationTotalRequest>)
