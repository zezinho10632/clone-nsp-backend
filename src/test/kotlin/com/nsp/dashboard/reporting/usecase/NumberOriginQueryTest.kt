package com.nsp.dashboard.reporting.usecase

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.usecase.query.GetLastEditQuery
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.query.IndicatorLaunchReference
import com.nsp.dashboard.indicators.usecase.query.ReadIndicatorLaunchesQuery
import com.nsp.dashboard.monitoring.usecase.query.GetMonitoringApprovalQuery
import com.nsp.dashboard.monitoring.usecase.query.MonitoringApprovalInfo
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.SectorReference
import com.nsp.dashboard.reporting.domain.ReportingBadRequest
import com.nsp.dashboard.reporting.usecase.query.GetNumberOriginQuery
import com.nsp.dashboard.reporting.usecase.query.NumberOriginKind
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.test.*

class NumberOriginQueryTest {
    private val sector = SectorReference(UUID.randomUUID(), "Setor Fictício", true)
    private val organization = mockk<OrganizationLookupPort> { every { resolveSector(sector.id) } returns sector }
    private val indicators = mockk<ReadIndicatorLaunchesQuery>()
    private val monitoring = mockk<GetMonitoringApprovalQuery>()
    private val lastEdit = mockk<GetLastEditQuery>()
    private val query = GetNumberOriginQuery(organization, indicators, monitoring, lastEdit)
    private val changed = Instant.parse("2026-11-10T15:00:00Z")
    private fun record(month: Int, updated: Instant = changed) = IndicatorLaunchReference(UUID.randomUUID(), UUID.randomUUID(), sector.id, month, 2026, emptyMap(), null, updated, updated)
    private fun audit(action: AuditAction, resource: String, sectorName: String?, at: Instant, who: String = "Pessoa Fictícia") =
        AuditLog(UUID.randomUUID(), UUID.randomUUID(), "p@exemplo.test", who, 11, 2026, sectorName, action, resource, "detalhe", at)
    private fun given(records: Map<IndicatorKind, List<IndicatorLaunchReference>>) {
        IndicatorKind.entries.forEach { every { indicators.bySectorAndYear(it, sector.id, 2026) } returns records[it].orEmpty() }
        every { indicators.monitoringOwned(any()) } returns false
        every { lastEdit.execute("indicator-origin", sector.id, 2026, any()) } returns null
        every { monitoring.execute(any(), sector.id) } returns null
    }

    @Test fun `mes sem lancamento diz que nao ha dado`() {
        given(emptyMap())
        assertEquals(NumberOriginKind.NO_DATA, query.execute(sector.id, 2026, 11, 11).single().kind)
    }
    @Test fun `monitoramento aprovado diz quem aprovou e quando`() {
        val r = record(11); given(mapOf(IndicatorKind.COMPLIANCE to listOf(r)))
        every { indicators.monitoringOwned(r.periodId) } returns true
        val approved = Instant.parse("2026-11-09T12:00:00Z")
        every { monitoring.execute("2026-11", sector.id) } returns MonitoringApprovalInfo(sector.id, "2026-11", "Responsável Fictícia", "Colaboradora Fictícia", changed, "Gestora Fictícia", approved)
        val o = query.execute(sector.id, 2026, 11, 11).single()
        assertEquals(NumberOriginKind.MONITORING, o.kind); assertEquals("Gestora Fictícia", o.approvedByName); assertEquals(approved, o.approvedAt)
        assertEquals("Responsável Fictícia", o.responsibleName)
    }
    @Test fun `monitoramento corrigido depois de aprovado aparece sem aprovacao`() {
        val r = record(11); given(mapOf(IndicatorKind.COMPLIANCE to listOf(r)))
        every { indicators.monitoringOwned(r.periodId) } returns true
        every { monitoring.execute("2026-11", sector.id) } returns MonitoringApprovalInfo(sector.id, "2026-11", "Responsável Fictícia", "Colaboradora Fictícia", changed, null, null)
        val o = query.execute(sector.id, 2026, 11, 11).single()
        assertEquals(NumberOriginKind.MONITORING, o.kind); assertNull(o.approvedByName)
    }
    @Test fun `planilha mensal e lancamento em Indicadores saem da trilha de auditoria`() {
        given(mapOf(IndicatorKind.COMPLIANCE to listOf(record(10), record(11))))
        every { lastEdit.execute("indicator-origin", sector.id, 2026, 10) } returns audit(AuditAction.UPSERT_BATCH, "SpreadsheetImport", null, changed, "Quem Carregou")
        every { lastEdit.execute("indicator-origin", sector.id, 2026, 11) } returns audit(AuditAction.UPDATE, "ComplianceIndicator", sector.name, changed, "Quem Digitou")
        val (october, november) = query.execute(sector.id, 2026, 10, 11)
        assertEquals(NumberOriginKind.SPREADSHEET, october.kind); assertEquals("Quem Carregou", october.byName); assertEquals(changed, october.at)
        assertEquals(NumberOriginKind.MANUAL, november.kind); assertEquals("Quem Digitou", november.byName)
    }
    @Test fun `sem trilha, ou com alteracao depois dela, a origem nao esta registrada e nada e inventado`() {
        given(mapOf(IndicatorKind.COMPLIANCE to listOf(record(10), record(11, Instant.parse("2026-11-20T10:00:00Z")))))
        every { lastEdit.execute("indicator-origin", sector.id, 2026, 11) } returns audit(AuditAction.UPDATE, "ComplianceIndicator", sector.name, changed)
        val (october, november) = query.execute(sector.id, 2026, 10, 11)
        assertEquals(NumberOriginKind.NOT_RECORDED, october.kind); assertNull(october.byName); assertNull(october.at)
        assertEquals(NumberOriginKind.NOT_RECORDED, november.kind); assertNull(november.byName); assertEquals(Instant.parse("2026-11-20T10:00:00Z"), november.lastChangeAt)
    }
    @Test fun `periodo invalido e recusado`() {
        given(emptyMap())
        for ((year, from, to) in listOf(Triple(1999, 1, 2), Triple(2026, 0, 2), Triple(2026, 5, 4), Triple(2026, 1, 13))) assertFailsWith<ReportingBadRequest> { query.execute(sector.id, year, from, to) }
    }
}
