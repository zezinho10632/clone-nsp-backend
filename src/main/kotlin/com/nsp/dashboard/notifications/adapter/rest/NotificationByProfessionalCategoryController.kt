package com.nsp.dashboard.notifications.adapter.rest

import com.nsp.dashboard.notifications.adapter.rest.request.*
import com.nsp.dashboard.notifications.adapter.rest.response.*
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.*
import com.nsp.dashboard.notifications.usecase.query.*
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/notifications/professional-categories")
class NotificationByProfessionalCategoryController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    // não observado: mensagem individual segue padrão dos demais recursos.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE", screenPermission = "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByProfessionalCategoryCreate")
    fun create(@Valid @RequestBody request: CreateNotificationByProfessionalCategoryRequest) = ApiResponse.ok(mapper.toNotificationByProfessionalCategoryResponse(create.execute(NotificationKind.PROFESSIONAL_CATEGORY, mapper.toInput(request))), "Notificação por categoria profissional criada com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE", screenPermission = "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByProfessionalCategoryBatch")
    fun batch(@Valid @RequestBody request: NotificationByProfessionalCategoryBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.PROFESSIONAL_CATEGORY, request.items.map(mapper::toInput))), "Lote de notificações por categoria profissional processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("NOTIFICATION_BY_PROFESSIONAL_CATEGORY_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByProfessionalCategoryPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateNotificationByProfessionalCategoryRequest) = ApiResponse.ok(mapper.toNotificationByProfessionalCategoryResponse(update.execute(NotificationKind.PROFESSIONAL_CATEGORY, id, mapper.toInput(request), request.baseUpdatedAt)), "Notificação por categoria profissional atualizada com sucesso")
    // não observado: resposta de DELETE segue 204 dos cadastros.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("NOTIFICATION_BY_PROFESSIONAL_CATEGORY_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByProfessionalCategoryDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(NotificationKind.PROFESSIONAL_CATEGORY, id)
}
