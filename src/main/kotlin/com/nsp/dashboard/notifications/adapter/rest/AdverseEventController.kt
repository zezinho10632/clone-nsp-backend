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
@RequestMapping("/notifications/adverse-events")
class AdverseEventController(private val create: CreateNotificationUseCase, private val batch: UpsertNotificationBatchUseCase,
    private val update: UpdateNotificationUseCase, private val get: GetNotificationQuery, private val delete: DeleteNotificationUseCase,
    private val mapper: NotificationMapper, private val report: ReadAdverseEventReportQuery) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission("ADVERSE_EVENT_CREATE", screenPermission = "ADVERSE_EVENT_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "adverseEventCreate")
    fun create(@Valid @RequestBody request: CreateAdverseEventRequest) = ApiResponse.ok(mapper.toAdverseEventResponse(create.execute(NotificationKind.ADVERSE, mapper.toInput(request))), "Evento adverso registrado com sucesso")

    // não observado: mensagens sem captura seguem o padrão por recurso do acervo.
    @PostMapping("/batch")
    @RequiresPermission("ADVERSE_EVENT_CREATE", screenPermission = "ADVERSE_EVENT_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "adverseEventBatch")
    fun batch(@Valid @RequestBody request: AdverseEventBatchRequest) = ApiResponse.ok(mapper.toResponse(batch.execute(NotificationKind.ADVERSE, request.items.map(mapper::toInput))), "Lote de eventos adversos processado")

    // não observado: mensagem PATCH segue padrão de sucesso por recurso.
    @PatchMapping("/{id}")
    @RequiresPermission("ADVERSE_EVENT_UPDATE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "adverseEventPatch")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody request: UpdateAdverseEventRequest) = ApiResponse.ok(mapper.toAdverseEventResponse(update.execute(NotificationKind.ADVERSE, id, mapper.toInput(request), request.baseUpdatedAt)), "Evento adverso atualizado com sucesso")
    @GetMapping
    @RequiresPermission("ADVERSE_EVENT_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "adverseEventList")
    fun list(@RequestParam sectorId: UUID, @RequestParam year: Int): ApiResponse<AdverseEventReportResponse> {
        val r = report.execute(sectorId, year)
        return ApiResponse.ok(AdverseEventReportResponse(r.sectorId, r.sectorName, r.year, r.months.entries.associate { (month, record) -> month.toString() to AdverseEventMonthResponse(month, record?.let(mapper::toResponse)) }))
    }
}
