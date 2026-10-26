package com.nsp.dashboard.files.domain

import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class NotificationListPolicyTest {
    private val header = listOf("MÊS", "Nº", "SETOR NOTIFICADOR", "NOTIFICAÇÃO RECEBIDAS", "CLASSIFICAÇÃO DO EVENTO", "DESCRIÇÃO DO EVENTO COMPLEMENTAR", "CATEGORIA DO PROFISSIONAL NOTIFICADOR")
    private fun cells(vararg rows: List<String>) = SpreadsheetCells(mapOf("lista" to listOf(header) + rows.toList()))

    @Test fun `le a lista com a coluna MES e o ano do nome do arquivo`() {
        val list = NotificationListPolicy.parse(cells(
            listOf("JAN", "1", "Ala Norte", "Ala Sul", "INCIDENTE SEM DANO ", "Queda / Da própria altura", "ENFERMEIRO"),
            listOf("", "", "", "", "", "", ""),
            listOf("Março", "2", "Ala Sul", "Ala Sul", "CIRCUNSTÂNCIA DE RISCO", "", "MÉDICO"),
            listOf("XYZ", "3", "Ala Sul", "Ala Sul", "CIRCUNSTÂNCIA DE RISCO", "", "MÉDICO"),
        ), "NOTIFICAÇÃO 2031.xlsx")
        assertEquals(2031, list.year)
        assertEquals(listOf(1, 3), list.months)
        assertEquals(listOf(5), list.invalidMonthLines)
        assertEquals("INCIDENTE SEM DANO", list.rows.first().classification)
        assertEquals("Ala Sul", list.rows.first().notified); assertEquals("Ala Norte", list.rows.first().notifier)
        assertNull(list.rows[1].description)
        assertTrue(list.hasNotifier && list.hasDescription)
    }

    @Test fun `planilha sem as colunas da lista nao e lista`() {
        assertFailsWith<NotANotificationListException> {
            NotificationListPolicy.parse(SpreadsheetCells(mapOf("META 01" to listOf(listOf("PACIENTE", "LEITO")))), "AGOSTO.xlsx")
        }
        assertNull(NotificationListPolicy.year("lista 2030 e 2031.xlsx", "aba"))
        assertEquals(12, NotificationListPolicy.month("12.0")); assertNull(NotificationListPolicy.month("13.0")); assertEquals(2, NotificationListPolicy.month("fevereiro"))
    }

    @Test fun `unidade so e escolhida quando nao ha duvida e a ambigua traz a regra do sistema antigo`() {
        val catalog = listOf("5A - ALFA", "5A BETA", "6B ÚNICA", "1A").map { CatalogOption(UUID.randomUUID(), it) }
        val aliases = mapOf("ENFERMARIA 5 A" to "5A BETA")
        assertEquals("1A", NotificationListPolicy.matchUnit("1 A", catalog, aliases).sector?.name)
        assertEquals("6B ÚNICA", NotificationListPolicy.matchUnit("6 B", catalog, aliases).sector?.name)
        val ambiguous = NotificationListPolicy.matchUnit("5 A", catalog, aliases)
        assertNull(ambiguous.sector)
        assertEquals(setOf("5A - ALFA", "5A BETA"), ambiguous.candidates.map { it.name }.toSet())
        assertEquals("5A BETA", ambiguous.hint?.name)
        assertNull(NotificationListPolicy.matchUnit("CIHDOTT", catalog, aliases).sector)
    }

    @Test fun `categoria fora do cadastro vira sugestao e nunca escolha`() {
        val catalog = listOf("OUTRAS CATEGORIAS PROFISSIONAIS", "FONOAUDIÓLOGO", "TEC. EM ENFERMAGEM").map { CatalogOption(UUID.randomUUID(), it) }
        assertEquals("TEC. EM ENFERMAGEM", NotificationListPolicy.matchName("Tec. em Enfermagem", catalog).target?.name)
        assertEquals(listOf("OUTRAS CATEGORIAS PROFISSIONAIS"), NotificationListPolicy.matchName("OUTRAS CATEGORIAS", catalog).suggestions.map { it.name })
        assertEquals(listOf("FONOAUDIÓLOGO"), NotificationListPolicy.matchName("FONOAUDIÓLOGA", catalog).also { assertNull(it.target) }.suggestions.map { it.name })
        assertTrue(NotificationListPolicy.matchName("SEM INFORMAÇÃO", catalog).suggestions.isEmpty())
    }
}
