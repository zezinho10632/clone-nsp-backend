package com.nsp.dashboard.assistant.adapter.rest

import com.nsp.dashboard.assistant.adapter.rest.request.SendSupportRequestRequest
import com.nsp.dashboard.assistant.adapter.rest.response.SupportRequestResponse
import com.nsp.dashboard.assistant.domain.SupportRequest
import com.nsp.dashboard.assistant.domain.SupportRequestStatus
import com.nsp.dashboard.assistant.usecase.command.ResolveSupportRequestUseCase
import com.nsp.dashboard.assistant.usecase.command.SendSupportRequestInput
import com.nsp.dashboard.assistant.usecase.command.SendSupportRequestUseCase
import com.nsp.dashboard.assistant.usecase.command.ListSupportRequestsQuery
import com.nsp.dashboard.assistant.usecase.port.AssistantTurn
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import java.util.UUID

/** "Pedidos ao NSP": qualquer pessoa logada manda; só quem tem ASSISTANT_REQUEST_MANAGE (ADMIN) lista e resolve. */
@Tag(name = "assistant")
@RestController
@RequestMapping("/assistant/support-requests")
class SupportRequestController(private val send: SendSupportRequestUseCase, private val resolve: ResolveSupportRequestUseCase, private val list: ListSupportRequestsQuery) {
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @Operation(operationId = "assistantSendSupportRequest", summary = "Mandar um pedido ao NSP")
    fun send(@Valid @RequestBody request: SendSupportRequestRequest): ApiResponse<SupportRequestResponse> =
        ApiResponse.ok(response(send.execute(SendSupportRequestInput(request.message, request.screen, request.conversation.map { AssistantTurn(it.role == "user", it.text) }))))

    @GetMapping @Operation(operationId = "assistantListSupportRequests", summary = "Listar os pedidos ao NSP")
    fun list(@RequestParam(required = false) status: String?): ApiResponse<List<SupportRequestResponse>> {
        val filter = status?.takeIf { it.isNotBlank() && !it.equals("ALL", true) }?.let { value ->
            SupportRequestStatus.entries.find { it.name.equals(value, true) } ?: throw ValidationException("status", "Situação desconhecida: $value")
        }
        return ApiResponse.ok(list.execute(filter).map(::response))
    }

    @PostMapping("/{id}/resolve") @Operation(operationId = "assistantResolveSupportRequest", summary = "Marcar um pedido ao NSP como resolvido")
    fun resolve(@PathVariable id: UUID): ApiResponse<SupportRequestResponse> = ApiResponse.ok(response(resolve.execute(id)))

    private fun response(r: SupportRequest) = SupportRequestResponse(r.id, r.requestedBy, r.requestedByName, r.requestedAt, r.screen, r.message, r.conversation,
        r.status.name, r.resolvedBy, r.resolvedByName, r.resolvedAt)
}
