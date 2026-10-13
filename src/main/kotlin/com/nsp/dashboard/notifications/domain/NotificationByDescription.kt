package com.nsp.dashboard.notifications.domain

import java.time.Instant
import java.util.UUID

data class NotificationByDescription(
    override val id: UUID,
    override val periodId: UUID,
    override val sectorId: UUID,
    val description: String,
    val descriptionQuantity: Int,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : NotificationRecord {
    override val year: Int? get() = null
    init { NotificationValues.validate(values()) }
    override fun values(): Map<String, Any> = linkedMapOf("description" to description, "descriptionQuantity" to descriptionQuantity)
}
