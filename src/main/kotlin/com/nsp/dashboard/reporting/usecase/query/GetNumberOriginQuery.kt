package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.query.GetLastEditQuery
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.IndicatorLaunchReference
import com.nsp.dashboard.indicators.usecase.query.ReadIndicatorLaunchesQuery
import com.nsp.dashboard.monitoring.usecase.query.GetMonitoringApprovalQuery
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

enum class NumberOriginKind {
    /** Veio do monitoramento da unidade (cálculo dos lançamentos); `approvedBy`/`approvedAt` vazios = corrigido depois e aguardando nova aprovação. */
    MONITORING,
    /** Veio da planilha mensal carregada. */
    SPREADSHEET,
    /** Lançado ou corrigido em Indicadores. */
    MANUAL,
    /** Há lançamento, mas nada gravado diz de onde veio. Nunca se adivinha. */
    NOT_RECORDED,
    /** Nenhum lançamento da unidade neste mês. */
    NO_DATA,
}

data class NumberOriginMonth(val competence: String, val month: Int, val kind: NumberOriginKind, val byName: String?, val at: Instant?,
    val responsibleName: String? = null, val approvedByName: String? = null, val approvedAt: Instant? = null, val lastChangeAt: Instant? = null)

/**
 * "De onde vem este número" (Dashboard, 01/12/2026): para cada mês, diz como o indicador da unidade chegou ao sistema, lendo só o que já está
 * gravado: o monitoramento aprovado (`indicator_monitoring_sources` + aprovação), a trilha de auditoria dos lançamentos e da planilha mensal e a
 * data da última alteração do registro. Consulta só de leitura, sem permissão extra além de ver o Dashboard: o assistente reaproveita este use case.
 */
@Component
class GetNumberOriginQuery(
    private val organization: OrganizationLookupPort, private val indicators: ReadIndicatorLaunchesQuery,
    private val monitoring: GetMonitoringApprovalQuery, private val lastEdit: GetLastEditQuery,
) {
    @Transactional(readOnly = true)
    fun execute(sectorId: UUID, year: Int, from: Int, to: Int): List<NumberOriginMonth> {
        if (year !in 2000..2100 || from !in 1..12 || to !in 1..12 || from > to) throw ReportingBadRequest()
        organization.resolveSector(sectorId)
        val records = IndicatorKind.entries.flatMap { indicators.bySectorAndYear(it, sectorId, year) }.groupBy { it.month }
        return (from..to).map { month -> month(sectorId, year, month, records[month].orEmpty()) }
    }

    private fun month(sectorId: UUID, year: Int, month: Int, records: List<IndicatorLaunchReference>): NumberOriginMonth {
        val competence = "%04d-%02d".format(year, month)
        if (records.isEmpty()) return NumberOriginMonth(competence, month, NumberOriginKind.NO_DATA, null, null)
        val changedAt = records.mapNotNull { it.updatedAt }.maxOrNull()
        if (records.any { indicators.monitoringOwned(it.periodId) }) {
            val approval = monitoring.execute(competence, sectorId)
            return NumberOriginMonth(competence, month, NumberOriginKind.MONITORING, approval?.sentByName, approval?.sentAt, approval?.responsibleName,
                approval?.approvedByName, approval?.approvedAt, changedAt)
        }
        val audit = lastEdit.execute("indicator-origin", sectorId, year, month)
        // A trilha precisa alcançar a última alteração do registro; se o registro mudou depois dela, a origem não está registrada.
        if (audit == null || (changedAt != null && Duration.between(audit.createdAt, changedAt) > tolerance))
            return NumberOriginMonth(competence, month, NumberOriginKind.NOT_RECORDED, null, null, lastChangeAt = changedAt)
        val spreadsheet = audit.resource == "SpreadsheetImport" || audit.action == AuditAction.UPSERT_BATCH && audit.sectorName == null
        return NumberOriginMonth(competence, month, if (spreadsheet) NumberOriginKind.SPREADSHEET else NumberOriginKind.MANUAL, audit.userName, audit.createdAt, lastChangeAt = changedAt)
    }

    private companion object { val tolerance: Duration = Duration.ofMinutes(2) }
}
