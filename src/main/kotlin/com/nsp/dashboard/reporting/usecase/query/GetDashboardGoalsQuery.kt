package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.reporting.domain.DashboardGoal
import com.nsp.dashboard.reporting.domain.DashboardGoalIndicator
import com.nsp.dashboard.reporting.domain.DashboardGoalInvalid
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.reporting.domain.GoalCompetence
import com.nsp.dashboard.reporting.usecase.port.DashboardGoalRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class DashboardGoalState(val indicator: DashboardGoalIndicator, val inForce: DashboardGoal?, val history: List<DashboardGoal>)
data class DashboardGoalsView(val competence: String, val goals: List<DashboardGoalState>)

/** Metas em vigor num mês (e o histórico de cada uma). Leitura aberta a quem vê o Dashboard: as telas precisam delas para pintar. */
@Component
class GetDashboardGoalsQuery(private val repository: DashboardGoalRepositoryPort) {
    @Transactional(readOnly = true)
    fun execute(competence: String): DashboardGoalsView {
        try { GoalCompetence.parse(competence) } catch (e: DashboardGoalInvalid) { throw ValidationException(e.field, e.message ?: "Mês inválido") }
        val goals = repository.all()
        return DashboardGoalsView(competence, DashboardGoalIndicator.entries.map { DashboardGoalState(it, goals.inForce(it, competence), goals.history(it)) })
    }
}
