package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.AccessDeniedException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class MonitoringIndicatorsUseCaseTest {
    private val records = mockk<IndicatorRepositoryPort>(relaxed = true)
    private val organization = mockk<OrganizationLookupPort>()
    private val current = mockk<CurrentUserProvider>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val period = PeriodReference(UUID.randomUUID(), SectorReference(F.sectorId, "Unidade Fictícia", true), 10, 2026, PeriodStatus.OPEN, true)
    private val author = AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.COLLABORATOR, emptySet())
    private val write = WriteMonitoringIndicatorsUseCase(records, organization, current, audit, Clock.fixed(F.at, ZoneOffset.UTC))
    private val input = WriteMonitoringIndicatorsInput(period.id, F.sectorId, mapOf("completeWristband" to 66.7), emptyMap(), emptyMap())
    init {
        every { current.require() } returns author
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { records.findByPeriod(any(), any()) } returns null
        every { records.insert(any(), any()) } returns true
    }
    @Test fun `grava percentuais ausentes como null marca origem e audita na mesma transacao`() {
        write.execute(input)
        verify { records.insert(IndicatorKind.COMPLIANCE, match { it.values()["completeWristband"] == 66.7 && it.values()["handHygieneAdherence"] == null }) }
        verify { records.insert(IndicatorKind.PRESSURE_INJURY, match { it.values().values.all { v -> v == null } }) }
        verify { records.markMonitoringOwned(period.id, F.user.id, F.at) }
        verify { audit.execute(match { it.details == "Conformidade calculada a partir dos lançamentos do monitoramento" && it.periodMonth == 10 }) }
    }
    @Test fun `correcao remove ultimo valido limpa valor antigo sem fabricar zero`() {
        val old = IndicatorRecords.create(IndicatorKind.COMPLIANCE, period.id, F.sectorId, mapOf("completeWristband" to 75.0), F.user.id, F.at, false)
        every { records.findByPeriod(IndicatorKind.COMPLIANCE, period.id) } returns old
        write.execute(input.copy(complianceIndicator = emptyMap()))
        verify { records.update(IndicatorKind.COMPLIANCE, match { it.id == old.id && it.values().values.all { v -> v == null } }) }
    }
    @Test fun `porta publica permite correcao administrativa em fechado e recusa demais papeis`() {
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertFailsWith<AccessDeniedException> { write.execute(input) }
        every { current.require() } returns author.copy(role = Role.ADMIN)
        write.execute(input)
        verify(exactly = 1) { records.markMonitoringOwned(any(), any(), any()) }
    }
}
