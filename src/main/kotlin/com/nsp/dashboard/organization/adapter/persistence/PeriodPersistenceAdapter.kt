package com.nsp.dashboard.organization.adapter.persistence

import com.nsp.dashboard.organization.domain.Period
import com.nsp.dashboard.organization.usecase.port.PeriodRepositoryPort
import jakarta.persistence.EntityManager
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import java.util.UUID

interface PeriodJpaRepository : JpaRepository<Period, UUID>, JpaSpecificationExecutor<Period> {
    fun findBySectorIdAndYearOrderByMonthAsc(sectorId: UUID, year: Int): List<Period>
}

@Component
class PeriodPersistenceAdapter(private val repository: PeriodJpaRepository, private val entityManager: EntityManager) : PeriodRepositoryPort {
    override fun findByIdForUpdate(id: UUID): Period? = entityManager.find(Period::class.java, id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    override fun findById(id: UUID) = repository.findByIdOrNull(id)
    override fun findAll(sectorIds: List<UUID>?, year: Int?, pageable: Pageable): Page<Period> =
        repository.findAll(Specification { root, _, cb ->
            val filters = mutableListOf<jakarta.persistence.criteria.Predicate>()
            sectorIds?.let { filters.add(root.get<UUID>("sectorId").`in`(it)) }
            year?.let { filters.add(cb.equal(root.get<Int>("year"), it)) }
            cb.and(*filters.toTypedArray())
        }, pageable)
    override fun findByYears(years: List<Int>, sectorId: UUID?): List<Period> =
        repository.findAll(Specification { root, _, cb ->
            val yearFilter = root.get<Int>("year").`in`(years)
            if (sectorId == null) yearFilter else cb.and(yearFilter, cb.equal(root.get<UUID>("sectorId"), sectorId))
        })
    override fun findBySectorAndYear(sectorId: UUID, year: Int) = repository.findBySectorIdAndYearOrderByMonthAsc(sectorId, year)
    override fun save(period: Period): Period = repository.saveAndFlush(period)
    override fun insertIfAbsent(period: Period): Boolean = entityManager.createNativeQuery("""
        INSERT INTO periods (id, sector_id, month, year, status, active, created_at, updated_at)
        VALUES (:id, :sectorId, :month, :year, 'OPEN', true, :createdAt, :updatedAt)
        ON CONFLICT (sector_id, month, year) DO NOTHING
    """).setParameter("id", period.id).setParameter("sectorId", period.sectorId)
        .setParameter("month", period.month).setParameter("year", period.year)
        .setParameter("createdAt", period.createdAt).setParameter("updatedAt", period.updatedAt)
        .executeUpdate() == 1
}
