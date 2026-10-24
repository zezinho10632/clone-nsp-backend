package com.nsp.dashboard.audit.adapter.persistence

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.usecase.port.AuditLogFilters
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Component
import java.util.Locale
import java.util.UUID

interface AuditLogJpaRepository : JpaRepository<AuditLog, UUID>, JpaSpecificationExecutor<AuditLog>

@Component
class AuditLogPersistenceAdapter(private val repository: AuditLogJpaRepository) : AuditLogRepositoryPort {
    override fun append(entry: AuditLog): AuditLog = repository.saveAndFlush(entry)

    override fun findAll(filters: AuditLogFilters, pageable: Pageable): Page<AuditLog> = repository.findAll(
        Specification { root, _, cb ->
            val predicates = mutableListOf<jakarta.persistence.criteria.Predicate>()
            filters.action?.let { value ->
                // não observado: ação desconhecida retorna uma página vazia.
                val action = AuditAction.entries.find { it.name == value }
                predicates.add(if (action == null) cb.disjunction() else cb.equal(root.get<AuditAction>("action"), action))
            }
            filters.resource?.let { predicates.add(cb.equal(root.get<String>("resource"), it)) }
            filters.userEmail?.let { predicates.add(cb.equal(root.get<String>("userEmail"), it.trim().lowercase(Locale.ROOT))) }
            // não observado: os filtros corrigidos usam igualdade, sem busca parcial implícita.
            filters.sectorName?.let { predicates.add(cb.equal(root.get<String>("sectorName"), it)) }
            filters.month?.let { predicates.add(cb.equal(root.get<Int>("periodMonth"), it)) }
            filters.year?.let { predicates.add(cb.equal(root.get<Int>("periodYear"), it)) }
            cb.and(*predicates.toTypedArray())
        }, pageable,
    )

    override fun latest(resources: Set<String>, sectorName: String, year: Int, month: Int?): AuditLog? = repository.findAll(
        Specification { root, _, cb ->
            val batch = root.get<AuditAction>("action").`in`(AuditAction.UPSERT_BATCH, AuditAction.INSERT_BATCH, AuditAction.BATCH_CREATE)
            val predicates = mutableListOf(root.get<String>("resource").`in`(resources), cb.equal(root.get<Int>("periodYear"), year),
                cb.or(cb.equal(root.get<String>("sectorName"), sectorName), cb.and(cb.isNull(root.get<String>("sectorName")), batch)))
            month?.let { predicates.add(cb.equal(root.get<Int>("periodMonth"), it)) }
            cb.and(*predicates.toTypedArray())
        }, org.springframework.data.domain.PageRequest.of(0, 1, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"), org.springframework.data.domain.Sort.Order.desc("id"))),
    ).content.firstOrNull()
}
