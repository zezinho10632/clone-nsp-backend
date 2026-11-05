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
@RequestMapping("/indicators/fall-risk")
class FallRiskAssessmentController(
    private val create: CreateIndicatorUseCase,
    private val batch: UpsertIndicatorBatchUseCase,
    private val sumIssues: ListRiskSumIssuesQuery,
    private val update: UpdateFallRiskAssessmentUseCase,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("FALL_RISK_INDICATOR_CREATE", screenPermission = "FALL_RISK_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "fallRiskAssessmentCreate")
    fun create(@Valid @RequestBody request: CreateFallRiskAssessmentRequest) =
        ApiResponse.ok(IndicatorMapper.toFallRiskAssessmentResponse(create.execute(IndicatorKind.FALL_RISK, IndicatorMapper.toInput(request))), "Indicador de risco de queda salvo com sucesso")

    @PostMapping("/batch")
    @RequiresPermission("FALL_RISK_INDICATOR_CREATE", screenPermission = "FALL_RISK_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "fallRiskAssessmentBatch")
    fun batch(@Valid @RequestBody request: FallRiskAssessmentBatchRequest) =
        ApiResponse.ok(IndicatorMapper.toResponse(batch.execute(IndicatorKind.FALL_RISK, request.items.map(IndicatorMapper::toInput))), "Lote de risco de queda processado")

    // PATCH demonstrado no código recuperado; mensagem de sucesso não observada.
    @PatchMapping("/{id}")
    @RequiresPermission("FALL_RISK_INDICATOR_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "fallRiskAssessmentPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateFallRiskAssessmentRequest) =
        ApiResponse.ok(IndicatorMapper.toFallRiskAssessmentResponse(update.execute(id, IndicatorMapper.toInput(request), request.baseUpdatedAt)), "Indicador de risco de queda atualizado com sucesso")

    /** Lançamentos cujos níveis de risco não somam 100%; a tela só avisa. */
    @GetMapping("/sum-check")
    @RequiresPermission("FALL_RISK_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "fallRiskAssessmentSumCheck")
    fun sumCheck() = ApiResponse.ok(sumIssues.execute(IndicatorKind.FALL_RISK).map(IndicatorMapper::toRiskSumIssueResponse))
}
