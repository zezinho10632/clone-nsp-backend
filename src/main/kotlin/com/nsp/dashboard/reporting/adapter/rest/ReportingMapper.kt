package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.adapter.rest.response.*
import com.nsp.dashboard.reporting.usecase.query.*

object ReportingMapper {
    fun toResponse(r: DashboardReport) = DashboardReportResponse(r.year, r.sectorId, r.periods)
    fun toResponse(r: MonthlyReport) = MonthlyReportResponse(r.sectorId, r.sectorName, r.year, r.data)
    fun toResponse(r: ConsistencyAudit) = ConsistencyAuditResponse(r.year,
        linkedMapOf("fullyCompliantSectors" to r.summary.fullyCompliantSectors, "reconciledBases" to r.summary.reconciledBases,
            "aggregateDeficit" to r.summary.aggregateDeficit, "aggregateExcess" to r.summary.aggregateExcess), r.rows.map { row ->
            val a = row.assessment
            linkedMapOf("sectorId" to row.sectorId, "sectorName" to row.sectorName, "month" to row.month,
                "periodId" to row.periodId, "periodStatus" to row.periodStatus,
                "expected" to linkedMapOf("state" to a.expected.state, "value" to a.expected.value),
                "comparisons" to a.comparisons.map { c -> linkedMapOf("type" to c.type, "label" to c.label, "state" to c.state,
                    "expected" to c.expected, "filled" to c.filled, "difference" to c.difference, "deficit" to c.deficit,
                    "excess" to c.excess, "coverage" to c.coverage, "reconciled" to c.reconciled, "situation" to c.situation) },
                "reconciledBases" to a.reconciledBases, "divergentBases" to a.divergentBases, "deficit" to a.deficit,
                "excess" to a.excess, "conformity" to a.conformity, "status" to a.status)
        })
}
