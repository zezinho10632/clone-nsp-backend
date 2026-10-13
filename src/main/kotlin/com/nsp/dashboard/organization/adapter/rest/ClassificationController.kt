package com.nsp.dashboard.organization.adapter.rest

import com.nsp.dashboard.organization.adapter.rest.request.*
import com.nsp.dashboard.organization.adapter.rest.response.ClassificationResponse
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
@RequestMapping("/classifications")
class ClassificationController(
    private val list: ListClassificationsQuery,
    private val get: GetClassificationQuery,
    private val create: CreateClassificationUseCase,
    private val update: UpdateClassificationUseCase,
    private val delete: DeleteClassificationUseCase,
) {
    @GetMapping
    @RequiresPermission("CLASSIFICATION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "classificationList")
    fun list(@RequestParam(required = false) page: Int?, @RequestParam(required = false) size: Int?): ApiResponse<PageResponse<ClassificationResponse>> =
        ApiResponse.ok(PageResponse.from(list.execute(PageParams.of(page, size, Sort.by("createdAt", "id"))), ClassificationMapper::toResponse))

    @GetMapping("/{id}")
    @RequiresPermission("CLASSIFICATION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "classificationGet")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(ClassificationMapper.toResponse(get.execute(id)))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("CLASSIFICATION_CREATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "classificationCreate")
    fun create(@Valid @RequestBody request: CreateClassificationRequest) =
        ApiResponse.ok(ClassificationMapper.toResponse(create.execute(ClassificationMapper.toInput(request))), "Classificação criada com sucesso")

    @PatchMapping("/{id}")
    @RequiresPermission("CLASSIFICATION_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "classificationUpdate")
    fun update(@PathVariable id: UUID, @Valid @RequestBody request: UpdateClassificationRequest) =
        ApiResponse.ok(ClassificationMapper.toResponse(update.execute(ClassificationMapper.toInput(id, request))), "Classificação atualizada com sucesso")

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("CLASSIFICATION_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "classificationDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(id)
}
