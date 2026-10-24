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
