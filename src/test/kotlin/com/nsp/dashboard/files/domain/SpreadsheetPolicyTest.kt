package com.nsp.dashboard.files.domain

import org.junit.jupiter.api.Test
import kotlin.test.*

class SpreadsheetPolicyTest {
    private fun cells() = linkedMapOf(
        "NOTIFICACOES" to listOf(listOf("SETOR NOTIFICADOR"), listOf("Ala Fictícia")),
        "METAS" to listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "0,91", "92", "93", "94", "95", "96", "97", "98")),
        "RISCO QUEDA" to listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "10", "20", "30", "3", "4")),
        "RISCO LP" to listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "5", "10", "15", "20", "25", "30", "2", "4")),
        "EVENTOS ADVERSOS" to listOf(listOf("SETOR", "Casos", "Notificações"), listOf("Ala Fictícia", "5", "12")))
    @Test fun `ordem das oito metas preserva admissao intercalada`() {
        val row = SpreadsheetPolicy.parse(SpreadsheetCells(cells())).rows.single { it.block == SpreadsheetBlock.COMPLIANCE }
        assertEquals(91.0, row.values["completeWristband"])
        assertEquals(95.0, row.values["fallRiskAssessmentAdmission"])
        assertEquals(96.0, row.values["fallRiskAssessment"])
        assertEquals(97.0, row.values["pressureInjuryRiskAssessmentAdmission"])
        assertEquals(98.0, row.values["pressureInjuryRiskAssessment"])
    }
    @Test fun `riscos do menor para maior e razoes independentes`() {
        val rows = SpreadsheetPolicy.parse(SpreadsheetCells(cells())).rows
        val fall = rows.single { it.block == SpreadsheetBlock.FALL_RISK }.values
        assertEquals(mapOf("lowRisk" to 10.0, "mediumRisk" to 20.0, "highRisk" to 30.0, "assessedOnAdmission" to 75.0), fall)
        val lp = rows.single { it.block == SpreadsheetBlock.PRESSURE_INJURY }.values
        assertEquals(5.0, lp["notAssessed"]); assertEquals(15.0, lp["moderateRisk"]); assertEquals(20.0, lp["mediumRisk"])
        assertEquals(30.0, lp["veryHigh"]); assertEquals(50.0, lp["assessedOnAdmission"])
    }
    @Test fun `revisao sabe de que celula saiu cada valor`() {
        // Linhas em branco no Excel: o leitor informa o número real da linha.
        val rows = SpreadsheetPolicy.parse(SpreadsheetCells(cells(), mapOf("METAS" to listOf(1, 4), "RISCO QUEDA" to listOf(1, 2), "EVENTOS ADVERSOS" to listOf(1, 7)))).rows
        val goals = rows.single { it.block == SpreadsheetBlock.COMPLIANCE }
        assertEquals("METAS!B4", goals.sources["completeWristband"]); assertEquals("METAS!I4", goals.sources["pressureInjuryRiskAssessment"])
        assertEquals("RISCO QUEDA!E2 ÷ F2", rows.single { it.block == SpreadsheetBlock.FALL_RISK }.sources["assessedOnAdmission"])
        assertEquals("EVENTOS ADVERSOS!C7", rows.single { it.block == SpreadsheetBlock.ADVERSE_EVENTS }.sources["quantityNotifications"])
        assertEquals("NOTIFICACOES", rows.first { it.block == SpreadsheetBlock.NOTIFICATIONS }.sheet)
        assertEquals("AA", SpreadsheetPolicy.columnLetter(26))
    }
    @Test fun `ausencia nao vira zero e denominador zero nao vira percentual`() {
        assertNull(SpreadsheetPolicy.percentage("-", "x")); assertNull(SpreadsheetPolicy.ratio("10", "0", "x"))
        assertNull(SpreadsheetPolicy.ratio("-", "4", "x")); assertEquals(0.0, SpreadsheetPolicy.percentage("0", "x"))
        assertEquals(93.0, SpreadsheetPolicy.percentage("0,93", "x")); assertEquals(0.5, SpreadsheetPolicy.percentage("0,5%", "x"))
        assertEquals(33.33, SpreadsheetPolicy.ratio("1", "3", "x"))
    }
    @Test fun `todas as seis falhas estruturais usam mensagens catalogadas`() {
        fun error(message: String, mutate: (MutableMap<String, List<List<String>>>) -> Unit) {
            val data = cells(); mutate(data)
            val ex = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(data)) }
            assertTrue(ex.details.toString().contains(message))
        }
        error(SpreadsheetMessages.NO_NOTIFICATIONS) { it.remove("NOTIFICACOES") }
        error(SpreadsheetMessages.NO_SECTOR_COLUMN) { it["NOTIFICACOES"] = listOf(listOf("outra coluna")) }
        error(SpreadsheetMessages.EMPTY_NOTIFICATIONS) { it["NOTIFICACOES"] = listOf(listOf("SETOR NOTIFICADOR")) }
        error(SpreadsheetMessages.EMPTY_INDICATORS) { it.remove("METAS"); it.remove("RISCO QUEDA"); it.remove("RISCO LP") }
        error(SpreadsheetMessages.NO_ADVERSE_EVENTS) { it.remove("EVENTOS ADVERSOS") }
        error(SpreadsheetMessages.EMPTY_ADVERSE_EVENTS) { it["EVENTOS ADVERSOS"] = listOf(listOf("SETOR")) }
    }
    @Test fun `valores invalidos sao rejeitados sem truncar contagens`() {
        for (s in listOf("NaN", "Infinity", "texto", "-1", "101")) assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.percentage(s, "x") }
        for (s in listOf("2,5", "2147483648", "-1")) assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.count(s, "x") }
        assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.ratio("5", "4", "x") }
    }
    @Test fun `linhas de total unidade e setores nao viram setores`() {
        val data = cells(); data["METAS"] = data.getValue("METAS") + listOf(listOf("TOTAL", "999"), listOf("SETORES DO HOSPITAL", "999"), listOf(""))
        assertEquals(1, SpreadsheetPolicy.parse(SpreadsheetCells(data)).rows.count { it.block == SpreadsheetBlock.COMPLIANCE })
    }
    @Test fun `eventos adversos aceitam cabeçalho simples do modelo e duplo do app`() {
        val data=cells()
        data["EVENTOS ADVERSOS"] = listOf(listOf("EVENTOS ADVERSOS")) + data.getValue("EVENTOS ADVERSOS")
        val events=SpreadsheetPolicy.parse(SpreadsheetCells(data)).rows.filter { it.block==SpreadsheetBlock.ADVERSE_EVENTS }
        assertEquals(1,events.size); assertEquals(5.0,events.single().values["quantityCases"])
    }
    @Test fun `titulo com mes e ano na aba de eventos adversos nao vira setor`() {
        val data=cells()
        data["EVENTOS ADVERSOS"] = listOf(listOf("NOVEMBRO (2026)"), listOf("UNIDADE", "CASOS", "NOTIFICAÇÃO", "TOTAL"), listOf("Ala Fictícia", "5", "12", "17"))
        val events=SpreadsheetPolicy.parse(SpreadsheetCells(data)).rows.filter { it.block==SpreadsheetBlock.ADVERSE_EVENTS }
        assertEquals(listOf("Ala Fictícia"), events.map { it.sector })
    }
    @Test fun `aliases normalizam acento e pontuacao e fallback preserva acento`() {
        assertEquals("ENFERMARIA 2 A", SectorNames.aliasKey(" Enfermária 2-a "))
        assertEquals("2bcardio", SectorNames.catalogKey("2 B - CARDIO"))
        assertEquals("UTI CIRÚRGICA", SectorNames.canonical("UTI CIRÚRGICA", emptyMap()))
        assertNotEquals(SectorNames.catalogKey("UTI CIRURGICA"), SectorNames.catalogKey("UTI CIRÚRGICA"))
    }
}
