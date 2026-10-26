package com.nsp.dashboard.assistant.adapter.rest.response

import java.util.UUID

data class AssistantSourceResponse(val area: String, val title: String, val route: String?)
/** Ficha preenchida pelo assistente; a tela abre a janela de carregar com ela para a pessoa conferir e confirmar. */
data class AssistantImportDraftResponse(val competence: String?, val authorId: UUID?, val authorName: String?, val units: Map<String, String>,
    val collaboratorId: UUID?, val collaboratorName: String?, val problems: List<String>)
/** Ficha da lista de notificações: nome na planilha → id do cadastro ou "skip". */
data class AssistantNotificationListDraftResponse(val year: Int?, val units: Map<String, String>, val categories: Map<String, String>,
    val classifications: Map<String, String>, val descriptions: Boolean?, val problems: List<String>)
data class AssistantAnswerResponse(val status: String, val text: String?, val sources: List<AssistantSourceResponse>, val provider: String?, val model: String?,
    val draft: AssistantImportDraftResponse?, val notificationListDraft: AssistantNotificationListDraftResponse? = null)
