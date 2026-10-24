package com.nsp.dashboard.assistant.adapter.ai

import com.nsp.dashboard.assistant.usecase.port.*
import dev.langchain4j.agent.tool.ToolSpecification
import dev.langchain4j.data.message.*
import dev.langchain4j.exception.HttpException
import dev.langchain4j.exception.RateLimitException
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.json.JsonObjectSchema
import org.slf4j.LoggerFactory

data class NamedAssistantModel(val provider: String, val model: String, val chatModel: ChatModel)

/** Conversa com chamadas de ferramenta; se um provedor esgota a cota ou falha, o próximo da fila recomeça a resposta. */
class LangChain4jAssistantChat(private val models: List<NamedAssistantModel>, private val maxToolRounds: Int = 5) : AssistantChatPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun answer(conversation: AssistantConversation, toolbox: AssistantToolbox): AssistantChatOutcome {
        if (models.isEmpty()) return AssistantChatOutcome.Disabled
        val specifications = toolbox.tools.map(::specification)
        var failed = false
        var index = 0
        while (index < models.size) {
            val model = models[index]
            try {
                val text = converse(model.chatModel, conversation, toolbox, specifications)
                if (text.isNullOrBlank()) { failed = true; index++; continue }
                return AssistantChatOutcome.Answered(text, model.provider, model.model)
            } catch (ex: Exception) {
                if (generateSequence<Throwable>(ex) { it.cause }.any { it is RateLimitException || (it is HttpException && it.statusCode() == 429) }) { index++; continue }
                // Mensagens do SDK podem conter o corpo da requisição (com dados de pacientes); registra só o tipo.
                log.warn("Falha no assistente: provider={}, model={}, type={}", model.provider, model.model, ex.javaClass.simpleName)
                failed = true
                index = (index + 1 until models.size).firstOrNull { models[it].provider != model.provider } ?: models.size
            }
        }
        return if (failed) AssistantChatOutcome.Failed else AssistantChatOutcome.RateLimited
    }

    private fun converse(model: ChatModel, conversation: AssistantConversation, toolbox: AssistantToolbox, specifications: List<ToolSpecification>): String? {
        val messages = mutableListOf<ChatMessage>(SystemMessage.from(conversation.system))
        conversation.history.forEach { messages += if (it.fromUser) UserMessage.from(it.text) else AiMessage.from(it.text) }
        messages += UserMessage.from(conversation.question)
        repeat(maxToolRounds) {
            val reply = model.chat(ChatRequest.builder().messages(messages).toolSpecifications(specifications).build()).aiMessage()
            if (!reply.hasToolExecutionRequests()) return reply.text()
            messages += reply
            reply.toolExecutionRequests().forEach { request ->
                messages += ToolExecutionResultMessage.from(request, toolbox.run(request.name(), request.arguments() ?: "{}"))
            }
        }
        // Passou do limite de consultas: pede a resposta com o que já tem, sem novas ferramentas.
        messages += UserMessage.from("Responda agora com o que já consultou.")
        return model.chat(ChatRequest.builder().messages(messages).build()).aiMessage().text()
    }

    private fun specification(tool: AssistantTool): ToolSpecification {
        val parameters = JsonObjectSchema.builder()
        tool.params.forEach { param ->
            when (param.type) {
                "integer" -> parameters.addIntegerProperty(param.name, param.description)
                else -> parameters.addStringProperty(param.name, param.description)
            }
        }
        parameters.required(tool.params.filter { it.required }.map { it.name })
        return ToolSpecification.builder().name(tool.name).description(tool.description).parameters(parameters.build()).build()
    }
}
