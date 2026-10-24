package com.nsp.dashboard.indicators.usecase.query

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.domain.RiskLevels
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class RiskSumIssue(val recordId: UUID, val periodId: UUID, val sectorId: UUID, val sectorName: String, val year: Int, val month: Int, val sum: Double)

/** Lançamentos de risco cujos níveis não somam 100%, para a equipe conferir. Só lê. */
@Component
@Transactional(readOnly = true)
class ListRiskSumIssuesQuery(private val records: IndicatorRepositoryPort, private val organization: OrganizationLookupPort) {
    fun execute(kind: IndicatorKind): List<RiskSumIssue> = records.findAll(kind).filterNot { RiskLevels.closes(kind, it.values()) }.map {
        val period = organization.resolvePeriod(it.periodId)
        RiskSumIssue(it.id, it.periodId, it.sectorId, period.sector.name, period.year, period.month, Math.round(RiskLevels.sum(kind, it.values()) * 10) / 10.0)
    }.sortedWith(compareByDescending<RiskSumIssue> { it.year }.thenByDescending { it.month }.thenBy { it.sectorName })
}
