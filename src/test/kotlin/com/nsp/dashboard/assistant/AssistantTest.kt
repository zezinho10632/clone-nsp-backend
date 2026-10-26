package com.nsp.dashboard.assistant

import com.nsp.dashboard.assistant.adapter.ai.LangChain4jAssistantChat
import com.nsp.dashboard.assistant.adapter.ai.NamedAssistantModel
import com.nsp.dashboard.assistant.domain.*
import com.nsp.dashboard.assistant.usecase.port.*
import com.nsp.dashboard.assistant.usecase.query.*
import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.AuthenticatedUser
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.shared.domain.ValidationException
import dev.langchain4j.agent.tool.ToolExecutionRequest
import dev.langchain4j.data.message.AiMessage
import dev.langchain4j.data.message.ToolExecutionResultMessage
import dev.langchain4j.exception.RateLimitException
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.response.ChatResponse
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class AssistantTest {
    private val manual = """
        # Monitoramento — Distribuição
        Tela: /monitoring/distribution

        ## Como carregar a planilha do tablet
        No menu, Monitoramento → Distribuição, use o botão Carregar planilha. O sistema mostra a prévia antes de gravar.

        ## Como trocar o responsável de uma unidade
        Tela: /monitoring/distribution?aba=responsavel
        Escolha o colaborador na linha da unidade e salve.

        # Dashboard
        Tela: /dashboard

        ## Como exportar o PDF do Dashboard
        Use o botão PDF no alto da tela. As notificações do período saem em todas as páginas.
    """.trimIndent()
    private val chunks = ManualParser.parse("manual.md", manual)

    @Test fun `manual vira um trecho por secao com a tela da area ou da propria secao`() {
        assertEquals(listOf("Como carregar a planilha do tablet", "Como trocar o responsável de uma unidade", "Como exportar o PDF do Dashboard"), chunks.map { it.title })
        assertEquals(listOf("/monitoring/distribution", "/monitoring/distribution?aba=responsavel", "/dashboard"), chunks.map { it.route })
        assertEquals("Dashboard", chunks[2].area)
    }

    @Test fun `busca por palavras acha o trecho mesmo sem acento, no plural ou com outra forma do verbo`() {
        val index = LexicalIndex(chunks.map { it.id to "${it.title} ${it.text}" })
        assertEquals(chunks[0].id, index.search("como carrego as planilhas do tablet?", 3).first().first)
        assertEquals(chunks[2].id, index.search("exportacao pdf dashboard", 3).first().first)
        assertTrue(index.search("de para com", 3).isEmpty())
    }

    @Test fun `fusao por posicao privilegia o trecho que aparece bem nas duas buscas`() {
        assertEquals(listOf("b", "a", "c"), RankFusion.reciprocal(listOf(listOf("a", "b"), listOf("b", "c"))))
    }

    @Test fun `ultima linha FONTES some do texto e vira a lista de trechos`() {
        assertEquals("Use o botão.\n\n- passo" to listOf(2, 4), AskAssistantQuery.splitSources("Use o botão.\n\n- passo\nFONTES: [2], 4"))
        assertEquals("Sem manual." to emptyList(), AskAssistantQuery.splitSources("Sem manual.\n**Fontes:**"))
        assertEquals("Texto livre" to emptyList(), AskAssistantQuery.splitSources("Texto livre"))
    }

    // --- caso de uso, com modelo e dados falsos ---
    private val user = AuthenticatedUser(UUID.randomUUID(), "gestora@exemplo.local", "Gestora Teste", Role.MANAGER, setOf("REPORT_VIEW"), setOf("dashboard"))
    private val current = object : CurrentUserProvider { override fun require() = user; override fun find() = user }
    private val clock = Clock.fixed(Instant.parse("2026-10-24T12:00:00Z"), ZoneOffset.UTC)
    private val noVectors = object : EmbeddingPort {
        override val model: String? = null
        override fun documents(texts: List<String>) = null
        override fun query(text: String) = null
    }
    private val noCache = object : EmbeddingCachePort { override fun find(hashes: Collection<String>) = emptyMap<String, FloatArray>(); override fun save(vectors: Map<String, FloatArray>) {} }
    private val search = SearchManualQuery(object : ManualSourcePort { override fun load() = chunks }, noVectors, noCache, clock)
    private val data = object : AssistantDataPort {
        val calls = mutableListOf<String>()
        override val tools = listOf(AssistantTool("listar_unidades", "Lista as unidades"))
        override fun run(name: String, argumentsJson: String) = "[\"UTI GERAL 1\"]".also { calls += name }
    }

    private fun ask(chat: AssistantChatPort, max: Int = 40) = AskAssistantQuery(search, data, chat, current, clock, max)

    @Test fun `resposta leva o manual no prompt e devolve so as fontes citadas`() {
        var seen: AssistantConversation? = null
        val chat = object : AssistantChatPort {
            override fun answer(conversation: AssistantConversation, toolbox: AssistantToolbox): AssistantChatOutcome {
                seen = conversation
                return AssistantChatOutcome.Answered("Use **Carregar planilha**.\nFONTES: 1", "openai", "deepseek")
            }
        }
        val answer = ask(chat).execute(AskAssistantInput("como carregar a planilha do tablet", listOf(AssistantTurn(true, "oi")), "/monitoring/panel"))
        assertEquals(AssistantStatus.ANSWERED, answer.status)
        assertEquals("Use **Carregar planilha**.", answer.text)
        assertEquals(listOf(AssistantSource("Monitoramento — Distribuição", "Como carregar a planilha do tablet", "/monitoring/distribution")), answer.sources)
        val system = seen!!.system
        assertTrue("[1] Monitoramento — Distribuição — Como carregar a planilha do tablet" in system)
        assertTrue("Gestora Teste, perfil Gestor" in system && "Dashboard → Dashboard e Relatório IA" in system && "/monitoring/panel" in system)
        assertEquals(listOf(AssistantTurn(true, "oi")), seen!!.history)
    }

    @Test fun `ferramenta de manual acrescenta trechos numerados e as de dados passam adiante`() {
        val chat = object : AssistantChatPort {
            override fun answer(conversation: AssistantConversation, toolbox: AssistantToolbox): AssistantChatOutcome {
                assertEquals(listOf("buscar_no_manual", "listar_unidades"), toolbox.tools.map { it.name })
                val extra = toolbox.run("buscar_no_manual", """{"pergunta":"exportar pdf dashboard"}""")
                assertTrue(extra.startsWith("[2] Dashboard — Como exportar o PDF do Dashboard") || extra.contains("Como exportar o PDF"), extra)
                assertEquals("[\"UTI GERAL 1\"]", toolbox.run("listar_unidades", "{}"))
                return AssistantChatOutcome.Answered("Ok\nFONTES: 2", "gemini", "flash")
            }
        }
        val answer = ask(chat).execute(AskAssistantInput("como trocar o responsavel", emptyList(), null))
        assertEquals("Como exportar o PDF do Dashboard", answer.sources.single().title)
        assertEquals(listOf("listar_unidades"), data.calls)
    }

    @Test fun `limite por hora, pergunta vazia e provedor desligado`() {
        val chat = object : AssistantChatPort {
            override fun answer(conversation: AssistantConversation, toolbox: AssistantToolbox) = AssistantChatOutcome.Disabled
        }
        val query = ask(chat, max = 1)
        assertEquals(AssistantStatus.DISABLED, query.execute(AskAssistantInput("pdf", emptyList(), null)).status)
        assertEquals(AssistantStatus.USER_LIMIT, query.execute(AskAssistantInput("pdf", emptyList(), null)).status)
        assertFailsWith<ValidationException> { query.execute(AskAssistantInput("  ", emptyList(), null)) }
    }

    // --- laço de ferramentas do adaptador ---
    private class ScriptedModel(private val steps: List<(ChatRequest) -> AiMessage>) : ChatModel {
        val requests = mutableListOf<ChatRequest>()
        override fun doChat(chatRequest: ChatRequest): ChatResponse {
            requests += chatRequest
            return ChatResponse.builder().aiMessage(steps[requests.size - 1](chatRequest)).build()
        }
    }

    @Test fun `adaptador executa a ferramenta pedida e devolve o resultado ao modelo`() {
        val model = ScriptedModel(listOf(
            { AiMessage.from(listOf(ToolExecutionRequest.builder().id("1").name("listar_unidades").arguments("{}").build())) },
            { request -> AiMessage.from("Unidades: " + (request.messages().last() as ToolExecutionResultMessage).text()) },
        ))
        val outcome = LangChain4jAssistantChat(listOf(NamedAssistantModel("openai", "deepseek", model)))
            .answer(AssistantConversation("sistema", emptyList(), "quais unidades?"), data)
        assertEquals(AssistantChatOutcome.Answered("Unidades: [\"UTI GERAL 1\"]", "openai", "deepseek"), outcome)
        assertEquals("listar_unidades", model.requests.first().toolSpecifications().single().name())
    }

    @Test fun `cota esgotada passa para o proximo provedor`() {
        val busy = ScriptedModel(listOf({ throw RateLimitException("429") }))
        val spare = ScriptedModel(listOf({ AiMessage.from("resposta da reserva") }))
        val outcome = LangChain4jAssistantChat(listOf(NamedAssistantModel("openai", "deepseek", busy), NamedAssistantModel("gemini", "flash", spare)))
            .answer(AssistantConversation("sistema", emptyList(), "oi"), data)
        assertEquals(AssistantChatOutcome.Answered("resposta da reserva", "gemini", "flash"), outcome)
    }
}

