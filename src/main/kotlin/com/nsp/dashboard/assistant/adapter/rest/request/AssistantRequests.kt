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
data class NotificationListUnitRequest(@field:NotBlank @field:Size(max = 200) val source: String, val rows: Int = 0, val sectorId: java.util.UUID? = null,
    @field:Size(max = 10) val candidates: List<@Size(max = 200) String> = emptyList(), @field:Size(max = 200) val hint: String? = null)
data class NotificationListNameRequest(@field:NotBlank @field:Size(max = 200) val source: String, val rows: Int = 0, val targetId: java.util.UUID? = null,
    @field:Size(max = 10) val suggestions: List<@Size(max = 200) String> = emptyList())
data class NotificationListChoicesSnapshotRequest(val year: Int? = null, @field:Size(max = 80) val units: Map<String, String> = emptyMap(),
    @field:Size(max = 80) val categories: Map<String, String> = emptyMap(), @field:Size(max = 80) val classifications: Map<String, String> = emptyMap(),
    val descriptions: Boolean? = null)
/** Prévia da lista de notificações que a tela já leu; a gravação lê o arquivo de novo. */
data class NotificationListAttachmentRequest(
    @field:NotBlank @field:Size(max = 300) val fileName: String, val year: Int? = null, @field:Size(max = 12) val months: List<Int> = emptyList(), val rows: Int = 0,
    @field:Valid @field:Size(max = 80) val units: List<NotificationListUnitRequest> = emptyList(),
    @field:Valid @field:Size(max = 80) val categories: List<NotificationListNameRequest> = emptyList(),
    @field:Valid @field:Size(max = 80) val classifications: List<NotificationListNameRequest> = emptyList(),
    val descriptions: Int = 0, @field:Size(max = 5) val descriptionExamples: List<@Size(max = 300) String> = emptyList(),
    @field:Size(max = 10) val warnings: List<@Size(max = 400) String> = emptyList(), @field:Valid val current: NotificationListChoicesSnapshotRequest? = null,
)
data class AskAssistantRequest(
    @field:NotBlank @field:Size(max = 1500) val question: String,
    @field:Valid @field:Size(max = 20) val history: List<AssistantTurnRequest> = emptyList(),
    @field:Size(max = 200) val screen: String? = null,
    @field:Valid val attachment: AssistantAttachmentRequest? = null,
    @field:Valid val notificationList: NotificationListAttachmentRequest? = null,
)

/** Pedido ao NSP: o que a pessoa quer, a tela aberta e as últimas mensagens (só texto). */
data class SendSupportRequestRequest(
    @field:NotBlank @field:Size(max = 2000) val message: String,
    @field:Size(max = 200) val screen: String? = null,
    @field:Valid @field:Size(max = 20) val conversation: List<AssistantTurnRequest> = emptyList(),
)
