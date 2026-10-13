package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.reporting.domain.policy.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ConsistencyAuditRow(val sectorId: UUID, val sectorName: String, val month: Int, val periodId: UUID?, val periodStatus: String?, val assessment: AuditAssessment)
data class ConsistencyAuditSummary(val fullyCompliantSectors: Int, val reconciledBases: Int, val aggregateDeficit: Long, val aggregateExcess: Long)
data class ConsistencyAudit(val year: Int, val summary: ConsistencyAuditSummary, val rows: List<ConsistencyAuditRow>)
@Component
class GetNotificationConsistencyAuditQuery(private val snapshots: ReadReportingSnapshotQuery) {
    @Transactional(readOnly = true)
    fun execute(year: Int): ConsistencyAudit {
        if (year !in 2000..2100) throw ReportingBadRequest() // não observado: mesma faixa do dashboard.
        val snapshot = snapshots.execute(listOf(year), null)
        val periods = snapshot.periods.associateBy { it.sector.id to it.month }
        val policy = NotificationConsistencyPolicy()
        val rows = snapshot.sectors.sortedBy { it.name }.flatMap { sector -> (1..12).map { month ->
            val period = periods[sector.id to month]
            fun sum(kind: NotificationKind, field: String): Long? = snapshot.notifications.getValue(kind)[period?.id]?.takeIf { it.isNotEmpty() }
                ?.sumOf { (it.values.getValue(field) as Number).toLong() }
            val assessment = policy.assess(period != null, sum(NotificationKind.TOTAL, "totalQuantity"), mapOf(
                ComparisonType.DESCRIPTION to sum(NotificationKind.DESCRIPTION, "descriptionQuantity"),
                ComparisonType.CLASSIFICATION to sum(NotificationKind.CLASSIFICATION, "quantity"),
                ComparisonType.PROFESSIONAL_CATEGORY to sum(NotificationKind.PROFESSIONAL_CATEGORY, "quantity")))
            ConsistencyAuditRow(sector.id, sector.name, month, period?.id, period?.status?.name, assessment)
        } }
        return ConsistencyAudit(year, ConsistencyAuditSummary(
            rows.groupBy { it.sectorId }.count { (_, r) -> r.all { it.assessment.status == ConsistencyStatus.CONFORME } },
            rows.sumOf { it.assessment.reconciledBases }, rows.sumOf { it.assessment.deficit }, rows.sumOf { it.assessment.excess }), rows)
    }
}
