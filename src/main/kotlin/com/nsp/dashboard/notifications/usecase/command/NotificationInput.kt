package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.NotificationRecord
import java.util.UUID

data class NotificationInput(val sectorId: UUID, val periodId: UUID? = null, val year: Int? = null, val values: Map<String, Any>)
enum class NotificationItemStatus { CREATED, UPDATED, DUPLICATE }
data class NotificationBatchItem(val index: Int, val status: NotificationItemStatus, val data: NotificationRecord)
data class NotificationBatchResult(val total: Int, val created: Int, val updated: Int, val duplicates: Int, val items: List<NotificationBatchItem>)
