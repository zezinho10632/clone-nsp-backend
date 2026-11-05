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
@RequestMapping("/indicators/compliance")
class ComplianceIndicatorController(
    private val create: CreateIndicatorUseCase,
    private val batch: UpsertIndicatorBatchUseCase,
    private val get: GetIndicatorQuery,
    private val update: UpdateComplianceIndicatorUseCase,
    private val delete: DeleteComplianceIndicatorUseCase,
) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("COMPLIANCE_INDICATOR_CREATE", screenPermission = "COMPLIANCE_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "complianceIndicatorCreate")
    fun create(@Valid @RequestBody request: CreateComplianceIndicatorRequest) =
        ApiResponse.ok(IndicatorMapper.toComplianceIndicatorResponse(create.execute(IndicatorKind.COMPLIANCE, IndicatorMapper.toInput(request))), "Indicador de conformidade salvo com sucesso")

    @PostMapping("/batch")
    @RequiresPermission("COMPLIANCE_INDICATOR_CREATE", screenPermission = "COMPLIANCE_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "complianceIndicatorBatch")
    fun batch(@Valid @RequestBody request: ComplianceIndicatorBatchRequest) =
        ApiResponse.ok(IndicatorMapper.toResponse(batch.execute(IndicatorKind.COMPLIANCE, request.items.map(IndicatorMapper::toInput))), "Lote de compliance processado")

    @GetMapping("/{id}")
    @RequiresPermission("COMPLIANCE_INDICATOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "complianceIndicatorGet")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(IndicatorMapper.toComplianceIndicatorResponse(get.execute(IndicatorKind.COMPLIANCE, id)))

    // não observado: mensagem de atualização segue o padrão das escritas.
    @PatchMapping("/{id}")
    @RequiresPermission("COMPLIANCE_INDICATOR_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "complianceIndicatorPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateComplianceIndicatorRequest) =
        ApiResponse.ok(IndicatorMapper.toComplianceIndicatorResponse(update.execute(id, IndicatorMapper.toInput(request), request.baseUpdatedAt)), "Indicador de conformidade atualizado com sucesso")

    // não observado: critério exige DELETE; catálogo só oferece UPDATE para essa escrita.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("COMPLIANCE_INDICATOR_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "complianceIndicatorDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(id)

}