class AssistantImportDraftTest {
    private val ped = java.util.UUID.randomUUID(); private val gastro = java.util.UUID.randomUUID(); private val emergencia = java.util.UUID.randomUUID()
    private val ana = com.nsp.dashboard.assistant.adapter.data.MonitoringImportDrafts.Person(java.util.UUID.randomUUID(), "Ana Gestora Ficticia", Role.MANAGER)
    private val bia = com.nsp.dashboard.assistant.adapter.data.MonitoringImportDrafts.Person(java.util.UUID.randomUUID(), "Bia Colaboradora", Role.COLLABORATOR)
    private val drafts = com.nsp.dashboard.assistant.adapter.data.MonitoringImportDrafts({ listOf(ana, bia) },
        { listOf(ped to "UTI PEDIÁTRICA", gastro to "2A - GASTRO", emergencia to "EMERGÊNCIA PEDIÁTRICA") }, tools.jackson.databind.json.JsonMapper.builder().build())
    private val sheet = AssistantAttachment("10 OUTUBRO - FICTICIO.xlsx", "ANNA", "2026-10", 30, 5, listOf(
        AssistantAttachmentUnit("UTI PED", ped, 10, 0, "Bia Colaboradora"), AssistantAttachmentUnit("ENFERMARIA GASTRO", null, 8, 0, null),
        AssistantAttachmentUnit("EME. PED", emergencia, 12, 5, null)), 0, 1)

