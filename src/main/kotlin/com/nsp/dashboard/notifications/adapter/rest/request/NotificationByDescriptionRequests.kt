package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateNotificationByDescriptionRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:NotBlank(message = "não deve estar em branco")
    val description: String,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val descriptionQuantity: Int,
)

data class UpdateNotificationByDescriptionRequest(
    @field:Pattern(regexp = "(?s).*\\S.*", message = "não deve estar em branco")
    val description: String? = null,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val descriptionQuantity: Int? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class NotificationByDescriptionBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateNotificationByDescriptionRequest>)
