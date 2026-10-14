package com.nsp.dashboard.files.adapter.persistence

import com.nsp.dashboard.files.domain.SpreadsheetBlock
import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals

class ExistingSpreadsheetRecordsPersistenceAdapterTest {
    @Test fun `conta registros e nao quantidades incluindo todas as dimensoes sem taxa anual`() {
        val sector = UUID.randomUUID()
        val other = UUID.randomUUID()
        val period = UUID.randomUUID()
        val indicators = mockk<IndicatorRepositoryPort>()
        val notifications = mockk<NotificationRepositoryPort>()
        fun indicator(id: UUID) = mockk<IndicatorRecord> { every { sectorId } returns id }
        fun notification(id: UUID) = mockk<NotificationRecord> { every { sectorId } returns id }
        for (kind in IndicatorKind.entries)
            every { indicators.findByPeriods(kind, listOf(period)) } returns listOf(indicator(sector), indicator(other))
        for (kind in NotificationKind.entries.filter { it != NotificationKind.GROWTH })
            every { notifications.findByPeriods(kind, listOf(period)) } returns List(
                if (kind in listOf(NotificationKind.CLASSIFICATION, NotificationKind.DESCRIPTION, NotificationKind.PROFESSIONAL_CATEGORY)) 2 else 1
            ) { notification(sector) } + notification(other)
        val counts = ExistingSpreadsheetRecordsPersistenceAdapter(indicators, notifications).count(sector, period)
        assertEquals(8, counts[SpreadsheetBlock.NOTIFICATIONS])
        assertEquals(1, counts[SpreadsheetBlock.ADVERSE_EVENTS])
        assertEquals(12, counts.values.sum())
        verify(exactly = 0) { notifications.findByPeriods(NotificationKind.GROWTH, any()) }
    }
}
