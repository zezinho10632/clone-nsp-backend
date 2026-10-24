package com.nsp.dashboard.assistant.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AssistantTurnRequest(@field:NotBlank val role: String, @field:Size(max = 8000) val text: String)
data class AssistantAttachmentUnitRequest(@field:NotBlank @field:Size(max = 200) val source: String, val sectorId: java.util.UUID? = null,
    val patients: Int = 0, val hygiene: Int = 0, @field:Size(max = 200) val responsibleName: String? = null)
/** Prévia da planilha que a tela já leu; o assistente só usa para preencher a ficha, a gravação lê o arquivo de novo. */
data class AssistantAttachmentRequest(
    @field:NotBlank @field:Size(max = 300) val fileName: String, @field:Size(max = 200) val person: String? = null, @field:Size(max = 7) val competence: String? = null,
    val patients: Int = 0, val hygiene: Int = 0, @field:Valid @field:Size(max = 60) val units: List<AssistantAttachmentUnitRequest> = emptyList(),
    val blocking: Int = 0, val warnings: Int = 0, @field:Valid val current: AssistantDraftChoicesRequest? = null,
)
data class AssistantDraftChoicesRequest(@field:Size(max = 7) val competence: String? = null, val authorId: java.util.UUID? = null,
    @field:Size(max = 60) val units: Map<String, String> = emptyMap(), val collaboratorId: java.util.UUID? = null)
data class AskAssistantRequest(
    @field:NotBlank @field:Size(max = 1500) val question: String,
    @field:Valid @field:Size(max = 20) val history: List<AssistantTurnRequest> = emptyList(),
    @field:Size(max = 200) val screen: String? = null,
    @field:Valid val attachment: AssistantAttachmentRequest? = null,
)
