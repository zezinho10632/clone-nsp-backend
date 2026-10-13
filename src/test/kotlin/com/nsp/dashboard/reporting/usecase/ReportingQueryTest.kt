package com.nsp.dashboard.reporting.usecase

import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.reporting.usecase.query.*
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.ReadIndicatorLaunchesQuery
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.query.ReadNotificationLaunchesQuery
import com.nsp.dashboard.organization.usecase.port.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class ReportingQueryTest {
    private val snapshots = mockk<ReadReportingSnapshotQuery>()
    private val sector = SectorReference(UUID.randomUUID(), "Setor Fictício", true)
    private fun empty() = ReportingSnapshot(listOf(sector), emptyList(), IndicatorKind.entries.associateWith { emptyMap() }, NotificationKind.entries.associateWith { emptyMap() }, emptyMap(), emptyMap())
    @Test fun `filtros invalidos nao consultam persistencia`() {
        val query = GetDashboardReportQuery(snapshots)
        for (years in listOf(emptyList(), listOf(2030, 2031, 2032), listOf(2030, 2030), listOf(1999), listOf(2101))) assertFailsWith<ReportingBadRequest> { query.execute(years, null) }
        verify { snapshots wasNot Called }
    }
    @Test fun `dashboard mantem ordem solicitada e ausencias`() {
        every { snapshots.execute(listOf(2031, 2030), sector.id) } returns empty()
        val results = GetDashboardReportQuery(snapshots).execute(listOf(2031, 2030), sector.id)
        assertEquals(listOf(2031, 2030), results.map { it.year })
        assertEquals(12, results.first().periods.size)
        assertNull(results.first().periods.first()["complianceIndicator"])
        assertEquals(emptyList<Any>(), results.first().periods.first()["notificationsByDescription"])
        verify(exactly = 1) { snapshots.execute(any(), any()) }
    }
    @Test fun `relatorio mensal preserva objeto com doze chaves`() {
        every { snapshots.execute(listOf(2030), sector.id) } returns empty()
        val r = GetMonthlyReportQuery(snapshots).execute(MonthlyReportKind.DESCRIPTION, sector.id, 2030)
        assertEquals((1..12).map { it.toString() }, r.data.keys.toList())
        assertEquals(emptyList<Any>(), r.data.getValue("1")["notifications"])
    }
    @Test fun `auditoria inclui competencias inexistentes`() {
        every { snapshots.execute(listOf(2030), null) } returns empty()
        val r = GetNotificationConsistencyAuditQuery(snapshots).execute(2030)
        assertEquals(12, r.rows.size); assertEquals(0, r.summary.fullyCompliantSectors)
        assertTrue(r.rows.all { it.periodId == null && it.assessment.status.name == "PENDENTE" })
    }
    @Test fun `snapshot consulta cada base uma vez para trinta setores dois anos`() {
        val organization = mockk<OrganizationLookupPort>()
        val indicators = mockk<ReadIndicatorLaunchesQuery>()
        val notifications = mockk<ReadNotificationLaunchesQuery>()
        val sectors = (1..30).map { SectorReference(UUID.randomUUID(), "Fictício $it", true) }
        val periods = sectors.flatMap { s -> listOf(2030, 2031).flatMap { year -> (1..12).map { month ->
            PeriodReference(UUID.randomUUID(), s, month, year, com.nsp.dashboard.organization.domain.PeriodStatus.OPEN, true)
        } } }
        every { organization.listSectors() } returns sectors
        every { organization.listPeriods(listOf(2030, 2031), null) } returns periods
        every { organization.listClassifications() } returns emptyList()
        every { organization.listProfessionalCategories() } returns emptyList()
        every { indicators.byPeriods(any(), any()) } returns emptyList()
        every { notifications.byPeriods(any(), any()) } returns emptyList()
        ReadReportingSnapshotQuery(organization, indicators, notifications).execute(listOf(2030, 2031), null)
        verify(exactly = 3) { indicators.byPeriods(any(), match { it.size == 720 }) }
        verify(exactly = 6) { notifications.byPeriods(any(), match { it.size == 720 }) }
        verify(exactly = 1) { organization.listPeriods(any<List<Int>>(), any()) }
        confirmVerified(indicators, notifications)
    }
}
