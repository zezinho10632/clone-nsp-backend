package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.shared.domain.ValidationException
import org.junit.jupiter.api.Test
import kotlin.test.*

class MonitoringFieldsTest {
    private val fields = F.fields()
    private fun revise(meta: String = "01", transform: (List<MonitoringQuestion>) -> List<MonitoringQuestion>) = fields.revise(fields.metas + (meta to transform(fields.metas.getValue(meta))), F.user, F.at)
    @Test fun `semente completa e travas protegem so texto`() {
        assertEquals(38, fields.metas.values.sumOf { it.size })
        MonitoringMetas.locked.forEach { (meta, keys) -> keys.forEach { key ->
            assertTrue(fields.metas.getValue(meta).single { it.key == key }.locked)
            assertFailsWith<ValidationException> { revise(meta) { qs -> qs.map { if (it.key == key) it.copy(type = "text", options = emptyList(), percentage = false) else it } } }
            val updated = revise(meta) { qs -> qs.map { if (it.key == key) it.copy(text = "Texto atualizado") else it } }
            assertEquals(2, updated.fields.version)
        } }
    }
    @Test fun `nunca apaga mas desativa preservando respostas antigas`() {
        assertFailsWith<ValidationException> { revise { it.drop(1) } }
        val revised = revise { qs -> qs.map { if (it.key == "pulseira") it.copy(active = false) else it } }
        assertTrue(revised.changes.single().contains("desativou"))
        val data = F.patient(mapOf("01" to mapOf("pulseira" to "NÃO", "pulseira_correta" to "SIM")))
        assertEquals(100.0, MonitoringCalculations.calculate(listOf(data), revised.fields).metas.getValue("01").percent)
        data.validate(revised.fields)
    }
    @Test fun `novas chaves normalizadas distintas e limitadas e ordem auditada`() {
        val revised = revise { it.reversed() + List(2) { MonitoringQuestion("", "Verificação de medicação", "sn", true) } }
        assertEquals(listOf("verificacao_de_medicacao", "verificacao_de_medicacao_2"), revised.fields.metas.getValue("01").takeLast(2).map { it.key })
        assertTrue(revised.changes.any { it.contains("mudou a ordem") })
        assertEquals(F.user, revised.fields.updatedBy)
    }
    @Test fun `validacoes de tipos percentuais listas textos grupos e condicoes`() {
        val invalid = listOf(
            MonitoringQuestion("nova", "x", "yn"), MonitoringQuestion("nova", "Nova", "outra"),
            MonitoringQuestion("nova", "Nova", "text", true), MonitoringQuestion("nova", "Nova", "list", options = listOf("UMA")),
            MonitoringQuestion("nova", "Nova", "list", options = listOf("UMA", "UMA")), MonitoringQuestion("nova", "Nova", "list", options = listOf("UMA", "duas")),
            MonitoringQuestion("nova", "Nova", "sn", group = "g".repeat(61)), MonitoringQuestion("nova", "Nova", "sn", `when` = listOf("tipo", "SIM")),
            MonitoringQuestion("nova", "Nova", "sn", `when` = listOf("nova", "SIM")), MonitoringQuestion("nova", "Nova", "sn", `when` = listOf("pulseira", "TALVEZ")),
        )
        invalid.forEach { q -> assertFailsWith<ValidationException>(q.toString()) { revise { it + q } } }
        assertFailsWith<ValidationException> { revise { it + MonitoringQuestion("a", "Pergunta A", "sn", `when` = listOf("b", "SIM")) + MonitoringQuestion("b", "Pergunta B", "sn", `when` = listOf("a", "SIM")) } }
    }
}
