package com.nsp.dashboard.organization.usecase.query

import com.nsp.dashboard.organization.domain.Period
import com.nsp.dashboard.organization.usecase.port.*
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class PeriodsPage(val page: Page<Period>, val sectorNames: Map<UUID, String>, val flat: Boolean = false)

@Component
class ListPeriodsQuery(private val periods: PeriodRepositoryPort, private val sectors: SectorRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(sectorIds: List<UUID>?, year: Int?, pageable: Pageable, sectorId: UUID? = null): PeriodsPage {
        // não observado: filtros simultâneos se intersectam; nunca ampliam o escopo solicitado.
        val selected = if (sectorId == null) sectorIds else listOf(sectorId).filter { sectorIds == null || it in sectorIds }
        val page = periods.findAll(selected, year, pageable)
        val names = sectors.listAll().associate { it.id to it.name }
        return PeriodsPage(page, names, selected != null)
    }
}
