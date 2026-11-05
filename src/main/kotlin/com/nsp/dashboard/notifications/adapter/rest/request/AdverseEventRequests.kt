package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateAdverseEventRequest(
    val periodId: UUID,
    val sectorId: UUID,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantityCases: Int,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantityNotifications: Int,
)

data class UpdateAdverseEventRequest(
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantityCases: Int? = null,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantityNotifications: Int? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class AdverseEventBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateAdverseEventRequest>)
