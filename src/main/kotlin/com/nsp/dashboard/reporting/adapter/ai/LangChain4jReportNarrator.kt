package com.nsp.dashboard.reporting.adapter.ai

import com.nsp.dashboard.reporting.usecase.port.*
import dev.langchain4j.data.message.SystemMessage
import dev.langchain4j.data.message.UserMessage
import dev.langchain4j.exception.HttpException
import dev.langchain4j.exception.RateLimitException
import dev.langchain4j.model.chat.ChatModel
import org.slf4j.LoggerFactory

data class NamedReportChatModel(val provider: String, val model: String, val chatModel: ChatModel)
class LangChain4jReportNarrator(private val models: List<NamedReportChatModel>) : ReportNarratorPort {
    private val log = LoggerFactory.getLogger(javaClass)
    override fun narrate(request: NarrationRequest): NarrationOutcome {
        if (models.isEmpty()) return NarrationOutcome.Disabled
        var index = 0
        var failed = false
        while (index < models.size) {
            val model = models[index]
            try {
                val response = model.chatModel.chat(SystemMessage.from(request.systemPrompt), UserMessage.from(request.userPrompt))
                val text = response.aiMessage()?.text()
                if (text.isNullOrBlank()) return NarrationOutcome.Failed("Resposta vazia")
                return NarrationOutcome.Written(text, model.provider, response.modelName()?.takeIf { it.isNotBlank() } ?: model.model)
            } catch (ex: Exception) {
                if (generateSequence<Throwable>(ex) { it.cause }.any { it is RateLimitException || (it is HttpException && it.statusCode() == 429) }) { index++; continue }
                // Mensagens/stack traces do SDK podem conter credenciais ou o corpo da requisição.
                log.warn("Falha na análise IA: provider={}, model={}, type={}", model.provider, model.model, ex.javaClass.simpleName)
                // Outro modelo do mesmo provedor tende a falhar igual; o próximo provedor da fila é a reserva.
                failed = true
                index = (index + 1 until models.size).firstOrNull { models[it].provider != model.provider } ?: models.size
            }
        }
        return if (failed) NarrationOutcome.Failed("Falha no provedor") else NarrationOutcome.RateLimited
    }
}
