package com.nsp.dashboard.notifications.usecase.query

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class AdverseEventReport(val sectorId: UUID, val sectorName: String, val year: Int, val months: Map<Int, NotificationRecord?>)
@Component
@Transactional(readOnly = true)
class ReadAdverseEventReportQuery(private val records: NotificationRepositoryPort, private val organization: OrganizationLookupPort) {
    fun execute(sectorId: UUID, year: Int): AdverseEventReport {
        val sector = organization.resolveSector(sectorId)
        val periods = organization.listPeriods(sectorId, year).associateBy { it.month }
        val records = records.findByPeriods(NotificationKind.ADVERSE, periods.values.map { it.id }).associateBy { it.periodId }
        return AdverseEventReport(sectorId, sector.name, year, (1..12).associateWith { records[periods[it]?.id] })
    }
}
