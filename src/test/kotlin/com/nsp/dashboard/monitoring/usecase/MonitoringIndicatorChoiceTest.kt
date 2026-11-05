package com.nsp.dashboard.monitoring.usecase

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsInput
import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsUseCase
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.*
import com.nsp.dashboard.shared.domain.*
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

/** Escolha da pergunta que representa a meta no Dashboard (pedido de 05/11/2026). Dados fictícios. */
class MonitoringIndicatorChoiceTest {
    private val fields = F.fields()
    private val repository = mockk<MonitoringRepositoryPort>()
    private val current = mockk<CurrentUserProvider>()
    private val organization = mockk<OrganizationLookupPort>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val indicators = mockk<WriteMonitoringIndicatorsUseCase>(relaxed = true)
    private val clock = Clock.fixed(F.at, ZoneOffset.UTC)
    private val period = PeriodReference(UUID.randomUUID(), SectorReference(F.sectorId, "Unidade Fictícia", true), 10, 2026, PeriodStatus.OPEN, true)
    private val otherPeriodId = UUID.randomUUID()
    private var unit = MonitoringDistribution(period.id, "2026-10", F.sectorId, F.user)
    private val choices = mutableMapOf<UUID, MutableMap<String, MonitoringIndicatorChoice>>()
    private var actor = AuthenticatedUser(F.user.id, F.user.email, F.user.name, Role.COLLABORATOR, setOf("MONITORING_SEND"))
    private val access = MonitoringAccessPolicy(current, repository, organization)
    private val choose = ChooseMonitoringIndicatorUseCase(repository, access, audit, clock)

    // 13 pacientes na Meta 02: "boletim" 100% e "mudanca" 7 SIM de 13 (53,8%).
    private val patients = (1..13).map { F.patient(mapOf("02" to mapOf("boletim" to "SIM", "mudanca" to if (it <= 7) "SIM" else "NÃO"))) }

    init {
        every { current.require() } answers { actor }
        every { organization.listPeriods(F.sectorId, 2026) } returns listOf(period)
        every { organization.resolvePeriodForLaunch(period.id) } returns period
        every { repository.distributions("2026-10") } answers { listOf(unit) }
        every { repository.distribution(period.id) } answers { unit }
        every { repository.fields(any()) } returns fields
        every { repository.entries(any()) } answers { patients.map { MonitoringEntry(UUID.randomUUID(), period.id, it, F.user, F.at, F.user, F.at, fieldsVersion = 1) } }
        every { repository.choices(any()) } answers { firstArg<List<UUID>>().mapNotNull { id -> choices[id]?.let { id to it.toMap() } }.toMap() }
        every { repository.saveChoice(any()) } answers { val c = firstArg<MonitoringIndicatorChoice>(); choices.getOrPut(c.periodId) { mutableMapOf() }[c.meta] = c }
        every { repository.deleteChoice(any(), any()) } answers { choices[firstArg()]?.remove(secondArg()); Unit }
    }

    private fun approved() { unit = unit.copy(sent = MonitoringSent(F.at, F.user.id, F.user.name, 0, 95), approved = MonitoringApproval(F.at, UUID.randomUUID(), "Administração Fictícia")) }
    private fun compliance(c: Map<String, String> = emptyMap()) = MonitoringCalculations.calculate(patients, fields, c).result.complianceIndicator

    @Test fun `sem escolha o Dashboard segue o percentual da meta inteira`() {
        assertEquals(76.9, compliance()["patientCommunication"])
    }

    @Test fun `escolha troca so o percentual daquela meta pelo da pergunta com o arredondamento existente`() {
        val chosen = compliance(mapOf("02" to "mudanca"))
        assertEquals(53.8, chosen["patientCommunication"])
        assertEquals(compliance().filterKeys { it != "patientCommunication" }, chosen.filterKeys { it != "patientCommunication" })
        // A meta mostrada no Painel/Boletim continua sendo a da meta inteira.
        assertEquals(76.9, MonitoringCalculations.calculate(patients, fields, mapOf("02" to "mudanca")).metas.getValue("02").percent)
    }

