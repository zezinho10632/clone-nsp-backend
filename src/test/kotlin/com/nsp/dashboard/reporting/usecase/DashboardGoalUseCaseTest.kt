package com.nsp.dashboard.reporting.usecase

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.reporting.domain.*
import com.nsp.dashboard.reporting.usecase.command.SetDashboardGoalInput
import com.nsp.dashboard.reporting.usecase.command.SetDashboardGoalUseCase
import com.nsp.dashboard.reporting.usecase.port.DashboardGoalRepositoryPort
import com.nsp.dashboard.reporting.usecase.query.DashboardReport
import com.nsp.dashboard.reporting.usecase.query.GetDashboardGoalsQuery
import com.nsp.dashboard.reporting.usecase.query.GetDashboardReportQuery
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import io.mockk.*
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class DashboardGoalUseCaseTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
    private val saved = mutableListOf<DashboardGoal>()
    private val today = DashboardGoalIndicator.entries.mapIndexed { i, it -> DashboardGoal(it, intArrayOf(90, 80, 90, 90, 95, 80, 95, 80)[i], null, null, "Sistema", clock.instant()) }
    private val repository = object : DashboardGoalRepositoryPort {
        override fun all() = DashboardGoals(today + saved)
        override fun save(goal: DashboardGoal) { saved.removeAll { it.indicator == goal.indicator && it.validFrom == goal.validFrom }; saved += goal }
    }
    private val admin = AuthenticatedUser(UUID.randomUUID(), "admin@exemplo.test", "Admin Fictício", Role.ADMIN, setOf("DASHBOARD_GOALS_MANAGE"))
    private val manager = admin.copy(role = Role.MANAGER, permissions = setOf("DASHBOARD_VIEW"))
    private val current = mockk<CurrentUserProvider>()
    private val audit = mockk<RegisterAuditEntryUseCase>(relaxed = true)
    private val dashboard = mockk<GetDashboardReportQuery>()
    private val useCase = SetDashboardGoalUseCase(repository, current, dashboard, audit, clock)

    /** Pulseira completa do Geral em 2025: 99 em janeiro, 85 em fevereiro, 70 em março; os demais meses sem lançamento. */
    private fun report2025() = DashboardReport(2025, null, (1..12).map { month ->
        mapOf("month" to month, "complianceIndicator" to when (month) { 1 -> mapOf("completeWristband" to 99.0); 2 -> mapOf("completeWristband" to 85.0); 3 -> mapOf("completeWristband" to 70.0); else -> null })
    })
    private fun setUp(user: AuthenticatedUser = admin) { every { current.require() } returns user; every { dashboard.execute(any(), null) } answers { val year = firstArg<List<Int>>().first(); listOf(if (year == 2025) report2025() else DashboardReport(year, null, emptyList())) } }

    @Test fun `a V41 grava exatamente os valores de hoje desde sempre e nada muda em nenhum mes`() {
        val view = GetDashboardGoalsQuery(repository)
        for (month in listOf("2000-01", "2025-06", "2026-12", "2030-01")) {
            assertEquals(listOf(90, 80, 90, 90, 95, 80, 95, 80), view.execute(month).goals.map { it.inForce!!.value }, month)
        }
        assertEquals(listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessmentAdmission", "fallRiskAssessment", "pressureInjuryRiskAssessmentAdmission", "pressureInjuryRiskAssessment"),
            view.execute("2026-12").goals.map { it.indicator.key })
        assertFailsWith<ValidationException> { view.execute("2026-13") }
    }
    @Test fun `ensaio mostra so os meses que mudam de cor e nao grava nem audita`() {
        setUp()
        val change = useCase.execute(SetDashboardGoalInput("completeWristband", 80, "2025-01"), dry = true)
        // 99 fica na meta nos dois casos; 85 passa de "perto" para "na meta"; 70 passa de "abaixo" para "perto".
        assertEquals(listOf("2025-02", "2025-03"), change.months.map { it.competence })
        assertEquals(GoalBand.NEAR to GoalBand.ON_GOAL, change.months[0].before to change.months[0].after)
        assertEquals(GoalBand.BELOW to GoalBand.NEAR, change.months[1].before to change.months[1].after)
        assertEquals(90, change.before?.value)
        assertTrue(saved.isEmpty()); verify { audit wasNot Called }
    }
    @Test fun `gravar vale a partir do mes escolhido, audita e deixa o passado como estava`() {
        setUp()
        val change = useCase.execute(SetDashboardGoalInput("completeWristband", 80, "2025-03"))
        assertEquals(listOf("2025-03"), change.months.map { it.competence })
        val goals = repository.all()
        assertEquals(90, goals.inForce(DashboardGoalIndicator.COMPLETE_WRISTBAND, "2025-02")?.value)
        assertEquals(80, goals.inForce(DashboardGoalIndicator.COMPLETE_WRISTBAND, "2025-03")?.value)
        assertEquals("Admin Fictício", saved.single().byName)
        val entry = slot<RegisterAuditEntryInput>(); verify { audit.execute(capture(entry)) }
        assertEquals(AuditAction.UPDATE, entry.captured.action); assertEquals("DashboardGoal", entry.captured.resource)
        assertTrue(entry.captured.details.contains("90% → 80%") && entry.captured.details.contains("2025-03"), entry.captured.details)
        assertEquals(3, entry.captured.periodMonth); assertEquals(2025, entry.captured.periodYear)
    }
    @Test fun `uma mudanca ja gravada adiante limita ate onde a nova alcanca`() {
        setUp()
        useCase.execute(SetDashboardGoalInput("completeWristband", 95, "2025-03"))
        val change = useCase.execute(SetDashboardGoalInput("completeWristband", 80, "2025-01"), dry = true)
        assertEquals("2025-03", change.untilCompetence)
        assertEquals(listOf("2025-02"), change.months.map { it.competence })
    }
    @Test fun `so o administrador muda e o valor precisa ser valido`() {
        setUp(manager)
        assertFailsWith<AccessDeniedException> { useCase.execute(SetDashboardGoalInput("completeWristband", 80, "2025-03")) }
        setUp()
        for (input in listOf(SetDashboardGoalInput("completeWristband", 101, "2025-03"), SetDashboardGoalInput("completeWristband", -1, "2025-03"),
            SetDashboardGoalInput("completeWristband", 80, "2025-3"), SetDashboardGoalInput("outro", 80, "2025-03"),
            SetDashboardGoalInput("completeWristband", 90, "2025-03")))
            assertFailsWith<ValidationException>(input.toString()) { useCase.execute(input) }
        assertTrue(saved.isEmpty())
    }
}
