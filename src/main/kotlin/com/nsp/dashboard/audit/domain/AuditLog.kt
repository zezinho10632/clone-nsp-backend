package com.nsp.dashboard.audit.domain

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

/** Snapshots sem FKs: a trilha sobrevive à exclusão dos recursos e do autor. */
@Entity
@Table(name = "audit_logs")
class AuditLog(
    @Id
    @Column(name = "id", nullable = false) val id: UUID,
    @Column(name = "user_id", nullable = false) val userId: UUID,
    @Column(name = "user_email", nullable = false) val userEmail: String,
    @Column(name = "user_name", nullable = false) val userName: String,
    @Column(name = "period_month", nullable = true) val periodMonth: Int?,
    @Column(name = "period_year", nullable = true) val periodYear: Int?,
    @Column(name = "sector_name", nullable = true) val sectorName: String?,
    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false) val action: AuditAction,
    @Column(name = "resource", nullable = false) val resource: String,
    @Column(name = "details", nullable = false) val details: String,
    @Column(name = "created_at", nullable = false) val createdAt: Instant,
) {
    init {
        require(periodMonth == null || periodMonth in 1..12)
        require(periodYear == null || periodYear in 2000..2100)
        require(resource.isNotBlank())
        require(details.isNotBlank())
    }

    companion object {
        // Proteção adicional para callers futuros; o e-mail do autor permanece no snapshot.
        fun redactUserDetails(resource: String, details: String): String =
            if (resource == "User") EMAIL.replace(details, "[email]") else details

        private val EMAIL = Regex("""[\w.!#$%&'*+/=?^`{|}~-]+@[\w.-]+""")
    }
}
