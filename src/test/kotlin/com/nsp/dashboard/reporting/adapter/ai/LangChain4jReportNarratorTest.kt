package com.nsp.dashboard.reporting.adapter.ai

import com.nsp.dashboard.reporting.usecase.port.*
import dev.langchain4j.data.message.AiMessage
import dev.langchain4j.exception.HttpException
import dev.langchain4j.exception.RateLimitException
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.response.ChatResponse
import org.junit.jupiter.api.Test
import kotlin.test.*

class LangChain4jReportNarratorTest {
    private val request = NarrationRequest("Sistema", "Fatos")
    private class FakeModel(private val action: () -> ChatResponse) : ChatModel {
        var calls = 0
        override fun doChat(request: ChatRequest): ChatResponse { calls++; return action() }
    }
    private fun named(name: String, action: () -> ChatResponse) = NamedReportChatModel("gemini", name, FakeModel(action))
    private fun ok(model: String? = null, text: String = "{}") = ChatResponse.builder().aiMessage(AiMessage.from(text)).modelName(model).build()
    @Test fun `primeiro 429 segundo responde e identifica segundo modelo`() {
        val first = named("primeiro") { throw RateLimitException("429") }
        val second = named("segundo") { ok() }
        val result = LangChain4jReportNarrator(listOf(first, second)).narrate(request)
        assertEquals(NarrationOutcome.Written("{}", "gemini", "segundo"), result)
        assertEquals(1, (first.chatModel as FakeModel).calls)
    }
    @Test fun `todos os modelos com 429 retornam rate limited incluindo causa HTTP`() {
        val models = listOf(named("a") { throw RateLimitException("limite") },
            named("b") { throw RuntimeException(HttpException(429, "limite")) })
        assertEquals(NarrationOutcome.RateLimited, LangChain4jReportNarrator(models).narrate(request))
    }
    @Test fun `outra excecao retorna failed sem tentar seguinte`() {
        val second = named("b") { ok() }
        assertIs<NarrationOutcome.Failed>(LangChain4jReportNarrator(listOf(named("a") { error("rede") }, second)).narrate(request))
        assertEquals(0, (second.chatModel as FakeModel).calls)
    }
    @Test fun `falha no gemini pula para o proximo provedor da fila`() {
        val sameProvider = named("b") { ok() }
        val reserve = NamedReportChatModel("openai", "deepseek", FakeModel { ok() })
        val result = LangChain4jReportNarrator(listOf(named("a") { error("rede") }, sameProvider, reserve)).narrate(request)
        assertEquals(NarrationOutcome.Written("{}", "openai", "deepseek"), result)
        assertEquals(0, (sameProvider.chatModel as FakeModel).calls)
    }
    @Test fun `modelo efetivo fornecido pela resposta tem preferencia`() {
        assertEquals("real", (LangChain4jReportNarrator(listOf(named("alias") { ok("real") })).narrate(request) as NarrationOutcome.Written).model)
    }
    @Test fun `resposta vazia falha e lista vazia desabilita`() {
        assertIs<NarrationOutcome.Failed>(LangChain4jReportNarrator(listOf(named("a") { ok(text = " ") })).narrate(request))
        assertEquals(NarrationOutcome.Disabled, LangChain4jReportNarrator(emptyList()).narrate(request))
    }
}
