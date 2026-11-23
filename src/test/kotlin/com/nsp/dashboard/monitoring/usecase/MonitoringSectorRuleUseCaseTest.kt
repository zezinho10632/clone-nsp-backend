package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.monitoring.usecase.query.ListMonitoringSectorRulesQuery
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Dados fictícios. O relógio dos testes é [F.at]. */
class MonitoringSectorRuleUseCaseTest {
    private val repository = mockk<MonitoringRepositoryPort>()
    private val current = mockk<CurrentUserProvider>()
    private val organization = mockk<OrganizationLookupPort>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val clock = Clock.fixed(F.at, ZoneOffset.UTC)
    private val sector = SectorReference(F.sectorId, "Unidade Fictícia", true)
    private var actor = AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.ADMIN, setOf("MONITORING_FIELDS_MANAGE"))
    private val access = MonitoringAccessPolicy(current, repository, organization)
    private val set = SetMonitoringSectorRuleUseCase(repository, access, organization, audit, clock)
    private val stored = mutableListOf<MonitoringSectorRule>()
    private val units = mutableMapOf<String, MonitoringDistribution>()
    private val profile = MonitoringSectorRuleKind.QUESTION_PROFILE
    private val month = java.time.YearMonth.from(F.at.atZone(ZoneOffset.UTC))
    private fun competence(offset: Long) = month.plusMonths(offset).toString()

    init {
        every { current.require() } answers { actor }
        every { organization.resolveSector(F.sectorId) } returns sector
        every { organization.listSectors() } returns listOf(sector, SectorReference(UUID.randomUUID(), "UTI Fictícia", true), SectorReference(UUID.randomUUID(), "Inativa Fictícia", false))
        every { repository.sectorRules() } answers { MonitoringSectorRules(stored.toList()) }
        every { repository.saveSectorRule(any()) } answers { val rule = firstArg<MonitoringSectorRule>(); stored.removeIf { it.sectorId == rule.sectorId && it.kind == rule.kind && it.validFrom == rule.validFrom }; stored += rule }
        every { repository.distributions(any()) } answers { listOfNotNull(units[firstArg<String>()]) }
        every { repository.entries(any()) } returns listOf(mockk(), mockk())
    }
    private fun unit(competence: String, approved: Boolean) = MonitoringDistribution(UUID.randomUUID(), competence, F.sectorId, F.user,
        approved = if (approved) MonitoringApproval(F.at, F.user.id, F.user.name) else null).also { units[competence] = it }

    @Test fun `mudar a regra vale a partir do mes escolhido, fica na auditoria e nao mexe nos meses anteriores`() {
        val change = set.execute(SetMonitoringSectorRuleInput(F.sectorId, profile, MonitoringProfiles.neonatal, competence(0)))

        assertFalse(change.blocked)
        val rules = MonitoringSectorRules(stored)
        assertEquals(MonitoringProfiles.standard, rules.of(F.sectorId, sector.name, competence(-1)).profile)
        assertEquals(MonitoringProfiles.neonatal, rules.of(F.sectorId, sector.name, competence(0)).profile)
        assertEquals(F.user.name, stored.single().byName)
        val entry = slot<RegisterAuditEntryInput>(); verify(exactly = 1) { audit.execute(capture(entry)) }
        assertEquals("MonitoringSectorRule", entry.captured.resource)
        assertTrue("Unidade Fictícia" in entry.captured.details && competence(0) in entry.captured.details)
    }

    @Test fun `ensaio devolve os meses alcancados com os lancamentos e nao grava`() {
        unit(competence(-1), approved = false); unit(competence(0), approved = false)

        val change = set.execute(SetMonitoringSectorRuleInput(F.sectorId, profile, MonitoringProfiles.neonatal, competence(0)), dry = true)

        assertEquals(listOf(MonitoringSectorRuleAffectedMonth(competence(0), 2, sent = false, approved = false)), change.affected)
        assertTrue(stored.isEmpty()); verify(exactly = 0) { audit.execute(any()) }
    }

    @Test fun `mes ja aprovado no intervalo recusa a mudanca e o ensaio avisa`() {
        unit(competence(0), approved = true)
        val input = SetMonitoringSectorRuleInput(F.sectorId, profile, MonitoringProfiles.neonatal, competence(-1))

        assertTrue(set.execute(input, dry = true).blocked)
        assertFailsWith<ConflictException> { set.execute(input) }
        assertTrue(stored.isEmpty())
        // A partir do mês seguinte ao aprovado a mudança entra.
        set.execute(input.copy(validFrom = competence(1)))
        assertEquals(competence(1), stored.single().validFrom)
    }

    @Test fun `a mudanca so alcanca os meses ate a regra seguinte`() {
        stored += MonitoringSectorRule(F.sectorId, profile, MonitoringProfiles.standard, competence(0), null, "Sistema", F.at)
        unit(competence(0), approved = true)

        val change = set.execute(SetMonitoringSectorRuleInput(F.sectorId, profile, MonitoringProfiles.neonatal, competence(-3)))

        assertTrue(change.affected.isEmpty())
        assertEquals(MonitoringProfiles.standard, MonitoringSectorRules(stored).of(F.sectorId, sector.name, competence(0)).profile)
    }

    @Test fun `desde sempre so na primeira definicao, mesmo valor e sem permissao sao recusados`() {
        set.execute(SetMonitoringSectorRuleInput(F.sectorId, MonitoringSectorRuleKind.UNIT_TYPE, MonitoringUnitTypes.intensiveCare, null))
        assertTrue(MonitoringSectorRules(stored).of(F.sectorId, sector.name, "2020-01").intensiveCare)
        assertFailsWith<ValidationException> { set.execute(SetMonitoringSectorRuleInput(F.sectorId, MonitoringSectorRuleKind.UNIT_TYPE, MonitoringUnitTypes.ward, null)) }
        assertFailsWith<ValidationException> { set.execute(SetMonitoringSectorRuleInput(F.sectorId, MonitoringSectorRuleKind.UNIT_TYPE, MonitoringUnitTypes.intensiveCare, competence(0))) }
        assertFailsWith<ValidationException> { set.execute(SetMonitoringSectorRuleInput(F.sectorId, profile, "outro", competence(0))) }
        actor = actor.copy(permissions = setOf("MONITORING_PANEL_VIEW"))
        assertFailsWith<AccessDeniedException> { set.execute(SetMonitoringSectorRuleInput(F.sectorId, profile, MonitoringProfiles.neonatal, competence(0))) }
        assertEquals(1, stored.size)
    }

    @Test fun `tela lista as unidades ativas com a regra em vigor e marca o tipo ainda nao definido`() {
        stored += MonitoringSectorRule(F.sectorId, profile, MonitoringProfiles.neonatal, competence(0), null, "Sistema", F.at)
        val rows = ListMonitoringSectorRulesQuery(repository, access, organization).execute(competence(0))

        assertEquals(listOf("Unidade Fictícia", "UTI Fictícia"), rows.map { it.sector.name })
        assertEquals(MonitoringUnitRules(MonitoringProfiles.neonatal, intensiveCare = false, typeDefined = false), rows[0].rules)
        assertEquals(competence(0), rows[0].states.getValue(profile).inForce?.validFrom)
        assertEquals(MonitoringUnitRules(MonitoringProfiles.standard, intensiveCare = true, typeDefined = false), rows[1].rules)
        assertNull(rows[1].states.getValue(MonitoringSectorRuleKind.UNIT_TYPE).inForce)
        assertEquals(MonitoringProfiles.standard, ListMonitoringSectorRulesQuery(repository, access, organization).execute(competence(-1))[0].rules.profile)
    }
}
