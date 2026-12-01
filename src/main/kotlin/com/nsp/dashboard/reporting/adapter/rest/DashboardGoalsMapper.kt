package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.adapter.rest.response.*
import com.nsp.dashboard.reporting.domain.DashboardGoal
import com.nsp.dashboard.reporting.usecase.command.DashboardGoalChange
import com.nsp.dashboard.reporting.usecase.query.DashboardGoalsView
import com.nsp.dashboard.reporting.usecase.query.NumberOriginMonth

object DashboardGoalsMapper {
    private fun goal(g: DashboardGoal) = DashboardGoalResponse(g.value, g.validFrom, g.byName, g.at)
    fun toResponse(view: DashboardGoalsView) = DashboardGoalsResponse(view.competence, view.goals.map {
        DashboardGoalStateResponse(it.indicator.key, it.indicator.label, it.inForce?.let(::goal), it.history.map(::goal))
    })
    fun toResponse(change: DashboardGoalChange) = DashboardGoalChangeResponse(change.goal.indicator.key, change.goal.indicator.label, change.goal.value,
        requireNotNull(change.goal.validFrom), change.before?.value, change.untilCompetence,
        change.months.map { DashboardGoalMonthChangeResponse(it.competence, it.value, it.before.name, it.after.name) })
    fun toResponse(month: NumberOriginMonth) = NumberOriginMonthResponse(month.competence, month.month, month.kind.name, month.byName, month.at,
        month.responsibleName, month.approvedByName, month.approvedAt, month.lastChangeAt)
}
