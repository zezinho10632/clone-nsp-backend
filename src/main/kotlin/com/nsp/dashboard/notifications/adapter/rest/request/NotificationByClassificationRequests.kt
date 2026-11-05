package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateNotificationByClassificationRequest(
    val periodId: UUID,
    val sectorId: UUID,
    val classificationId: UUID,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantity: Int,
)

data class UpdateNotificationByClassificationRequest(
    val classificationId: UUID? = null,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantity: Int? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class NotificationByClassificationBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateNotificationByClassificationRequest>)
