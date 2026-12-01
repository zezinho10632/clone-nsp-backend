package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.adapter.rest.request.SetDashboardGoalRequest
import com.nsp.dashboard.reporting.usecase.command.SetDashboardGoalInput
import com.nsp.dashboard.reporting.usecase.command.SetDashboardGoalUseCase
import com.nsp.dashboard.reporting.usecase.query.GetDashboardGoalsQuery
import com.nsp.dashboard.reporting.usecase.query.GetNumberOriginQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import org.springframework.web.bind.annotation.*
import java.util.UUID

/** Metas do Dashboard por mês (Q1) e "de onde vem este número" (01/12/2026). */
@RestController
@RequestMapping("/reports")
class DashboardGoalsController(private val goals: GetDashboardGoalsQuery, private val setGoal: SetDashboardGoalUseCase, private val origin: GetNumberOriginQuery) {
    @GetMapping("/goals")
    @RequiresPermission("REPORT_VIEW", screenPermission = "DASHBOARD_VIEW")
    @Operation(operationId = "reportingGoals")
    fun goals(@RequestParam competence: String) = ApiResponse.ok(DashboardGoalsMapper.toResponse(goals.execute(competence)))

    /** Ensaio: os meses (Geral) que mudam de cor com a meta nova, sem gravar. */
    @PostMapping("/goals/{indicator}/check")
    @RequiresPermission("DASHBOARD_GOALS_MANAGE")
    @Operation(operationId = "reportingGoalCheck")
    fun check(@PathVariable indicator: String, @RequestBody request: SetDashboardGoalRequest) =
        ApiResponse.ok(DashboardGoalsMapper.toResponse(setGoal.execute(SetDashboardGoalInput(indicator, request.value, request.validFrom), dry = true)))

    @PutMapping("/goals/{indicator}")
    @RequiresPermission("DASHBOARD_GOALS_MANAGE")
    @Operation(operationId = "reportingGoalSet")
    fun set(@PathVariable indicator: String, @RequestBody request: SetDashboardGoalRequest) =
        ApiResponse.ok(DashboardGoalsMapper.toResponse(setGoal.execute(SetDashboardGoalInput(indicator, request.value, request.validFrom))), "Meta gravada")

    @GetMapping("/number-origin")
    @RequiresPermission("REPORT_VIEW", screenPermission = "DASHBOARD_VIEW")
    @Operation(operationId = "reportingNumberOrigin")
    fun numberOrigin(@RequestParam sectorId: UUID, @RequestParam year: Int, @RequestParam from: Int, @RequestParam to: Int) =
        ApiResponse.ok(origin.execute(sectorId, year, from, to).map(DashboardGoalsMapper::toResponse))
}
