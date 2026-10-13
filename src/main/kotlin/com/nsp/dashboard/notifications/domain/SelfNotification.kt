package com.nsp.dashboard.notifications.domain

import java.time.Instant
import java.util.UUID

data class SelfNotification(
    override val id: UUID,
    override val periodId: UUID,
    override val sectorId: UUID,
    val notificationQuantity: Int,
    val notificationPercentage: Double,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : NotificationRecord {
    override val year: Int? get() = null
    init { NotificationValues.validate(values()) }
    override fun values(): Map<String, Any> = linkedMapOf("notificationQuantity" to notificationQuantity, "notificationPercentage" to notificationPercentage)
}
