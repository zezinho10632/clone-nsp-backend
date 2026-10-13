package com.nsp.dashboard.notifications.usecase.query

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** Snapshots públicos para reporting, sem expor repositórios ou entidades internas. */
data class NotificationLaunchReference(val id: UUID, val periodId: UUID?, val sectorId: UUID, val month: Int?, val year: Int,
    val values: Map<String, Any>, val createdBy: UUID?, val createdAt: Instant?, val updatedAt: Instant?)
@Component
@Transactional(readOnly = true)
class ReadNotificationLaunchesQuery(private val records: NotificationRepositoryPort, private val organization: OrganizationLookupPort) {
    fun byPeriods(kind: NotificationKind, periods: List<com.nsp.dashboard.organization.usecase.port.PeriodReference>): List<NotificationLaunchReference> {
        val index = periods.associateBy { it.id }
        return records.findByPeriods(kind, index.keys.toList()).map {
            val p = index.getValue(requireNotNull(it.periodId))
            reference(it, p.month, p.year)
        }
    }
    fun byPeriod(kind: NotificationKind, periodId: UUID): List<NotificationLaunchReference> {
        val p = organization.resolvePeriod(periodId)
        return records.findByPeriods(kind, listOf(periodId)).map { reference(it, p.month, p.year) }
    }
    fun bySectorAndYear(kind: NotificationKind, sectorId: UUID, year: Int): List<NotificationLaunchReference> {
        val periods = organization.listPeriods(sectorId, year).associateBy { it.id }
        return records.findByPeriods(kind, periods.keys.toList()).map { reference(it, periods.getValue(requireNotNull(it.periodId)).month, year) }.sortedBy { it.month }
    }
    fun growthRate(sectorId: UUID, year: Int): NotificationLaunchReference? {
        organization.resolveGrowthSector(sectorId)
        return records.findByKey(NotificationKind.GROWTH, NotificationInput(sectorId, year = year, values = emptyMap()))?.let { reference(it, null, year) }
    }
    private fun reference(r: NotificationRecord, month: Int?, year: Int) = NotificationLaunchReference(r.id, r.periodId, r.sectorId, month, year, r.values().toMap(), r.createdBy, r.createdAt, r.updatedAt)
}
