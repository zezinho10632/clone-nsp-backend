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
@RequestMapping("/notifications/growth-rates")
class NotificationGrowthRateController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("NOTIFICATION_GROWTH_RATE_CREATE", screenPermission = "NOTIFICATION_GROWTH_RATE_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationGrowthRateCreate")
    fun create(@Valid @RequestBody request: CreateNotificationGrowthRateRequest) = ApiResponse.ok(mapper.toNotificationGrowthRateResponse(create.execute(NotificationKind.GROWTH, mapper.toInput(request))), "Taxa de crescimento criada com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("NOTIFICATION_GROWTH_RATE_CREATE", screenPermission = "NOTIFICATION_GROWTH_RATE_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationGrowthRateBatch")
    fun batch(@Valid @RequestBody request: NotificationGrowthRateBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.GROWTH, request.items.map(mapper::toInput))), "Lote de taxas de crescimento processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("NOTIFICATION_GROWTH_RATE_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationGrowthRatePatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateNotificationGrowthRateRequest) = ApiResponse.ok(mapper.toNotificationGrowthRateResponse(update.execute(NotificationKind.GROWTH, id, mapper.toInput(request), request.baseUpdatedAt)), "Taxa de crescimento atualizada com sucesso")
    @GetMapping
    @RequiresPermission("NOTIFICATION_GROWTH_RATE_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "notificationGrowthRateList")
    fun list(@RequestParam sectorId: UUID, @RequestParam year: Int) = ApiResponse.ok(get.growthRate(sectorId, year)?.let(mapper::toNotificationGrowthRateResponse))
}
