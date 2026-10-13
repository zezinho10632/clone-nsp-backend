package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.ProfessionalCategoryResponse
import com.nsp.dashboard.organization.usecase.command.*
import com.nsp.dashboard.organization.usecase.query.*
import com.nsp.dashboard.shared.web.*
import com.nsp.dashboard.shared.security.RequiresPermission
import jakarta.validation.Valid
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

// não observado: mensagens de escrita seguem o padrão dos cadastros.
@RestController
@RequestMapping("/professional-categories")
class ProfessionalCategoryController(
    private val list: ListProfessionalCategoriesQuery,
    private val get: GetProfessionalCategoryQuery,
    private val create: CreateProfessionalCategoryUseCase,
    private val update: UpdateProfessionalCategoryUseCase,
    private val delete: DeleteProfessionalCategoryUseCase,
) {
    @GetMapping
    @RequiresPermission("PROFESSIONAL_CATEGORY_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "professionalCategoryList")
    fun list(@RequestParam(required = false) page: Int?, @RequestParam(required = false) size: Int?): ApiResponse<PageResponse<ProfessionalCategoryResponse>> =
        ApiResponse.ok(PageResponse.from(list.execute(PageParams.of(page, size, Sort.by("createdAt", "id"))), ProfessionalCategoryMapper::toResponse))

    @GetMapping("/{id}")
    @RequiresPermission("PROFESSIONAL_CATEGORY_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "professionalCategoryGet")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(ProfessionalCategoryMapper.toResponse(get.execute(id)))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("PROFESSIONAL_CATEGORY_CREATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "professionalCategoryCreate")
    fun create(@Valid @RequestBody request: CreateProfessionalCategoryRequest) =
        ApiResponse.ok(ProfessionalCategoryMapper.toResponse(create.execute(ProfessionalCategoryMapper.toInput(request))), "Categoria profissional criada com sucesso")

    @PatchMapping("/{id}")
    @RequiresPermission("PROFESSIONAL_CATEGORY_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "professionalCategoryUpdate")
    fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdateProfessionalCategoryRequest) =
        ApiResponse.ok(ProfessionalCategoryMapper.toResponse(update.execute(ProfessionalCategoryMapper.toInput(id, request))), "Categoria profissional atualizada com sucesso")

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("PROFESSIONAL_CATEGORY_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "professionalCategoryDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(id)
}
