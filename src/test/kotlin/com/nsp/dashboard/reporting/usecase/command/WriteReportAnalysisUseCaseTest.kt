package com.nsp.dashboard.reporting.usecase.command

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.*
import com.nsp.dashboard.reporting.domain.analysis.AnalysisUnavailableReason
import com.nsp.dashboard.reporting.usecase.port.*
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.time.*
import java.util.UUID
import kotlin.test.*

class WriteReportAnalysisUseCaseTest {
    private val mapper = jacksonObjectMapper()
    private val current = mockk<CurrentUserProvider>()
    private val user = AuthenticatedUser(UUID.randomUUID(), "teste@example.test", "Teste", Role.ADMIN, emptySet())
    private val clock = MutableClock()
    private val seen = mutableListOf<NarrationRequest>()
    private val outcomes = ArrayDeque<NarrationOutcome>()
    private var knowledgeKeys = emptySet<String>()
    private val usecase = WriteReportAnalysisUseCase(ReportNarratorPort { seen.add(it); outcomes.removeFirst() },
        ReportKnowledgePort { keys -> knowledgeKeys = keys; listOf("Conhecimento do indicador") }, current, mapper, clock, 2)
    init { every { current.require() } returns user }
    private fun input(facts: String = """{"value":68.5,"year":2025,"indicators":[{"key":"handHygieneAdherence"}]}""") =
        WriteReportAnalysisInput("UTI", "janeiro a setembro", 2025, mapper.readTree(facts))
    private fun written(summary: String = "Adesão de 68,5%.") = NarrationOutcome.Written(
        mapper.writeValueAsString(mapOf("summary" to summary, "attention" to listOf("Revisar adesão."),
            "highlights" to emptyList<String>(), "recommendations" to listOf("Revisar o indicador fora da meta."))), "gemini", "modelo-real")

    @Test fun `escrito retorna texto provedor modelo e conhecimento no prompt`() {
        outcomes.add(written()); val result = usecase.execute(input())
        assertEquals(ReportAnalysisStatus.WRITTEN, result.status); assertNull(result.reason)
        assertEquals("modelo-real", result.model); assertEquals("gemini", result.provider)
        assertEquals(setOf("handHygieneAdherence"), knowledgeKeys)
        assertTrue(seen.single().userPrompt.contains("Conhecimento do indicador"))
        assertTrue(seen.single().userPrompt.contains("UTI")); assertTrue(seen.single().systemPrompt.contains("SOMENTE"))
    }
    @Test fun `numero inventado provoca retry e nova resposta valida e aceita`() {
        outcomes.add(written("Revisar em 24 horas.")); outcomes.add(written())
        assertEquals(ReportAnalysisStatus.WRITTEN, usecase.execute(input()).status)
        assertEquals(2, seen.size); assertTrue(seen.last().userPrompt.contains("24"))
    }
    @Test fun `nova violacao retorna rejeitado e nao entra no cache`() {
        repeat(3) { outcomes.add(written("Revisar em 24 horas.")) }
        assertEquals(AnalysisUnavailableReason.REJECTED, usecase.execute(input()).reason)
        outcomes.add(written())
        assertEquals(ReportAnalysisStatus.WRITTEN, usecase.execute(input()).status)
        assertEquals(4, seen.size)
    }
    @Test fun `limite provedor desabilitado e falha retornam indisponibilidade`() {
        for ((outcome, reason) in listOf(NarrationOutcome.RateLimited to AnalysisUnavailableReason.RATE_LIMITED,
            NarrationOutcome.Disabled to AnalysisUnavailableReason.DISABLED)) {
            outcomes.add(outcome); val result = usecase.execute(input())
            assertEquals(ReportAnalysisStatus.UNAVAILABLE, result.status); assertEquals(reason, result.reason)
            assertNull(result.narrative); assertNull(result.model)
        }
    }
    @Test fun `falha de transporte retorna failed`() {
        outcomes.add(NarrationOutcome.Failed("Timeout"))
        assertEquals(AnalysisUnavailableReason.FAILED, usecase.execute(input()).reason)
    }
    @Test fun `aceita JSON em bloco de codigo`() {
        val ok = written(); outcomes.add(ok.copy(json = "```json\n${ok.json}\n```"))
        assertEquals(ReportAnalysisStatus.WRITTEN, usecase.execute(input()).status)
    }
    @Test fun `JSON invalido ou sem invariantes retorna failed sem retry`() {
        outcomes.add(written().copy(json = "não é JSON"))
        assertEquals(AnalysisUnavailableReason.FAILED, usecase.execute(input()).reason)
        outcomes.add(written().copy(json = """{"summary":"Ok","attention":[],"highlights":[],"recommendations":[]}"""))
        assertEquals(AnalysisUnavailableReason.FAILED, usecase.execute(input()).reason)
        assertEquals(2, seen.size)
    }
    @Test fun `JSON com segundo documento nao e aceito`() {
        outcomes.add(written().let { it.copy(json = it.json + " {}") })
        assertEquals(AnalysisUnavailableReason.FAILED, usecase.execute(input()).reason)
    }
    @Test fun `cache canonico nao chama porta nem consome limite mesmo com cota esgotada`() {
        outcomes.add(written()); usecase.execute(input("""{"a":1,"b":68.5}"""))
        outcomes.add(written()); usecase.execute(input("""{"different":68.5}"""))
        val cached = usecase.execute(input("""{"b":68.50,"a":1.0}"""))
        assertTrue(cached.cached); assertEquals(2, seen.size)
        assertEquals(AnalysisUnavailableReason.USER_LIMIT, usecase.execute(input()).reason)
    }
    @Test fun `janela deslizante e por pessoa e libera depois de uma hora`() {
        repeat(2) { outcomes.add(NarrationOutcome.Disabled); usecase.execute(input()) }
        assertEquals(AnalysisUnavailableReason.USER_LIMIT, usecase.execute(input()).reason)
        every { current.require() } returns user.copy(id = UUID.randomUUID())
        outcomes.add(NarrationOutcome.Disabled); assertEquals(AnalysisUnavailableReason.DISABLED, usecase.execute(input()).reason)
        every { current.require() } returns user
        clock.now = clock.now.plusSeconds(3600)
        outcomes.add(NarrationOutcome.Disabled); assertEquals(AnalysisUnavailableReason.DISABLED, usecase.execute(input()).reason)
    }
    @Test fun `cache expira em vinte e quatro horas`() {
        outcomes.add(written()); usecase.execute(input())
        clock.now = clock.now.plusSeconds(86400)
        outcomes.add(written()); assertFalse(usecase.execute(input()).cached); assertEquals(2, seen.size)
    }
    @Test fun `cache tem no maximo duzentas entradas`() {
        val many = WriteReportAnalysisUseCase(ReportNarratorPort { written() }, ReportKnowledgePort { emptyList() },
            current, mapper, clock, 300)
        for (i in 0..200) many.execute(input().copy(sectorName = "Setor $i"))
        assertTrue(many.execute(input().copy(sectorName = "Setor 200")).cached)
        assertFalse(many.execute(input().copy(sectorName = "Setor 0")).cached)
    }
    private class MutableClock(var now: Instant = Instant.parse("2026-01-01T00:00:00Z")) : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }
}
