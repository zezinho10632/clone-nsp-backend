package com.nsp.dashboard.organization.domain

import jakarta.persistence.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class PeriodStatus { OPEN, CLOSED }

@Entity
@Table(name = "periods")
class Period(
    @Id val id: UUID,
    @Column(name = "sector_id", nullable = false) val sectorId: UUID,
    @Column(nullable = false) val month: Int,
    @Column(nullable = false) val year: Int,
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) var status: PeriodStatus = PeriodStatus.OPEN,
    @Column(nullable = false) val active: Boolean = true,
    @Column(name = "created_at", nullable = false) val createdAt: Instant,
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant,
) {
    init { require(month in 1..12); require(year in 2000..2100) }
    fun changeStatus(value: PeriodStatus, now: Instant) { status = value; updatedAt = now.truncatedTo(ChronoUnit.MICROS) }
    companion object {
        fun create(sectorId: UUID, month: Int, year: Int, now: Instant): Period {
            val timestamp = now.truncatedTo(ChronoUnit.MICROS)
            return Period(UUID.randomUUID(), sectorId, month, year, createdAt = timestamp, updatedAt = timestamp)
        }
    }
}
