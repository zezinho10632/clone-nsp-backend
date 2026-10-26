package com.nsp.dashboard.files.adapter.persistence

import com.nsp.dashboard.files.domain.SpreadsheetBlock
import com.nsp.dashboard.files.usecase.port.ExistingSpreadsheetRecordsPort
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class ExistingSpreadsheetRecordsPersistenceAdapter(
    private val indicators: IndicatorRepositoryPort,
    private val notifications: NotificationRepositoryPort,
) : ExistingSpreadsheetRecordsPort {
    override fun count(sectorId: UUID, periodId: UUID): Map<SpreadsheetBlock, Int> {
        val periods = listOf(periodId)
        fun indicator(kind: IndicatorKind) = indicators.findByPeriods(kind, periods).count { it.sectorId == sectorId }
        fun notification(kind: NotificationKind) = notifications.findByPeriods(kind, periods).count { it.sectorId == sectorId }
        return linkedMapOf(
            SpreadsheetBlock.COMPLIANCE to indicator(IndicatorKind.COMPLIANCE),
            SpreadsheetBlock.FALL_RISK to indicator(IndicatorKind.FALL_RISK),
            SpreadsheetBlock.PRESSURE_INJURY to indicator(IndicatorKind.PRESSURE_INJURY),
            SpreadsheetBlock.NOTIFICATIONS to listOf(NotificationKind.TOTAL, NotificationKind.SELF,
                NotificationKind.CLASSIFICATION, NotificationKind.DESCRIPTION, NotificationKind.PROFESSIONAL_CATEGORY).sumOf(::notification),
            SpreadsheetBlock.ADVERSE_EVENTS to notification(NotificationKind.ADVERSE),
        )
    }

    override fun current(sectorId: UUID, periodId: UUID): Map<SpreadsheetBlock, Map<String, Double?>> {
        val periods = listOf(periodId)
        fun indicator(kind: IndicatorKind) = indicators.findByPeriods(kind, periods).firstOrNull { it.sectorId == sectorId }?.values()
        fun notification(kind: NotificationKind) = notifications.findByPeriods(kind, periods).firstOrNull { it.sectorId == sectorId }?.values()
            ?.mapValues { (it.value as? Number)?.toDouble() }
        val result = linkedMapOf<SpreadsheetBlock, Map<String, Double?>>()
        indicator(IndicatorKind.COMPLIANCE)?.let { result[SpreadsheetBlock.COMPLIANCE] = it }
        indicator(IndicatorKind.FALL_RISK)?.let { result[SpreadsheetBlock.FALL_RISK] = it }
        indicator(IndicatorKind.PRESSURE_INJURY)?.let { result[SpreadsheetBlock.PRESSURE_INJURY] = it }
        val total = notification(NotificationKind.TOTAL); val self = notification(NotificationKind.SELF)
        if (total != null || self != null) result[SpreadsheetBlock.NOTIFICATIONS] = total.orEmpty() + self.orEmpty()
        notification(NotificationKind.ADVERSE)?.let { result[SpreadsheetBlock.ADVERSE_EVENTS] = it }
        return result
    }

    override fun notificationTotals(periodIds: Collection<UUID>): Map<UUID, Int> =
        notifications.findByPeriods(NotificationKind.TOTAL, periodIds.distinct()).associate { it.periodId!! to ((it.values()["totalQuantity"] as? Number)?.toInt() ?: 0) }

    override fun breakdownRows(periodIds: Collection<UUID>, descriptions: Boolean): Int =
        listOfNotNull(NotificationKind.CLASSIFICATION, NotificationKind.PROFESSIONAL_CATEGORY, NotificationKind.SELF, NotificationKind.DESCRIPTION.takeIf { descriptions })
            .sumOf { notifications.findByPeriods(it, periodIds.distinct()).size }
}
