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
}
