package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import com.nsp.dashboard.notifications.usecase.command.NotificationItemStatus

@JsonPropertyOrder("total", "created", "updated", "duplicates", "items")
data class NotificationBatchResponse(val total: Int, val created: Int, val updated: Int, val duplicates: Int, val items: List<NotificationBatchItemResponse>)
@JsonPropertyOrder("index", "status", "data", "message")
data class NotificationBatchItemResponse(val index: Int, val status: NotificationItemStatus,
    @field:io.swagger.v3.oas.annotations.media.Schema(oneOf = [NotificationTotalResponse::class, NotificationByClassificationResponse::class,
        NotificationByDescriptionResponse::class, NotificationByProfessionalCategoryResponse::class, SelfNotificationResponse::class,
        AdverseEventResponse::class, NotificationGrowthRateResponse::class])
    val data: Any, val message: String? = null)
