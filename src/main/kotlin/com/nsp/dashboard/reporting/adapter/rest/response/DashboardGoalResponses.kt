package com.nsp.dashboard.reporting.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant

/** `validFrom` nulo = vale desde sempre; `changedByName` "Sistema" = a carga inicial (V41). */
@JsonPropertyOrder("value", "validFrom", "changedByName", "changedAt")
data class DashboardGoalResponse(val value: Int, val validFrom: String?, val changedByName: String, val changedAt: Instant)
@JsonPropertyOrder("indicator", "label", "inForce", "history")
data class DashboardGoalStateResponse(val indicator: String, val label: String, val inForce: DashboardGoalResponse?, val history: List<DashboardGoalResponse>)
@JsonPropertyOrder("competence", "goals")
data class DashboardGoalsResponse(val competence: String, val goals: List<DashboardGoalStateResponse>)
@JsonPropertyOrder("competence", "value", "before", "after")
data class DashboardGoalMonthChangeResponse(val competence: String, val value: Double, val before: String, val after: String)
/** `untilCompetence` = véspera da próxima mudança já gravada (a nova meta vale até lá); nulo = sem mudança depois. */
@JsonPropertyOrder("indicator", "label", "value", "validFrom", "previousValue", "untilCompetence", "months")
data class DashboardGoalChangeResponse(val indicator: String, val label: String, val value: Int, val validFrom: String, val previousValue: Int?, val untilCompetence: String?, val months: List<DashboardGoalMonthChangeResponse>)

@JsonPropertyOrder("competence", "month", "kind", "byName", "at", "responsibleName", "approvedByName", "approvedAt", "lastChangeAt")
data class NumberOriginMonthResponse(val competence: String, val month: Int, val kind: String, val byName: String?, val at: Instant?,
    val responsibleName: String?, val approvedByName: String?, val approvedAt: Instant?, val lastChangeAt: Instant?)
