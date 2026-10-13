package com.nsp.dashboard.notifications.domain

import java.time.Instant
import java.util.UUID

data class NotificationGrowthRate(
    override val id: UUID,
    override val sectorId: UUID,
    override val year: Int,
    val growthPercentage: Double,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : NotificationRecord {
    override val periodId: UUID? get() = null
    init { NotificationValues.validate(values()); NotificationValues.validateYear(year) }
    override fun values(): Map<String, Any> = linkedMapOf("growthPercentage" to growthPercentage)
}
