package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.reporting.domain.policy.IndicatorCalculationPolicy
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

enum class MonthlyReportKind(val key: String, val indicator: IndicatorKind? = null, val notification: NotificationKind? = null, val collection: Boolean = false) {
    COMPLIANCE("complianceIndicator", indicator = IndicatorKind.COMPLIANCE),
    FALL_RISK("fallRisk", indicator = IndicatorKind.FALL_RISK),
    PRESSURE_INJURY("pressureInjuryRisk", indicator = IndicatorKind.PRESSURE_INJURY),
    TOTAL("notification", notification = NotificationKind.TOTAL),
    CLASSIFICATION("notifications", notification = NotificationKind.CLASSIFICATION, collection = true),
    DESCRIPTION("notifications", notification = NotificationKind.DESCRIPTION, collection = true),
    PROFESSIONAL_CATEGORY("notifications", notification = NotificationKind.PROFESSIONAL_CATEGORY, collection = true),
    SELF("selfNotification", notification = NotificationKind.SELF)
}
data class MonthlyReport(val sectorId: UUID, val sectorName: String, val year: Int, val data: Map<String, Map<String, Any?>>)
@Component
class GetMonthlyReportQuery(private val snapshots: ReadReportingSnapshotQuery) {
    @Transactional(readOnly = true)
    fun execute(kind: MonthlyReportKind, sectorId: UUID, year: Int): MonthlyReport {
        if (year !in 2000..2100) throw ReportingBadRequest() // não observado: mesma faixa do dashboard.
        val snapshot = snapshots.execute(listOf(year), sectorId)
        val periods = snapshot.periods.associateBy { it.month }
        val months = (1..12).associate { month ->
            val periodId = periods[month]?.id
            val value: Any? = if (kind.indicator != null) {
                snapshot.indicators.getValue(kind.indicator)[periodId]?.let { r ->
                    linkedMapOf<String, Any?>("id" to r.id, "periodId" to r.periodId, "sectorId" to r.sectorId).apply {
                        putAll(IndicatorCalculationPolicy().recorded(r.values))
                        put("createdBy", r.createdBy); put("createdAt", r.createdAt); put("updatedAt", r.updatedAt)
                    }
                }
            } else {
                val records = snapshot.notifications.getValue(requireNotNull(kind.notification))[periodId].orEmpty().map { r ->
                    linkedMapOf<String, Any?>("id" to r.id, "periodId" to r.periodId, "sectorId" to r.sectorId).apply {
                        putAll(snapshot.notificationValues(kind.notification, r))
                        put("createdBy", r.createdBy); put("createdAt", r.createdAt); put("updatedAt", r.updatedAt)
                    }
                }
                if (kind.collection) records else records.singleOrNull()
            }
            month.toString() to linkedMapOf("month" to month, kind.key to value)
        }
        return MonthlyReport(sectorId, snapshot.sectors.single().name, year, months)
    }
}
