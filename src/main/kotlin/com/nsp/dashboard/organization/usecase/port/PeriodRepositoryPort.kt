package com.nsp.dashboard.organization.usecase.port

import com.nsp.dashboard.organization.domain.Period
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.util.UUID

interface PeriodRepositoryPort {
    fun findById(id: UUID): Period?
    fun findByIdForUpdate(id: UUID): Period?
    fun findAll(sectorIds: List<UUID>?, year: Int?, pageable: Pageable): Page<Period>
    fun findByYears(years: List<Int>, sectorId: UUID?): List<Period>
    fun findBySectorAndYear(sectorId: UUID, year: Int): List<Period>
    /** Retorna false quando a chave natural já existe, inclusive sob concorrência. */
    fun insertIfAbsent(period: Period): Boolean
    fun save(period: Period): Period
}