    @Test fun `sem orientacao a ficha usa a sugestao do sistema e aponta o que falta`() {
        val draft = drafts.prepare(sheet, "{}")
        assertEquals(ana.id, draft.authorId, "ANNA na planilha = Ana (letra dobrada)")
        assertEquals(mapOf("UTI PED" to ped.toString(), "EME. PED" to emergencia.toString()), draft.units)
        assertTrue(draft.problems.any { "ENFERMARIA GASTRO" in it }, draft.problems.toString())
        assertTrue(draft.problems.any { "colaborador" in it }, draft.problems.toString())
    }

    @Test fun `o que a pessoa disse vira a escolha da ficha`() {
        val draft = drafts.prepare(sheet, """{"unidades":"enfermaria gastro = 2A GASTRO; EME. PED = não carregar","colaborador_responsavel":"Bia"}""")
        assertEquals(mapOf("UTI PED" to ped.toString(), "ENFERMARIA GASTRO" to gastro.toString(), "EME. PED" to "skip"), draft.units)
        assertEquals(bia.id, draft.collaboratorId)
        assertEquals(emptyList(), draft.problems)
        assertTrue("ENFERMARIA GASTRO → 2A - GASTRO" in draft.summary && "nada foi gravado" in draft.summary, draft.summary)
    }

