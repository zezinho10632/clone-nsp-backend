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
@RequestMapping("/notifications/descriptions")
class NotificationByDescriptionController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    // não observado: mensagem individual segue padrão dos demais recursos.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("NOTIFICATION_BY_DESCRIPTION_CREATE", screenPermission = "NOTIFICATION_BY_DESCRIPTION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByDescriptionCreate")
    fun create(@Valid @RequestBody request: CreateNotificationByDescriptionRequest) = ApiResponse.ok(mapper.toNotificationByDescriptionResponse(create.execute(NotificationKind.DESCRIPTION, mapper.toInput(request))), "Notificação por descrição criada com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("NOTIFICATION_BY_DESCRIPTION_CREATE", screenPermission = "NOTIFICATION_BY_DESCRIPTION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByDescriptionBatch")
    fun batch(@Valid @RequestBody request: NotificationByDescriptionBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.DESCRIPTION, request.items.map(mapper::toInput))), "Lote de notificações por descrição processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("NOTIFICATION_BY_DESCRIPTION_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByDescriptionPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateNotificationByDescriptionRequest) = ApiResponse.ok(mapper.toNotificationByDescriptionResponse(update.execute(NotificationKind.DESCRIPTION, id, mapper.toInput(request), request.baseUpdatedAt)), "Notificação por descrição atualizada com sucesso")
    // não observado: resposta de DELETE segue 204 dos cadastros.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("NOTIFICATION_BY_DESCRIPTION_DELETE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationByDescriptionDelete")
    fun delete(@PathVariable id: UUID) = delete.execute(NotificationKind.DESCRIPTION, id)
}
