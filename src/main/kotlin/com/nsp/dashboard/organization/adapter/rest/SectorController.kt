package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.SectorResponse
import com.nsp.dashboard.organization.usecase.command.*
import com.nsp.dashboard.organization.usecase.query.*
import com.nsp.dashboard.shared.web.*
import com.nsp.dashboard.shared.security.RequiresPermission
import jakarta.validation.Valid
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/sectors")
class SectorController(
    private val list: ListSectorsQuery,
    private val get: GetSectorQuery,
    private val create: CreateSectorUseCase,
    private val update: UpdateSectorUseCase,
    private val delete: DeleteSectorUseCase,
) {
    @GetMapping
    @RequiresPermission("SECTOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "sectorList")
    fun list(@RequestParam(required = false) page: Int?, @RequestParam(required = false) size: Int?): ApiResponse<PageResponse<SectorResponse>> =
        ApiResponse.ok(PageResponse.from(list.execute(PageParams.of(page, size, Sort.by("createdAt", "id"))), SectorMapper::toResponse))

    @GetMapping("/{id}")
    @RequiresPermission("SECTOR_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "sectorGet")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(SectorMapper.toResponse(get.execute(id)))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("SECTOR_CREATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "sectorCreate")
    fun create(@Valid @RequestBody request: CreateSectorRequest) =
        ApiResponse.ok(SectorMapper.toResponse(create.execute(SectorMapper.toInput(request))), "Setor criado com sucesso")

    // não observado: mensagem de atualização segue o padrão dos cadastros.
    @PatchMapping("/{id}")
    @RequiresPermission("SECTOR_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "sectorUpdate")
    fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdateSectorRequest) =
        ApiResponse.ok(SectorMapper.toResponse(update.execute(SectorMapper.toInput(id, request))), "Setor atualizado com sucesso")

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("SECTOR_DELETE", screenPermission = "SECTOR_CREATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "sectorDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(id)
}