    @Test fun `escolha sem respostas validas volta ao percentual da meta`() {
        assertEquals(76.9, compliance(mapOf("02" to "bioimagem"))["patientCommunication"])
        assertEquals(76.9, compliance(mapOf("02" to "inexistente"))["patientCommunication"])
    }

    @Test fun `unidade escolhe, troca e desfaz com auditoria de quem escolheu`() {
        val first = choose.execute("2026-10", F.sectorId, "02", "mudanca")
        assertEquals(53.8, first.result.complianceIndicator["patientCommunication"])
        assertEquals(F.user.id, first.choices.getValue("02").by)
        verify { audit.execute(match { it.resource == "MonitoringIndicatorChoice" && it.details.contains("Meta 02") && it.sectorName == "Unidade Fictícia" }) }
        assertEquals("boletim", choose.execute("2026-10", F.sectorId, "02", "boletim").choices.getValue("02").questionKey)
        val undone = choose.execute("2026-10", F.sectorId, "02", null)
        assertTrue(undone.choices.isEmpty())
        assertEquals(76.9, undone.result.complianceIndicator["patientCommunication"])
        verify(exactly = 3) { audit.execute(any()) }
    }

    @Test fun `repetir a mesma escolha nao audita de novo`() {
        choose.execute("2026-10", F.sectorId, "02", "mudanca")
        choose.execute("2026-10", F.sectorId, "02", "mudanca")
        verify(exactly = 1) { audit.execute(any()) }
    }

    @Test fun `a escolha da publicacao vem so da propria unidade`() {
        choices[otherPeriodId] = mutableMapOf("02" to MonitoringIndicatorChoice(otherPeriodId, "02", "boletim", F.user.id, F.user.name, F.at))
        choose.execute("2026-10", F.sectorId, "02", "mudanca")
        val publish = PublishMonitoringIndicatorsUseCase(repository, indicators)
        publish.execute(unit)
        verify { indicators.execute(match<WriteMonitoringIndicatorsInput> { it.complianceIndicator["patientCommunication"] == 53.8 }) }
        // Sem escolha, a outra unidade segue como antes.
        choices.remove(period.id)
        publish.execute(unit)
        verify { indicators.execute(match<WriteMonitoringIndicatorsInput> { it.complianceIndicator["patientCommunication"] == 76.9 }) }
    }

    @Test fun `unidade aprovada nao troca a escolha`() {
        approved()
        val ex = assertFailsWith<MonitoringUnitApprovedException> { choose.execute("2026-10", F.sectorId, "02", "mudanca") }
        assertTrue(ex.message.contains("aprovada"))
        assertTrue(choices.isEmpty())
    }

    @Test fun `mes fechado nao troca a escolha, salvo administrador`() {
        every { organization.resolvePeriodForLaunch(period.id) } returns period.copy(status = PeriodStatus.CLOSED)
        assertFailsWith<MonitoringClosedException> { choose.execute("2026-10", F.sectorId, "02", "mudanca") }
        assertTrue(choices.isEmpty())
    }

    @Test fun `exige a permissao de enviar ou de aprovar e valida meta e pergunta`() {
        actor = actor.copy(permissions = setOf("MONITORING_PANEL_VIEW"))
        assertFailsWith<AccessDeniedException> { choose.execute("2026-10", F.sectorId, "02", "mudanca") }
        actor = actor.copy(role = Role.ADMIN, permissions = setOf("MONITORING_DISTRIBUTION_MANAGE"))
        assertEquals("mudanca", choose.execute("2026-10", F.sectorId, "02", "mudanca").choices.getValue("02").questionKey)
        assertFailsWith<ValidationException> { choose.execute("2026-10", F.sectorId, "05", "x") }
        assertFailsWith<ValidationException> { choose.execute("2026-10", F.sectorId, "06", "diaria") }
        assertFailsWith<ValidationException> { choose.execute("2026-10", F.sectorId, "02", "inexistente") }
    }
}
