package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.usecase.command.*
import com.nsp.dashboard.organization.usecase.query.*
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.*
import jakarta.validation.Valid
import org.springframework.data.domain.Sort
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/periods")
class PeriodController(
    private val list: ListPeriodsQuery,
    private val get: GetPeriodQuery,
    private val sectors: GetSectorQuery,
    private val create: CreatePeriodsUseCase,
    private val update: UpdatePeriodStatusUseCase,
) {
    // não observado: default FLAT de 100 mantém a coleta observada de 36 competências sem truncá-la.
    @GetMapping
    @RequiresPermission("PERIOD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "periodList")
    fun list(@RequestParam(required = false) sectorId: UUID?, @RequestParam(required = false) sectorIds: List<UUID>?, @RequestParam(required = false) year: Int?,
             @RequestParam(required = false) page: Int?, @RequestParam(required = false) size: Int?) =
        ApiResponse.ok(PeriodMapper.toResponse(list.execute(sectorIds, year, PageParams.of(page, size ?: if (sectorId != null) 100 else null, Sort.by("sectorId").and(Sort.by(Sort.Direction.DESC, "year")).and(Sort.by(Sort.Direction.DESC, "month")).and(Sort.by("id"))), sectorId)))

    @GetMapping("/{id}")
    @RequiresPermission("PERIOD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "periodGet")
    fun get(@PathVariable id: UUID) = get.execute(id).let { ApiResponse.ok(PeriodMapper.toResponse(it, sectors.execute(it.sectorId).name)) }

    @PostMapping
    @RequiresPermission("PERIOD_BATCH")
    @io.swagger.v3.oas.annotations.Operation(operationId = "periodCreate")
    fun create(@Valid @RequestBody request: CreatePeriodsRequest) =
        ApiResponse.ok(PeriodMapper.toResponse(create.execute(PeriodMapper.toInput(request))), "Períodos criados com sucesso")

    @PatchMapping("/{id}")
    @RequiresPermission("PERIOD_PATCH")
    @io.swagger.v3.oas.annotations.Operation(operationId = "periodUpdate")
    fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdatePeriodStatusRequest) =
        update.execute(PeriodMapper.toInput(id, request)).let {
            // não observado: resposta do PATCH usa entidade completa e mensagem do padrão de atualização.
            ApiResponse.ok(PeriodMapper.toResponse(it, sectors.execute(it.sectorId).name), "Período atualizado com sucesso")
        }
}
