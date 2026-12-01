package com.nsp.dashboard.reporting.adapter.persistence

import com.nsp.dashboard.reporting.domain.DashboardGoal
import com.nsp.dashboard.reporting.domain.DashboardGoalIndicator
import com.nsp.dashboard.reporting.domain.DashboardGoals
import com.nsp.dashboard.reporting.usecase.port.DashboardGoalRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.util.UUID

@Repository
class DashboardGoalPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : DashboardGoalRepositoryPort {
    override fun all() = DashboardGoals(jdbc.query("SELECT indicator, goal, valid_from, changed_by, changed_by_name, changed_at FROM dashboard_goals", emptyMap<String, Any>()) { rs, _ ->
        DashboardGoal(DashboardGoalIndicator.of(rs.getString(1)), rs.getInt(2), rs.getString(3), rs.getObject(4, UUID::class.java), rs.getString(5), rs.getTimestamp(6).toInstant())
    })

    override fun save(goal: DashboardGoal) {
        jdbc.update("""INSERT INTO dashboard_goals(id, indicator, goal, valid_from, changed_by, changed_by_name, changed_at)
            VALUES (:id, :indicator, :goal, :from, :by, :name, :at)
            ON CONFLICT (indicator, coalesce(valid_from, '')) DO UPDATE SET goal = EXCLUDED.goal, changed_by = EXCLUDED.changed_by,
                changed_by_name = EXCLUDED.changed_by_name, changed_at = EXCLUDED.changed_at""",
            mapOf("id" to UUID.randomUUID(), "indicator" to goal.indicator.key, "goal" to goal.value, "from" to goal.validFrom,
                "by" to goal.by, "name" to goal.byName, "at" to Timestamp.from(goal.at)))
    }
}
