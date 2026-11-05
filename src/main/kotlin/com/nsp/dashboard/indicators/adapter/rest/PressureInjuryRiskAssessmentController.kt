package com.nsp.dashboard.indicators.adapter.rest

import com.nsp.dashboard.indicators.adapter.rest.request.*
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.indicators.usecase.query.*
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/indicators/pressure-injury")
class PressureInjuryRiskAssessmentController(
    private val create: CreateIndicatorUseCase,
    private val batch: UpsertIndicatorBatchUseCase,
    private val sumIssues: ListRiskSumIssuesQuery,
    private val update: UpdatePressureInjuryRiskAssessmentUseCase,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("PRESSURE_INJURY_INDICATOR_CREATE", screenPermission = "PRESSURE_INJURY_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "pressureInjuryRiskAssessmentCreate")
    fun create(@Valid @RequestBody request: CreatePressureInjuryRiskAssessmentRequest) =
        ApiResponse.ok(IndicatorMapper.toPressureInjuryRiskAssessmentResponse(create.execute(IndicatorKind.PRESSURE_INJURY, IndicatorMapper.toInput(request))), "Indicador de risco de LPP salvo com sucesso")

    @PostMapping("/batch")
    @RequiresPermission("PRESSURE_INJURY_INDICATOR_CREATE", screenPermission = "PRESSURE_INJURY_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "pressureInjuryRiskAssessmentBatch")
    fun batch(@Valid @RequestBody request: PressureInjuryRiskAssessmentBatchRequest) =
        ApiResponse.ok(IndicatorMapper.toResponse(batch.execute(IndicatorKind.PRESSURE_INJURY, request.items.map(IndicatorMapper::toInput))), "Lote de risco de lesão por pressão processado")

    // PATCH demonstrado no código recuperado; mensagem de sucesso não observada.
    @PatchMapping("/{id}")
    @RequiresPermission("PRESSURE_INJURY_INDICATOR_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "pressureInjuryRiskAssessmentPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdatePressureInjuryRiskAssessmentRequest) =
        ApiResponse.ok(IndicatorMapper.toPressureInjuryRiskAssessmentResponse(update.execute(id, IndicatorMapper.toInput(request), request.baseUpdatedAt)), "Indicador de risco de LPP atualizado com sucesso")

    /** Lançamentos cujos níveis de risco não somam 100%; a tela só avisa. */
    @GetMapping("/sum-check")
    @RequiresPermission("PRESSURE_INJURY_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "pressureInjuryRiskAssessmentSumCheck")
    fun sumCheck() = ApiResponse.ok(sumIssues.execute(IndicatorKind.PRESSURE_INJURY).map(IndicatorMapper::toRiskSumIssueResponse))
}
