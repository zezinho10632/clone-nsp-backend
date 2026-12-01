package com.nsp.dashboard.assistant.usecase.port

import com.nsp.dashboard.assistant.domain.ManualChunk

interface ManualSourcePort { fun load(): List<ManualChunk> }

/** Vetores de significado dos trechos e das perguntas. `null` quando o provedor está desligado ou falhou. */
interface EmbeddingPort {
    val model: String?
    fun documents(texts: List<String>): List<FloatArray>?
    fun query(text: String): FloatArray?
}

/** Guarda os vetores do manual para não pedir de novo a cada reinício. */
interface EmbeddingCachePort {
    fun find(hashes: Collection<String>): Map<String, FloatArray>
    fun save(vectors: Map<String, FloatArray>)
}

data class AssistantToolParam(val name: String, val type: String, val description: String, val required: Boolean = true)
data class AssistantTool(val name: String, val description: String, val params: List<AssistantToolParam> = emptyList())

/** Ferramentas que o modelo pode chamar. Todas só leem e respeitam o acesso de quem pergunta. */
interface AssistantToolbox {
    val tools: List<AssistantTool>
    fun run(name: String, argumentsJson: String): String
}

/** Consultas aos dados do sistema; cada contexto continua decidindo quem pode ver o quê. */
interface AssistantDataPort : AssistantToolbox

data class AssistantTurn(val fromUser: Boolean, val text: String)
data class AssistantConversation(val system: String, val history: List<AssistantTurn>, val question: String)

sealed interface AssistantChatOutcome {
    data object Disabled : AssistantChatOutcome
    data object RateLimited : AssistantChatOutcome
    data object Failed : AssistantChatOutcome
    data class Answered(val text: String, val provider: String, val model: String) : AssistantChatOutcome
}

interface AssistantChatPort { fun answer(conversation: AssistantConversation, toolbox: AssistantToolbox): AssistantChatOutcome }

/** Resumo da planilha anexada na conversa (a prévia que a tela já leu); a gravação lê o arquivo de novo. */
data class AssistantAttachmentUnit(val source: String, val sectorId: java.util.UUID?, val patients: Int, val hygiene: Int, val responsibleName: String?)
/** Escolhas da ficha já combinadas na conversa: a próxima preparação parte delas e só muda o que a pessoa corrigir. */
data class DraftChoices(val competence: String?, val authorId: java.util.UUID?, val units: Map<String, String>, val collaboratorId: java.util.UUID?)
data class AssistantAttachment(
    val fileName: String, val person: String?, val competence: String?, val patients: Int, val hygiene: Int,
    val units: List<AssistantAttachmentUnit>, val blocking: Int, val warnings: Int, val current: DraftChoices? = null,
)

/**
 * Ficha de carregamento preenchida pelo assistente: a pessoa confere e confirma na tela, e quem grava é o carregamento
 * de sempre. `units` leva nome na planilha → id da unidade, ou "skip" para não carregar agora.
 */
data class ImportDraft(
    val competence: String?, val authorId: java.util.UUID?, val authorName: String?, val units: Map<String, String>,
    val collaboratorId: java.util.UUID?, val collaboratorName: String?, val problems: List<String>, val summary: String,
)

interface ImportDraftPort { fun prepare(attachment: AssistantAttachment, argumentsJson: String): ImportDraft }

/**
 * Lista de notificações anexada (uma linha por notificação, com a coluna MÊS): a prévia que a tela já leu. As unidades,
 * categorias e classificações sem par certo vêm sem id, com as candidatas e a dica da regra do sistema antigo.
 */
data class NotificationListUnit(val source: String, val rows: Int, val sectorId: java.util.UUID?, val candidates: List<String>, val hint: String?)
data class NotificationListName(val source: String, val rows: Int, val targetId: java.util.UUID?, val suggestions: List<String>)
data class NotificationListChoicesSnapshot(val year: Int?, val units: Map<String, String>, val categories: Map<String, String>,
    val classifications: Map<String, String>, val descriptions: Boolean?)
data class NotificationListAttachment(
    val fileName: String, val year: Int?, val months: List<Int>, val rows: Int, val units: List<NotificationListUnit>,
    val categories: List<NotificationListName>, val classifications: List<NotificationListName>, val descriptions: Int,
    val descriptionExamples: List<String>, val warnings: List<String>, val current: NotificationListChoicesSnapshot? = null,
)

/** Ficha da lista de notificações: nome na planilha → id do cadastro ou "skip". A pessoa confere e grava na tela. */
data class NotificationListDraft(val year: Int?, val units: Map<String, String>, val categories: Map<String, String>,
    val classifications: Map<String, String>, val descriptions: Boolean?, val problems: List<String>, val summary: String)

interface NotificationListDraftPort { fun prepare(attachment: NotificationListAttachment, argumentsJson: String): NotificationListDraft }

/** Pedidos mandados ao NSP pelo chat (V38). */
interface SupportRequestPort {
    fun save(request: com.nsp.dashboard.assistant.domain.SupportRequest)
    fun find(id: java.util.UUID): com.nsp.dashboard.assistant.domain.SupportRequest?
    fun update(request: com.nsp.dashboard.assistant.domain.SupportRequest)
    /** Os mais novos primeiro; `status` nulo traz todos. */
    fun list(status: com.nsp.dashboard.assistant.domain.SupportRequestStatus?, limit: Int): List<com.nsp.dashboard.assistant.domain.SupportRequest>
}
