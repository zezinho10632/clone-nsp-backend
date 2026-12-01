package com.nsp.dashboard.indicators.usecase.query

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** Snapshot público para reporting/files, sem expor entidades ou repositórios. */
data class IndicatorLaunchReference(
    val id: UUID, val periodId: UUID, val sectorId: UUID, val month: Int, val year: Int,
    val values: Map<String, Double?>, val createdBy: UUID?, val createdAt: Instant?, val updatedAt: Instant?,
)

@Component
@Transactional(readOnly = true)
class ReadIndicatorLaunchesQuery(private val records: IndicatorRepositoryPort, private val organization: OrganizationLookupPort) {
    fun byPeriods(kind: IndicatorKind, periods: List<com.nsp.dashboard.organization.usecase.port.PeriodReference>): List<IndicatorLaunchReference> {
        val index = periods.associateBy { it.id }
        return records.findByPeriods(kind, index.keys.toList()).map {
            val p = index.getValue(requireNotNull(it.periodId))
            reference(it, p.month, p.year)
        }
    }
    fun byPeriod(kind: IndicatorKind, periodId: UUID): IndicatorLaunchReference? {
        val period = organization.resolvePeriod(periodId)
        return records.findByPeriod(kind, periodId)?.let { reference(it, period.month, period.year) }
    }
    fun bySectorAndYear(kind: IndicatorKind, sectorId: UUID, year: Int): List<IndicatorLaunchReference> {
        val periods = organization.listPeriods(sectorId, year).associateBy { it.id }
        return records.findByPeriods(kind, periods.keys.toList()).map { reference(it, periods.getValue(it.periodId).month, year) }.sortedBy { it.month }
    }
    /** A competência é do monitoramento aprovado (o lançamento do mês veio do cálculo, não de digitação ou planilha). */
    fun monitoringOwned(periodId: UUID): Boolean = records.isMonitoringOwned(periodId)
    private fun reference(r: IndicatorRecord, month: Int, year: Int) = IndicatorLaunchReference(r.id, r.periodId, r.sectorId, month, year, r.values().toMap(), r.createdBy, r.createdAt, r.updatedAt)
}