    @Test fun `nome que nao existe vira pendencia, nunca chute`() {
        val draft = drafts.prepare(sheet, """{"quem_lancou":"Carlos","unidades":{"ENFERMARIA GASTRO":"UTI"}}""")
        assertEquals(null, draft.authorId)
        assertTrue(draft.problems.any { "Carlos" in it } && draft.problems.any { "\"UTI\"" in it }, draft.problems.toString())
    }

    @Test fun `correcao anterior continua valendo quando a pessoa so muda outra coisa`() {
        val first = drafts.prepare(sheet, """{"unidades":"ENFERMARIA GASTRO = 2A GASTRO; EME. PED = não carregar"}""")
        val current = DraftChoices(first.competence, first.authorId, first.units, first.collaboratorId)
        val next = drafts.prepare(sheet.copy(current = current), """{"colaborador_responsavel":"Bia"}""")
        assertEquals(first.units, next.units)
        assertEquals(bia.id, next.collaboratorId)
        assertEquals(emptyList(), next.problems)
    }
}

class NotificationListDraftTest {
    private val alfa = java.util.UUID.randomUUID(); private val beta = java.util.UUID.randomUUID(); private val norte = java.util.UUID.randomUUID()
    private val outras = java.util.UUID.randomUUID(); private val enfermeiro = java.util.UUID.randomUUID()
    private val drafts = com.nsp.dashboard.assistant.adapter.data.NotificationListDrafts(
        { listOf(alfa to "5A - ALFA", beta to "5A BETA", norte to "ALA NORTE") },
        { listOf(outras to "OUTRAS CATEGORIAS PROFISSIONAIS", enfermeiro to "ENFERMEIRO") }, { emptyList() }, tools.jackson.databind.json.JsonMapper.builder().build())
    private val list = NotificationListAttachment("LISTA FICTICIA 2031.xlsx", 2031, listOf(1, 2), 30, listOf(
        NotificationListUnit("ALA NORTE", 20, norte, emptyList(), null), NotificationListUnit("5 A", 10, null, listOf("5A - ALFA", "5A BETA"), "5A BETA")),
        listOf(NotificationListName("OUTRAS CATEGORIAS", 4, null, listOf("OUTRAS CATEGORIAS PROFISSIONAIS")), NotificationListName("SEM INFORMAÇÃO", 1, null, emptyList())),
        emptyList(), 12, listOf("Queda / Da própria altura"), emptyList())

    @Test fun `sem conversa a ficha aponta unidade ambigua, categorias e descricoes, sem escolher`() {
        val draft = drafts.prepare(list, "{}")
        assertEquals(mapOf("ALA NORTE" to norte.toString()), draft.units)
        assertEquals(2031, draft.year)
        assertTrue(draft.problems.any { "\"5 A\"" in it && "5A BETA" in it }, draft.problems.toString())
        assertTrue(draft.problems.any { "OUTRAS CATEGORIAS" in it } && draft.problems.any { "SEM INFORMAÇÃO" in it }, draft.problems.toString())
        assertTrue(draft.problems.any { it.startsWith("Falta dizer se as descrições entram") }, draft.problems.toString())
    }

    @Test fun `o que a pessoa decide vira a ficha e uma palavra basta entre as candidatas`() {
        val draft = drafts.prepare(list, """{"unidades":"5 A = beta","categorias":"OUTRAS CATEGORIAS = Outras categorias profissionais; SEM INFORMAÇÃO = não entra","descricoes":"não carregar"}""")
        assertEquals(beta.toString(), draft.units["5 A"])
        assertEquals(mapOf("OUTRAS CATEGORIAS" to outras.toString(), "SEM INFORMAÇÃO" to "skip"), draft.categories)
        assertEquals(false, draft.descriptions)
        assertEquals(emptyList(), draft.problems)
        val next = drafts.prepare(list.copy(current = NotificationListChoicesSnapshot(draft.year, draft.units, draft.categories, draft.classifications, draft.descriptions)), """{"ano":"2030"}""")
        assertEquals(2030, next.year); assertEquals(draft.units, next.units); assertEquals(emptyList(), next.problems)
        assertTrue(drafts.prepare(list, """{"unidades":"5 A = UTI"}""").problems.any { "\"UTI\"" in it })
    }
}
