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
@RequestMapping("/notifications/self-notifications")
class SelfNotificationController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("SELF_NOTIFICATION_CREATE", screenPermission = "SELF_NOTIFICATION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "selfNotificationCreate")
    fun create(@Valid @RequestBody request: CreateSelfNotificationRequest) = ApiResponse.ok(mapper.toSelfNotificationResponse(create.execute(NotificationKind.SELF, mapper.toInput(request))), "Auto-Notificação criada com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("SELF_NOTIFICATION_CREATE", screenPermission = "SELF_NOTIFICATION_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "selfNotificationBatch")
    fun batch(@Valid @RequestBody request: SelfNotificationBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.SELF, request.items.map(mapper::toInput))), "Lote de auto-notificações processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("SELF_NOTIFICATION_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "selfNotificationPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateSelfNotificationRequest) = ApiResponse.ok(mapper.toSelfNotificationResponse(update.execute(NotificationKind.SELF, id, mapper.toInput(request), request.baseUpdatedAt)), "Auto-Notificação atualizada com sucesso")
}
