package com.nsp.dashboard.organization.domain

import jakarta.persistence.*
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Entity
@Table(name = "sectors")
class Sector(
    @Id val id: UUID,
    @Column(nullable = false, length = 120) var name: String,
    @Column(nullable = false) var active: Boolean = true,
    @Column(name = "created_at", nullable = false) val createdAt: Instant,
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant,
    @Column(name = "created_by") val createdBy: UUID? = null,
) {
    fun rename(value: String, now: Instant) {
        name = OrganizationNames.validate(value)
        updatedAt = now.truncatedTo(ChronoUnit.MICROS)
    }
    fun changeActive(value: Boolean, now: Instant) { active = value; updatedAt = now.truncatedTo(ChronoUnit.MICROS) }
    companion object {
        fun create(name: String, now: Instant, createdBy: UUID?): Sector {
            val normalized = OrganizationNames.validate(name)
            // PostgreSQL timestamptz tem precisão de microssegundos; POST e GET devem concordar.
            val timestamp = now.truncatedTo(ChronoUnit.MICROS)
            return Sector(id = UUID.randomUUID(), name = normalized, createdAt = timestamp, updatedAt = timestamp, createdBy = createdBy)
        }
    }
}
