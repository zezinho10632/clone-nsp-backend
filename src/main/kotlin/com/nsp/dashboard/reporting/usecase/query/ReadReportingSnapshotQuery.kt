package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.*
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.query.*
import com.nsp.dashboard.organization.usecase.port.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ReportingSnapshot(val sectors: List<SectorReference>, val periods: List<PeriodReference>,
    val indicators: Map<IndicatorKind, Map<UUID, IndicatorLaunchReference>>,
    val notifications: Map<NotificationKind, Map<UUID?, List<NotificationLaunchReference>>>,
    val classifications: Map<UUID, String>, val categories: Map<UUID, String>)

/** Quantidade fixa de consultas, independente de setores, meses e anos. */
@Component
class ReadReportingSnapshotQuery(private val organization: OrganizationLookupPort,
    private val indicators: ReadIndicatorLaunchesQuery, private val notifications: ReadNotificationLaunchesQuery) {
    @Transactional(readOnly = true)
    fun execute(years: List<Int>, sectorId: UUID?): ReportingSnapshot {
        val sectors = sectorId?.let { listOf(organization.resolveSector(it)) } ?: organization.listSectors()
        val periods = organization.listPeriods(years, sectorId)
        return ReportingSnapshot(sectors, periods,
            IndicatorKind.entries.associateWith { indicators.byPeriods(it, periods).associateBy { r -> r.periodId } },
            NotificationKind.entries.filter { it != NotificationKind.GROWTH }.associateWith {
                notifications.byPeriods(it, periods).groupBy { r -> r.periodId }
            }, organization.listClassifications().associate { it.id to it.name },
            organization.listProfessionalCategories().associate { it.id to it.name })
    }
}
