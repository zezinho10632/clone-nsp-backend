package com.nsp.dashboard.audit.usecase.query

import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.usecase.port.AuditLogFilters
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class ListAuditLogsQuery(private val entries: AuditLogRepositoryPort) {
    // não observado: UUID desempata instantes iguais para manter a paginação determinística.
    @Transactional(readOnly = true)
    fun execute(filters: AuditLogFilters, pageable: Pageable): Page<AuditLog> =
        entries.findAll(filters, PageRequest.of(pageable.pageNumber, pageable.pageSize, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
}
