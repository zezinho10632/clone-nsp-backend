package com.nsp.dashboard.assistant.adapter.rest

import com.nsp.dashboard.assistant.adapter.rest.request.AskAssistantRequest
import com.nsp.dashboard.assistant.adapter.rest.response.*
import com.nsp.dashboard.assistant.usecase.port.AssistantAttachment
import com.nsp.dashboard.assistant.usecase.port.AssistantAttachmentUnit
import com.nsp.dashboard.assistant.usecase.port.AssistantTurn
import com.nsp.dashboard.assistant.usecase.port.DraftChoices
import com.nsp.dashboard.assistant.usecase.port.NotificationListAttachment
import com.nsp.dashboard.assistant.usecase.port.NotificationListChoicesSnapshot
import com.nsp.dashboard.assistant.usecase.port.NotificationListName
import com.nsp.dashboard.assistant.usecase.port.NotificationListUnit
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
            request.history.map { AssistantTurn(it.role == "user", it.text) }, request.screen,
            request.attachment?.let { a -> AssistantAttachment(a.fileName, a.person, a.competence, a.patients, a.hygiene,
                a.units.map { AssistantAttachmentUnit(it.source, it.sectorId, it.patients, it.hygiene, it.responsibleName) }, a.blocking, a.warnings,
                a.current?.let { DraftChoices(it.competence, it.authorId, it.units, it.collaboratorId) }) },
            request.notificationList?.let { l -> NotificationListAttachment(l.fileName, l.year, l.months, l.rows,
                l.units.map { NotificationListUnit(it.source, it.rows, it.sectorId, it.candidates, it.hint) },
                l.categories.map { NotificationListName(it.source, it.rows, it.targetId, it.suggestions) },
                l.classifications.map { NotificationListName(it.source, it.rows, it.targetId, it.suggestions) },
                l.descriptions, l.descriptionExamples, l.warnings,
                l.current?.let { NotificationListChoicesSnapshot(it.year, it.units, it.categories, it.classifications, it.descriptions) }) }))
        return ApiResponse.ok(AssistantAnswerResponse(answer.status.name, answer.text,
            answer.sources.map { AssistantSourceResponse(it.area, it.title, it.route) }, answer.provider, answer.model,
            answer.draft?.let { AssistantImportDraftResponse(it.competence, it.authorId, it.authorName, it.units, it.collaboratorId, it.collaboratorName, it.problems) },
            answer.notificationListDraft?.let { AssistantNotificationListDraftResponse(it.year, it.units, it.categories, it.classifications, it.descriptions, it.problems) },
            answer.canSendToNsp))
    }
}
