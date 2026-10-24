package com.nsp.dashboard.reporting.config

import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.reporting.adapter.ai.*
import com.nsp.dashboard.reporting.usecase.command.WriteReportAnalysisUseCase
import com.nsp.dashboard.reporting.usecase.port.*
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.openai.OpenAiChatModel
import dev.langchain4j.model.chat.request.ResponseFormat
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.ObjectMapper
import java.time.Clock

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReportingAiProperties::class)
class ReportingAiConfig {
    @Bean fun reportNarrator(properties: ReportingAiProperties): ReportNarratorPort {
        require(!properties.timeout.isNegative && !properties.timeout.isZero) { "nsp.ai.timeout deve ser positivo" }
        // Vários provedores em fila ("gemini,openai"): quando um esgota a cota ou falha, o próximo responde.
        val models = properties.provider.lowercase().split(',').map { it.trim() }.filter { it.isNotEmpty() }.flatMap { provider -> when (provider) {
            "none" -> emptyList()
            "gemini" -> if (properties.gemini.apiKey.isBlank()) emptyList() else properties.gemini.models.map { name ->
                NamedReportChatModel("gemini", name, GoogleAiGeminiChatModel.builder().apiKey(properties.gemini.apiKey)
                    .modelName(name).temperature(0.2).maxRetries(0).timeout(properties.timeout)
                    .responseFormat(ResponseFormat.JSON).logRequestsAndResponses(false).build())
            }
            // Servidor local compatível (Ollama, LM Studio) não exige chave; a API da OpenAI exige.
            "openai" -> if (properties.openai.apiKey.isBlank() && "api.openai.com" in properties.openai.baseUrl) emptyList() else properties.openai.models.map { name ->
                NamedReportChatModel("openai", name, OpenAiChatModel.builder().apiKey(properties.openai.apiKey.ifBlank { "local" })
                    .baseUrl(properties.openai.baseUrl).modelName(name).temperature(0.2).maxRetries(0)
                    .timeout(properties.timeout).responseFormat(ResponseFormat.JSON).logRequests(false).logResponses(false).build())
            }
            else -> error("nsp.ai.provider deve ser gemini, openai ou none (ou uma lista separada por vírgula)")
        } }
        return LangChain4jReportNarrator(models)
    }
    @Bean fun reportKnowledge(): ReportKnowledgePort = ClasspathReportKnowledge()
    @Bean fun writeReportAnalysis(narrator: ReportNarratorPort, knowledge: ReportKnowledgePort,
        current: CurrentUserProvider, mapper: ObjectMapper, clock: Clock, properties: ReportingAiProperties) =
        WriteReportAnalysisUseCase(narrator, knowledge, current, mapper, clock, properties.maxRequestsPerUserPerHour)
}
