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
@RequestMapping("/notifications/totals")
class NotificationTotalController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("NOTIFICATION_TOTAL_CREATE", screenPermission = "NOTIFICATION_TOTAL_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationTotalCreate")
    fun create(@Valid @RequestBody request: CreateNotificationTotalRequest) = ApiResponse.ok(mapper.toNotificationTotalResponse(create.execute(NotificationKind.TOTAL, mapper.toInput(request))), "Notificação total criada com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("NOTIFICATION_TOTAL_CREATE", screenPermission = "NOTIFICATION_TOTAL_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationTotalBatch")
    fun batch(@Valid @RequestBody request: NotificationTotalBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.TOTAL, request.items.map(mapper::toInput))), "Lote de notificações totais processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("NOTIFICATION_TOTAL_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationTotalPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateNotificationTotalRequest) = ApiResponse.ok(mapper.toNotificationTotalResponse(update.execute(NotificationKind.TOTAL, id, mapper.toInput(request), request.baseUpdatedAt)), "Notificação total atualizada com sucesso")
    @GetMapping("/{id}")
    @RequiresPermission("NOTIFICATION_TOTAL_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationTotalGet")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(mapper.toNotificationTotalResponse(get.execute(NotificationKind.TOTAL, id)))
}
