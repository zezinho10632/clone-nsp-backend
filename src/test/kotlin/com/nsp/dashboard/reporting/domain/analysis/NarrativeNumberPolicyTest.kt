package com.nsp.dashboard.reporting.domain.analysis

import org.junit.jupiter.api.Test
import kotlin.test.*

class NarrativeNumberPolicyTest {
    private val policy = NarrativeNumberPolicy()
    private fun forbidden(text: String, vararg facts: String) = policy.forbiddenNumbers(listOf(text), facts.map { it.toBigDecimal() })

    @Test fun `percentuais variacoes meses anos e contagens presentes sao aceitos`() {
        assertTrue(forbidden("68,5%; +2,4 pts; -5,5; 9 de 9 meses; 2025; 31 registros (19% do total)",
            "68.5", "2.4", "5.5", "2025", "31", "19").isEmpty())
    }
    @Test fun `numero inventado e ano ausente sao proibidos`() {
        assertEquals(setOf("24", "2025", "19"), forbidden("24 horas em 2025: 31 registros (19% do total)", "31"))
    }
    @Test fun `arredondamentos absolutos e sinais trocados sao permitidos`() {
        assertTrue(forbidden("68,5; 69; -68,5; +5,5; 6", "68.54", "-5.54").isEmpty())
        assertEquals(setOf("68,7"), forbidden("68,7", "68.54"))
    }
    @Test fun `milhar com ponto somente quando inteiro consta literalmente dos fatos`() {
        assertTrue(forbidden("1.234 registros", "1234").isEmpty())
        assertEquals(setOf("1.234"), forbidden("1.234 registros", "50"))
        assertTrue(forbidden("68.5", "68.5").isEmpty())
        assertEquals(setOf("13"), forbidden("12 meses e 13 meses"))
    }
    @Test fun `tolerancia arredonda a uma casa e nao extrai numeros de nomes de campos`() {
        assertTrue(forbidden("31,04", "31").isEmpty())
        assertEquals(setOf("31,06"), forbidden("31,06", "31"))
        assertTrue(forbidden("Sem valores numéricos.").isEmpty())
    }
    @Test fun `narrativa exige resumo e recomendacao e respeita limites`() {
        assertFailsWith<IllegalArgumentException> { ReportNarrative("", emptyList(), emptyList(), listOf("Revisar")) }
        assertFailsWith<IllegalArgumentException> { ReportNarrative("Resumo", emptyList(), emptyList(), emptyList()) }
        assertFailsWith<IllegalArgumentException> { ReportNarrative("a".repeat(1201), emptyList(), emptyList(), listOf("Revisar")) }
        assertFailsWith<IllegalArgumentException> { ReportNarrative("Resumo", List(9) { "Item" }, emptyList(), listOf("Revisar")) }
        assertFailsWith<IllegalArgumentException> { ReportNarrative("Resumo", emptyList(), emptyList(), listOf("a".repeat(401))) }
    }
}
