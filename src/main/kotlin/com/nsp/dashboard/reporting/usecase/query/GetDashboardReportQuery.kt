package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class DashboardReport(val year: Int, val sectorId: UUID?, val periods: List<Map<String, Any?>>)
@Component
class GetDashboardReportQuery(private val snapshots: ReadReportingSnapshotQuery) {
    @Transactional(readOnly = true)
    fun execute(years: List<Int>, sectorId: UUID?): List<DashboardReport> {
        if (years.isEmpty() || years.size > 2 || years.distinct().size != years.size || years.any { it !in 2000..2100 }) throw ReportingBadRequest()
        val snapshot = snapshots.execute(years, sectorId)
        return years.map { year ->
            val byMonth = snapshot.periods.filter { it.year == year }.groupBy { it.month }
            // não observado: setor geral tem sectorId null; competência ausente tem status null.
            DashboardReport(year, sectorId, (1..12).map { snapshot.dashboardPeriod(it, byMonth[it].orEmpty(), sectorId == null) })
        }
    }
}
