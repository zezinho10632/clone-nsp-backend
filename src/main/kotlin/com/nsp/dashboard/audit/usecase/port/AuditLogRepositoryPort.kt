package com.nsp.dashboard.audit.usecase.port

import com.nsp.dashboard.audit.domain.AuditLog
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

data class AuditLogFilters(
    val action: String? = null,
    val resource: String? = null,
    val userEmail: String? = null,
    val sectorName: String? = null,
    val month: Int? = null,
    val year: Int? = null,
)

interface AuditLogRepositoryPort {
    fun append(entry: AuditLog): AuditLog
    fun findAll(filters: AuditLogFilters, pageable: Pageable): Page<AuditLog>
    /** Registro mais recente dos recursos no setor e ano (e mês, se informado); lote sem setor também conta. */
    fun latest(resources: Set<String>, sectorName: String, year: Int, month: Int?): AuditLog?
}
