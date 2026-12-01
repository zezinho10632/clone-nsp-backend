package com.nsp.dashboard.reporting.usecase.port

import com.nsp.dashboard.reporting.domain.DashboardGoal
import com.nsp.dashboard.reporting.domain.DashboardGoals

interface DashboardGoalRepositoryPort {
    fun all(): DashboardGoals
    /** Mesmo indicador e mesmo início substitui; início novo acrescenta. */
    fun save(goal: DashboardGoal)
}
