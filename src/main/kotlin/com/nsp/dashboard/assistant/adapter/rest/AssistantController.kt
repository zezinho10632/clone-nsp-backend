package com.nsp.dashboard.assistant.adapter.rest

import com.nsp.dashboard.assistant.adapter.rest.request.AskAssistantRequest
import com.nsp.dashboard.assistant.adapter.rest.response.*
import com.nsp.dashboard.assistant.usecase.port.AssistantTurn
import com.nsp.dashboard.assistant.usecase.query.AskAssistantInput
import com.nsp.dashboard.assistant.usecase.query.AskAssistantQuery
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.*

/** Assistente do sistema (canto da tela): qualquer pessoa logada pergunta; os dados seguem o acesso dela. */
@Tag(name = "assistant")
@RestController
@RequestMapping("/assistant")
class AssistantController(private val ask: AskAssistantQuery) {
    @PostMapping("/ask", consumes = ["application/json"], produces = ["application/json"])
    @Operation(operationId = "assistantAsk", summary = "Perguntar ao assistente do sistema")
    fun ask(@Valid @RequestBody request: AskAssistantRequest): ApiResponse<AssistantAnswerResponse> {
        val answer = ask.execute(AskAssistantInput(request.question,
            request.history.map { AssistantTurn(it.role == "user", it.text) }, request.screen))
        return ApiResponse.ok(AssistantAnswerResponse(answer.status.name, answer.text,
            answer.sources.map { AssistantSourceResponse(it.area, it.title, it.route) }, answer.provider, answer.model))
    }
}
