package com.nsp.dashboard.notifications.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.util.UUID
import tools.jackson.databind.annotation.JsonDeserialize

data class CreateNotificationByProfessionalCategoryRequest(
    val periodId: UUID,
    val sectorId: UUID,
    val professionalCategoryId: UUID,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantity: Int,
)

data class UpdateNotificationByProfessionalCategoryRequest(
    val professionalCategoryId: UUID? = null,
    @field:Min(0, message = "deve ser maior ou igual a zero")
    @field:JsonDeserialize(using = NotificationIntegerDeserializer::class)
    val quantity: Int? = null,
    val baseUpdatedAt: java.time.Instant? = null,
)

data class NotificationByProfessionalCategoryBatchRequest(@field:Valid @field:NotEmpty(message = "não deve estar vazio") val items: List<CreateNotificationByProfessionalCategoryRequest>)
