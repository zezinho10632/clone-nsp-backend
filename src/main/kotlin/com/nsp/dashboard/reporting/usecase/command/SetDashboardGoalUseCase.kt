package com.nsp.dashboard.reporting.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.reporting.domain.*
import com.nsp.dashboard.reporting.usecase.port.DashboardGoalRepositoryPort
import com.nsp.dashboard.reporting.usecase.query.GetDashboardReportQuery
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

data class SetDashboardGoalInput(val indicator: String, val value: Int, val validFrom: String)

/** Um mês do Dashboard (todas as unidades juntas, a visão "Geral") cuja cor frente à meta muda com a nova meta. */
data class DashboardGoalMonthChange(val competence: String, val value: Double, val before: GoalBand, val after: GoalBand)
data class DashboardGoalChange(val goal: DashboardGoal, val before: DashboardGoal?, val untilCompetence: String?, val months: List<DashboardGoalMonthChange>)

/**
 * Muda a meta de um indicador do Dashboard a partir de uma competência (Q1 do Douglas, 01/12/2026). Os meses anteriores ao início não mudam.
 * `dry` = ensaio: devolve os meses que mudam de cor sem gravar. Só o administrador (`DASHBOARD_GOALS_MANAGE`). Gravar é auditado.
 * "Mês que muda de cor" é lido no Geral do Dashboard, com o dado que já está lançado; unidades isoladas podem mudar de cor em outros meses.
 */
@Component
class SetDashboardGoalUseCase(
    private val repository: DashboardGoalRepositoryPort, private val current: CurrentUserProvider, private val dashboard: GetDashboardReportQuery,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional
    fun execute(input: SetDashboardGoalInput, dry: Boolean = false): DashboardGoalChange {
        val user = current.require()
        if (!user.has("DASHBOARD_GOALS_MANAGE")) throw AccessDeniedException()
        try {
            val indicator = DashboardGoalIndicator.of(input.indicator)
            if (input.value !in 0..100) throw DashboardGoalInvalid("value", "A meta vai de 0 a 100%")
            val start = GoalCompetence.parse(input.validFrom)
            val goals = repository.all()
            val before = goals.inForce(indicator, input.validFrom)
            if (before != null && before.value == input.value) throw DashboardGoalInvalid("value", "${indicator.label} já tem essa meta a partir desse mês")
            val next = goals.nextStart(indicator, input.validFrom)
            val goal = DashboardGoal(indicator, input.value, input.validFrom, user.id, user.name, clock.instant().truncatedTo(ChronoUnit.MICROS))
            val last = listOfNotNull(YearMonth.now(clock.withZone(ZoneOffset.UTC)), next?.let { GoalCompetence.parse(it).minusMonths(1) }).min()
            val change = DashboardGoalChange(goal, before, next, months(indicator, goals, start, last, input.value))
            if (dry) return change
            repository.save(goal)
            audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "DashboardGoal",
                "Meta de ${indicator.label}: ${before?.value ?: "sem meta"}% → ${goal.value}%, a partir de ${input.validFrom}", start.monthValue, start.year))
            return change
        } catch (e: DashboardGoalInvalid) { throw ValidationException(e.field, e.message ?: "Valor inválido") }
    }

    private fun months(indicator: DashboardGoalIndicator, goals: DashboardGoals, start: YearMonth, last: YearMonth, value: Int): List<DashboardGoalMonthChange> {
        if (last.isBefore(start)) return emptyList()
        val byMonth = (start.year..last.year).associateWith { year -> dashboard.execute(listOf(year), null).first().periods.associateBy { (it["month"] as Number).toInt() } }
        return generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.mapNotNull { month ->
            val period = byMonth[month.year]?.get(month.monthValue) ?: return@mapNotNull null
            val reading = read(indicator, period) ?: return@mapNotNull null
            val current = goals.inForce(indicator, month.toString())?.value ?: return@mapNotNull null
            val old = GoalBand.of(reading, current); val new = GoalBand.of(reading, value)
            if (old == new) null else DashboardGoalMonthChange(month.toString(), reading, old, new)
        }.toList()
    }

    /** O mesmo número que o cartão mostra: a admissão lê o "avaliado na admissão" do risco e só então o da conformidade. */
    @Suppress("UNCHECKED_CAST")
    private fun read(indicator: DashboardGoalIndicator, period: Map<String, Any?>): Double? {
        fun values(name: String) = period[name] as? Map<String, Any?>
        fun number(map: Map<String, Any?>?, key: String) = (map?.get(key) as? Number)?.toDouble()
        return when (indicator) {
            DashboardGoalIndicator.FALL_RISK_ADMISSION -> number(values("fallRiskAssessment"), "assessedOnAdmission") ?: number(values("complianceIndicator"), indicator.key)
            DashboardGoalIndicator.PRESSURE_INJURY_ADMISSION -> number(values("pressureInjuryRiskAssessment"), "assessedOnAdmission") ?: number(values("complianceIndicator"), indicator.key)
            else -> number(values("complianceIndicator"), indicator.key)
        }
    }
}
