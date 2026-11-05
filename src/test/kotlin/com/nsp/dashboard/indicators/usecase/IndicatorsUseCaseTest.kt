package com.nsp.dashboard.indicators.usecase

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.indicators.usecase.query.*
import com.nsp.dashboard.indicators.usecase.port.*
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.*
import java.util.UUID
import kotlin.test.*

class IndicatorsUseCaseTest {
    private val records = mockk<IndicatorRepositoryPort>()
    private val organization = mockk<OrganizationLookupPort>()
    private val current = mockk<CurrentUserProvider>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val now = Instant.parse("2030-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val sector = SectorReference(UUID.randomUUID(), "Setor Fictício", true)
    private val period = PeriodReference(UUID.randomUUID(), sector, 1, 2030, PeriodStatus.OPEN, true)
    private val author = AuthenticatedUser(UUID.randomUUID(), "ficticio@exemplo.test", "Pessoa Fictícia", Role.ADMIN, emptySet())
    private val values = linkedMapOf("completeWristband" to 10.12345, "patientCommunication" to 20.12345, "medicationIdentified" to 30.12345, "handHygieneAdherence" to 40.12345, "fallRiskAssessment" to 50.12345, "pressureInjuryRiskAssessment" to 60.12345)
    private val input = IndicatorInput(period.id, sector.id, values)
    private val kind = IndicatorKind.COMPLIANCE
    private fun record() = IndicatorRecords.create(kind, period.id, sector.id, values, author.id, now.minusSeconds(10))
    private fun setup() {
        every { records.isMonitoringOwned(any()) } returns false
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { current.require() } returns author
        every { records.findByPeriod(kind, period.id) } returns null
        every { records.insert(any(), any()) } returns true
        every { records.update(any(), any()) } just Runs
    }
    private fun create() = CreateIndicatorUseCase(records, organization, current, clock, audit)
    private fun batch() = UpsertIndicatorBatchUseCase(records, organization, current, clock, audit)
    @Test fun `criar nao calcula grava autoria e audita competencia`() {
        setup(); val result = create().execute(kind, input)
        assertEquals(values, result.values().filterValues { it != null }); assertEquals(author.id, result.createdBy)
        verify { records.insert(kind, result); audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "ComplianceIndicator", "Registrou indicador de compliance", 1, 2030, sector.name)) }
    }
    @Test fun `duplicata retorna registro atual sem escrever nem auditar`() {
        setup(); val old = record(); every { records.findByPeriod(kind, period.id) } returns old
        val ex = assertFailsWith<DuplicateIndicatorException> { create().execute(kind, input) }
        assertSame(old, ex.conflictingResource)
        verify(exactly = 0) { records.insert(any(), any()); records.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `conflito concorrente de INSERT devolve recurso confirmado`() {
        setup(); val old = record(); every { records.findByPeriod(kind, period.id) } returnsMany listOf(null, old)
        every { records.insert(any(), any()) } returns false
        val ex = assertFailsWith<DuplicateIndicatorException> { create().execute(kind, input) }; assertSame(old, ex.conflictingResource)
        verify(exactly = 0) { audit.execute(any()) }
    }
    @Test fun `periodo ausente propaga codigo proprio sem escrita`() {
        setup(); every { organization.resolvePeriodForLaunch(period.id) } throws NotFoundException("Period", period.id, "PERIOD_NOT_FOUND")
        assertEquals("PERIOD_NOT_FOUND", assertFailsWith<NotFoundException> { create().execute(kind, input) }.code)
        verify(exactly = 0) { records.insert(any(), any()); audit.execute(any()) }
    }
    @Test fun `setor divergente e fechado nao escrevem`() {
        setup(); assertFailsWith<IndicatorValidationException> { create().execute(kind, input.copy(sectorId = UUID.randomUUID())) }
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertEquals("PERIOD_CLOSED", assertFailsWith<ConflictException> { create().execute(kind, input) }.code)
        verify(exactly = 0) { records.insert(any(), any()); audit.execute(any()) }
    }
    @Test fun `dominio valida antes de resolver periodo`() {
        assertFailsWith<IndicatorValidationException> { create().execute(kind, input.copy(values = values + ("completeWristband" to -1.0))) }
        verify(exactly = 0) { organization.resolvePeriodForLaunch(any()); records.insert(any(), any()) }
    }
    @Test fun `lote misto conta criacao atualizacao e duplicata e preserva identidade`() {
        setup(); val other = period.copy(id = UUID.randomUUID(), month = 2)
        every { organization.resolvePeriodForLaunch(other.id) } returns other
        every { records.findByPeriod(kind, other.id) } returns null
        val old = record(); every { records.findByPeriod(kind, period.id) } returns old
        val result = batch().execute(kind, listOf(input, input.copy(periodId = other.id), input))
        assertEquals(3, result.total); assertEquals(1, result.created); assertEquals(1, result.updated); assertEquals(1, result.duplicates)
        assertEquals(listOf(IndicatorItemStatus.UPDATED, IndicatorItemStatus.CREATED, IndicatorItemStatus.DUPLICATE), result.items.map { it.status })
        verify { records.update(kind, match { it.id == old.id && it.createdAt == old.createdAt }); audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, "ComplianceIndicator", "Processou 1 criações e 1 sobrescritas de compliance em lote", null, 2030, sector.name)) }
    }
    @Test fun `R15 importacao preserva unidade enviada sem sobrescrever nem criar registros`() {
        setup()
        every { records.isMonitoringOwned(period.id) } returns true
        val result = batch().execute(kind, listOf(input))
        assertEquals(0, result.created); assertEquals(0, result.updated)
        assertEquals(IndicatorItemStatus.MONITORING_PRESERVED, result.items.single().status)
        verify(exactly = 0) { records.insert(any(), any()); records.update(any(), any()) }
    }
    @Test fun `lote inteiro validado antes de primeira escrita`() {
        setup(); val missing = UUID.randomUUID()
        every { organization.resolvePeriodForLaunch(missing) } throws NotFoundException("Period", missing, "PERIOD_NOT_FOUND")
        assertFailsWith<NotFoundException> { batch().execute(kind, listOf(input, input.copy(periodId = missing))) }
        verify(exactly = 0) { records.insert(any(), any()); records.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `lote com segundo periodo fechado nao grava primeiro`() {
        setup(); val closed = period.copy(id = UUID.randomUUID(), status = PeriodStatus.CLOSED)
        every { organization.resolvePeriodForLaunch(closed.id) } returns closed
        assertFailsWith<ConflictException> { batch().execute(kind, listOf(input, input.copy(periodId = closed.id))) }
        verify(exactly = 0) { records.insert(any(), any()); records.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `patch preserva omitidos e audita transicoes reais`() {
        setup(); val old = record(); every { records.findById(kind, old.id) } returns old
        val updated = UpdateComplianceIndicatorUseCase(records, organization, clock, audit).execute(old.id, mapOf("completeWristband" to 99.9))
        assertEquals(old.id, updated.id); assertEquals(old.createdAt, updated.createdAt); assertEquals(20.12345, updated.values()["patientCommunication"])
        verify { records.update(kind, updated); audit.execute(match { it.action == AuditAction.UPDATE && it.details.startsWith("Atualizou compliance: pulseira 10.12345 → 99.9, comunicação 20.12345 → 20.12345") && it.periodMonth == 1 && it.sectorName == sector.name }) }
    }
    @Test fun `patch com base antiga da 409 RECORD_CHANGED sem escrever e base igual ou ausente passa`() {
        setup(); val old = record(); every { records.findById(kind, old.id) } returns old
        val useCase = UpdateComplianceIndicatorUseCase(records, organization, clock, audit)
        val error = assertFailsWith<ConflictException> { useCase.execute(old.id, mapOf("completeWristband" to 99.9), old.updatedAt!!.minusSeconds(60)) }
        assertEquals("RECORD_CHANGED", error.code)
        verify(exactly = 0) { records.update(any(), any()); audit.execute(any()) }
        useCase.execute(old.id, mapOf("completeWristband" to 99.9), old.updatedAt)
        useCase.execute(old.id, mapOf("completeWristband" to 98.0))
        verify(exactly = 2) { records.update(kind, any()) }
    }
    @Test fun `patch ausente e fechado nao atualizam nem auditam`() {
        setup(); val old = record(); every { records.findById(kind, old.id) } returns null
        val useCase = UpdateComplianceIndicatorUseCase(records, organization, clock, audit)
        assertFailsWith<NotFoundException> { useCase.execute(old.id, emptyMap()) }
        every { records.findById(kind, old.id) } returns old
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertFailsWith<ConflictException> { useCase.execute(old.id, emptyMap()) }
        verify(exactly = 0) { records.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `delete grava auditoria e busca ausente primeiro`() {
        setup(); val old = record(); every { records.findById(kind, old.id) } returns old; every { records.delete(kind, old.id) } just Runs
        val useCase = DeleteComplianceIndicatorUseCase(records, organization, audit); useCase.execute(old.id)
        verify { records.delete(kind, old.id); audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "ComplianceIndicator", "Removeu indicador de compliance", 1, 2030, sector.name)) }
        every { records.findById(kind, old.id) } returns null; assertFailsWith<NotFoundException> { useCase.execute(old.id) }
    }
    @Test fun `queries publicas expoem snapshots filtrados por periodo setor ano`() {
        val old = record()
        every { organization.resolvePeriod(period.id) } returns period
        every { organization.listPeriods(sector.id, 2030) } returns listOf(period)
        every { records.findByPeriod(kind, period.id) } returns old
        every { records.findByPeriods(kind, listOf(period.id)) } returns listOf(old)
        val query = ReadIndicatorLaunchesQuery(records, organization)
        val snapshot = query.byPeriod(kind, period.id)!!
        assertEquals(old.id, snapshot.id); assertEquals(old.values(), snapshot.values); assertEquals(1, snapshot.month)
        assertEquals(listOf(snapshot), query.bySectorAndYear(kind, sector.id, 2030))
        every { records.findByPeriod(kind, period.id) } returns null; assertNull(query.byPeriod(kind, period.id))
        verify(exactly = 0) { records.insert(any(), any()); records.update(any(), any()); audit.execute(any()) }
    }
    @Test fun `get ausente retorna NOT_FOUND`() {
        every { records.findById(kind, any()) } returns null
        assertEquals("NOT_FOUND", assertFailsWith<NotFoundException> { GetIndicatorQuery(records).execute(kind, UUID.randomUUID()) }.code)
    }
    @Test fun `atualizar riscos preserva valores omitidos audita e recusa fechado`() {
        setup()
        val fieldsByKind = mapOf(
            IndicatorKind.FALL_RISK to listOf("assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk"),
            IndicatorKind.PRESSURE_INJURY to listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed"),
        )
        for ((kind, fields) in fieldsByKind) {
            val r = IndicatorRecords.create(kind, period.id, sector.id, fields.associateWith { 12.345 }, author.id, now.minusSeconds(10))
            every { records.findById(kind, r.id) } returns r
            fun patch(): IndicatorRecord = when (kind) {
                IndicatorKind.FALL_RISK -> UpdateFallRiskAssessmentUseCase(records, organization, clock, audit).execute(r.id, mapOf("highRisk" to 98.765))
                IndicatorKind.PRESSURE_INJURY -> UpdatePressureInjuryRiskAssessmentUseCase(records, organization, clock, audit).execute(r.id, mapOf("highRisk" to 98.765))
                else -> error("Tipo inesperado")
            }
            every { organization.resolvePeriodForLaunch(period.id) } returns period
            val updated = patch(); assertEquals(98.765, updated.values()["highRisk"]); assertEquals(12.345, updated.values()["lowRisk"])
            assertEquals(r.createdAt, updated.createdAt); assertEquals(r.createdBy, updated.createdBy); assertEquals(r.id, updated.id)
            verify { records.update(kind, updated); audit.execute(match { it.resource == kind.resource && it.action == AuditAction.UPDATE && it.details.contains("alto 12.345 → 98.765") && it.periodYear == 2030 }) }
            every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
            assertFailsWith<ConflictException> { patch() }
            verify(exactly = 1) { records.update(kind, any()) }
        }
    }

    @Test fun `lista so os lancamentos de risco que nao somam cem sem gravar nada`() {
        val fall = IndicatorKind.FALL_RISK
        val wrong = IndicatorRecords.create(fall, period.id, sector.id, mapOf("assessedOnAdmission" to 90.0, "highRisk" to 38.0, "mediumRisk" to 41.0, "lowRisk" to 31.0), author.id, now)
        val right = IndicatorRecords.create(fall, period.id, sector.id, mapOf("assessedOnAdmission" to 90.0, "highRisk" to 20.0, "mediumRisk" to 30.0, "lowRisk" to 50.0), author.id, now)
        every { records.findAll(fall) } returns listOf(wrong, right)
        every { organization.resolvePeriod(period.id) } returns period
        val issues = ListRiskSumIssuesQuery(records, organization).execute(fall)
        assertEquals(listOf(RiskSumIssue(wrong.id, period.id, sector.id, "Setor Fictício", 2030, 1, 110.0)), issues)
        verify(exactly = 0) { records.update(any(), any()) }
    }
}

