package com.nsp.dashboard.assistant.config

import com.nsp.dashboard.assistant.adapter.ai.*
import com.nsp.dashboard.assistant.adapter.data.MonitoringImportDrafts
import com.nsp.dashboard.assistant.adapter.data.NotificationListDrafts
import com.nsp.dashboard.assistant.adapter.data.SystemDataTools
import com.nsp.dashboard.assistant.adapter.persistence.JdbcEmbeddingCache
import com.nsp.dashboard.assistant.adapter.persistence.JdbcSupportRequests
import com.nsp.dashboard.assistant.usecase.port.*
import com.nsp.dashboard.assistant.usecase.query.AskAssistantQuery
import com.nsp.dashboard.assistant.usecase.query.SearchManualQuery
import com.nsp.dashboard.birth.usecase.query.GetBirthStatsQuery
import com.nsp.dashboard.indicators.usecase.query.ListRiskSumIssuesQuery
import com.nsp.dashboard.identity.usecase.query.ListUsersQuery
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.organization.usecase.query.ListClassificationsQuery
import com.nsp.dashboard.organization.usecase.query.ListProfessionalCategoriesQuery
import com.nsp.dashboard.organization.usecase.query.ListSectorsQuery
import com.nsp.dashboard.reporting.config.ReportingAiProperties
import com.nsp.dashboard.reporting.usecase.query.GetDashboardReportQuery
import com.nsp.dashboard.surgery.usecase.query.GetSurgeryStatsQuery
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel
import dev.langchain4j.model.openai.OpenAiChatModel
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.event.EventListener
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import java.time.Clock

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AssistantProperties::class)
class AssistantConfig {
    @Bean fun assistantChat(ai: ReportingAiProperties, properties: AssistantProperties): AssistantChatPort {
        // Fila própria: o DeepSeek (River, compatível com OpenAI) responde primeiro e o Gemini fica de reserva.
        val models = properties.provider.lowercase().split(',').map { it.trim() }.filter { it.isNotEmpty() }.flatMap { provider -> when (provider) {
            "none" -> emptyList()
            "gemini" -> if (ai.gemini.apiKey.isBlank()) emptyList() else ai.gemini.models.map { name ->
                NamedAssistantModel("gemini", name, GoogleAiGeminiChatModel.builder().apiKey(ai.gemini.apiKey).modelName(name)
                    .temperature(0.2).maxRetries(0).timeout(properties.timeout).logRequestsAndResponses(false).build())
            }
            "openai" -> if (ai.openai.apiKey.isBlank() && "api.openai.com" in ai.openai.baseUrl) emptyList() else ai.openai.models.map { name ->
                NamedAssistantModel("openai", name, OpenAiChatModel.builder().apiKey(ai.openai.apiKey.ifBlank { "local" }).baseUrl(ai.openai.baseUrl)
                    .modelName(name).temperature(0.2).maxRetries(0).timeout(properties.timeout).logRequests(false).logResponses(false).build())
            }
            else -> error("nsp.assistant.provider deve ser gemini, openai ou none (ou uma lista separada por vírgula)")
        } }
        return LangChain4jAssistantChat(models)
    }

    @Bean fun manualEmbeddings(ai: ReportingAiProperties, properties: AssistantProperties): EmbeddingPort {
        if (ai.gemini.apiKey.isBlank() || properties.embeddingModel.isBlank()) return GeminiManualEmbeddings(null, null, null)
        fun model(task: GoogleAiEmbeddingModel.TaskType) = GoogleAiEmbeddingModel.builder().apiKey(ai.gemini.apiKey).modelName(properties.embeddingModel)
            .outputDimensionality(properties.embeddingDimensions).taskType(task).maxRetries(1).timeout(properties.timeout).build()
        return GeminiManualEmbeddings("${properties.embeddingModel}/${properties.embeddingDimensions}",
            model(GoogleAiEmbeddingModel.TaskType.RETRIEVAL_DOCUMENT), model(GoogleAiEmbeddingModel.TaskType.RETRIEVAL_QUERY))
    }

    @Bean fun searchManual(embeddings: EmbeddingPort, jdbc: NamedParameterJdbcTemplate, clock: Clock) =
        SearchManualQuery(ClasspathManualSource(), embeddings, JdbcEmbeddingCache(jdbc), clock)

    @Bean fun assistantData(current: CurrentUserProvider, mapper: ObjectMapper, sectors: ListSectorsQuery, dashboard: GetDashboardReportQuery,
        panel: GetMonitoringPanelQuery, distribution: GetMonitoringDistributionQuery, mine: GetMyMonitoringQuery,
        surgery: GetSurgeryStatsQuery, birth: GetBirthStatsQuery, riskSums: ListRiskSumIssuesQuery): AssistantDataPort =
        SystemDataTools(current, mapper, sectors, dashboard, panel, distribution, mine, surgery, birth, riskSums)

    @Bean fun importDrafts(users: ListUsersQuery, sectors: ListSectorsQuery, mapper: ObjectMapper): ImportDraftPort = MonitoringImportDrafts(
        { users.execute(PageRequest.of(0, 1000)).content.filter { it.active }.map { MonitoringImportDrafts.Person(it.id, it.name, it.role) } },
        { sectors.execute(PageRequest.of(0, 1000)).content.filter { it.active }.map { it.id to it.name } }, mapper)

    @Bean fun notificationListDrafts(sectors: ListSectorsQuery, categories: ListProfessionalCategoriesQuery, classifications: ListClassificationsQuery,
        mapper: ObjectMapper): NotificationListDraftPort = NotificationListDrafts(
        { sectors.execute(PageRequest.of(0, 1000)).content.filter { it.active }.map { it.id to it.name } },
        { categories.execute(PageRequest.of(0, 1000)).content.filter { it.active }.map { it.id to it.name } },
        { classifications.execute(PageRequest.of(0, 1000)).content.filter { it.active }.map { it.id to it.name } }, mapper)

    @Bean fun supportRequests(jdbc: NamedParameterJdbcTemplate): SupportRequestPort = JdbcSupportRequests(jdbc)

    @Bean fun askAssistant(manual: SearchManualQuery, data: AssistantDataPort, chat: AssistantChatPort, current: CurrentUserProvider,
        clock: Clock, properties: AssistantProperties, drafts: ImportDraftPort, listDrafts: NotificationListDraftPort) =
        AskAssistantQuery(manual, data, chat, current, clock, properties.maxRequestsPerUserPerHour, drafts, listDrafts, properties.supportRequests.enabled)

    /** Prepara os vetores do manual sem atrasar a subida; se não terminar, as perguntas tentam de novo a cada 10 minutos. */
    @EventListener(ApplicationReadyEvent::class)
    fun warmUp(event: ApplicationReadyEvent) {
        val manual = event.applicationContext.getBean(SearchManualQuery::class.java)
        // A cota gratuita do Gemini limita vetores por minuto: o que faltar é pedido de novo um minuto depois.
        Thread({
            repeat(5) { if (!manual.ready) { runCatching { manual.warmUp() }; if (!manual.ready) Thread.sleep(65_000) } }
        }, "assistant-manual").apply { isDaemon = true }.start()
    }
}
