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
    @Test fun `falhas estruturais que sobraram usam mensagens catalogadas`() {
        fun error(message: String, kind: String, mutate: (MutableMap<String, List<List<String>>>) -> Unit) {
            val data = cells(); mutate(data)
            val ex = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(data)).selection(null) }
            assertTrue(ex.details.toString().contains(message) && ex.details.toString().contains(kind), ex.details.toString())
        }
        // Aba NOTIFICAÇÕES com linhas preenchidas mas sem a coluna chave continua erro de formato.
        error(SpreadsheetMessages.NO_SECTOR_COLUMN, "MISSING_COLUMN") { it["NOTIFICACOES"] = listOf(listOf("outra coluna"), listOf("Ala Fictícia")) }
        error(SpreadsheetMessages.NO_DATA, "EMPTY") { it.clear() }
        error(SpreadsheetMessages.NO_DATA, "EMPTY") { data ->
            data["NOTIFICACOES"] = listOf(listOf("SETOR NOTIFICADOR")); data["METAS"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "-", ""))
            data["RISCO QUEDA"] = listOf(listOf("UNIDADE")); data.remove("RISCO LP"); data["EVENTOS ADVERSOS"] = listOf(listOf("SETOR"), listOf("Ala Fictícia", "", "-"))
        }
    }
    private fun parse(data: Map<String, List<List<String>>>) = SpreadsheetPolicy.parse(SpreadsheetCells(data))
    private fun only(vararg names: String) = cells().filterKeys { it in names }
    @Test fun `so a aba de notificacoes basta`() {
        val parsed = parse(only("NOTIFICACOES"))
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS), parsed.available)
        assertEquals(listOf("Ala Fictícia"), parsed.rows.map { it.sector })
    }
    @Test fun `so a aba de eventos adversos basta`() {
        val parsed = parse(only("EVENTOS ADVERSOS"))
        assertEquals(listOf(SpreadsheetBlock.ADVERSE_EVENTS), parsed.available)
        assertEquals(5.0, parsed.rows.single().values["quantityCases"])
    }
    @Test fun `caso real notificacoes e eventos adversos com metas e riscos presentes mas vazios`() {
        // O modelo baixado tem as cinco abas: METAS e riscos só com o título, ou com a unidade e células vazias/traço.
        val data = cells()
        data["METAS"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "", "-", "", "", "", "", "", ""))
        data["RISCO QUEDA"] = listOf(listOf("UNIDADE"))
        data["RISCO LP"] = listOf(listOf("UNIDADE"), listOf("TOTAL"))
        val parsed = parse(data)
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.ADVERSE_EVENTS), parsed.available)
        assertEquals(setOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.ADVERSE_EVENTS), parsed.rows.map { it.block }.toSet())
    }
    @Test fun `as cinco abas continuam como antes`() {
        val parsed = parse(cells())
        assertEquals(SpreadsheetBlock.entries, parsed.available)
        assertEquals(SpreadsheetBlock.entries, parsed.selection(null))
        assertEquals(5, parsed.rows.size)
    }
    @Test fun `metas e riscos sao blocos independentes`() {
        val data = cells(); data["RISCO QUEDA"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "-", "-", "-", "", ""))
        val parsed = parse(data)
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.COMPLIANCE, SpreadsheetBlock.PRESSURE_INJURY, SpreadsheetBlock.ADVERSE_EVENTS), parsed.available)
        assertTrue(parsed.rows.none { it.block == SpreadsheetBlock.FALL_RISK })
    }
    @Test fun `aba com dado continua com a validacao de valor quando entra na carga`() {
        val data = only("NOTIFICACOES", "METAS").toMutableMap(); data["METAS"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "", "101"))
        assertTrue(assertFailsWith<SpreadsheetValidationException> { parse(data).selection(null) }.details.toString().contains("BAD_NUMBER"))
        val negative = only("EVENTOS ADVERSOS").toMutableMap(); negative["EVENTOS ADVERSOS"] = listOf(listOf("SETOR"), listOf("Ala Fictícia", "-1", ""))
        assertTrue(assertFailsWith<SpreadsheetValidationException> { parse(negative).selection(null) }.details.toString().contains("BAD_NUMBER"))
    }
    @Test fun `problema de conteudo fica no bloco e so recusa se o bloco entrar`() {
        // Planilha antiga: METAS com lixo, as outras abas certas.
        val data = cells(); data["METAS"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "0,91", "abc", "93"))
        val parsed = parse(data)
        assertEquals(SpreadsheetBlock.entries, parsed.available)
        val problem = parsed.problems.single()
        assertEquals(SpreadsheetBlock.COMPLIANCE, problem.block); assertEquals("BAD_NUMBER", problem.kind)
        assertEquals("METAS, linha 2, coluna C", problem.field); assertTrue(problem.message.contains("abc"))
        assertTrue(parsed.rows.none { it.block == SpreadsheetBlock.COMPLIANCE })
        // Sem a aba com problema: passa.
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.ADVERSE_EVENTS),
            parsed.selection(setOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.ADVERSE_EVENTS)))
        // Sem escolha ou escolhendo a aba: o mesmo erro de antes, com block e availableBlocks no detalhe.
        for (choice in listOf(null, setOf(SpreadsheetBlock.COMPLIANCE), setOf(SpreadsheetBlock.COMPLIANCE, SpreadsheetBlock.NOTIFICATIONS))) {
            val ex = assertFailsWith<SpreadsheetValidationException> { parsed.selection(choice) }
            assertEquals(mapOf("fields" to listOf(mapOf("field" to "METAS, linha 2, coluna C", "message" to problem.message, "kind" to "BAD_NUMBER",
                "block" to "COMPLIANCE", "availableBlocks" to SpreadsheetBlock.entries.map { it.name }))), ex.details)
        }
    }
    @Test fun `sem escolha lanca o primeiro problema na ordem do enum e bloco com problema conta como dado`() {
        val data = only("NOTIFICACOES", "RISCO LP").toMutableMap()
        data["NOTIFICACOES"] = listOf(listOf("OUTRA"), listOf("Ala Fictícia"))
        data["RISCO LP"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "101"))
        val parsed = parse(data)
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.PRESSURE_INJURY), parsed.available); assertTrue(parsed.rows.isEmpty())
        val first = assertFailsWith<SpreadsheetValidationException> { parsed.selection(null) }.details.toString()
        assertTrue(first.contains("MISSING_COLUMN") && first.contains("block=NOTIFICATIONS") && first.contains("field=file"), first)
        val lp = assertFailsWith<SpreadsheetValidationException> { parsed.selection(setOf(SpreadsheetBlock.PRESSURE_INJURY)) }.details.toString()
        assertTrue(lp.contains("BAD_NUMBER") && lp.contains("block=PRESSURE_INJURY"), lp)
        // Nada escolhido com dado: recusa no campo blocks, também com os disponíveis.
        val none = assertFailsWith<SpreadsheetValidationException> { parsed.selection(setOf(SpreadsheetBlock.COMPLIANCE)) }.details.toString()
        assertTrue(none.contains("field=blocks") && none.contains("availableBlocks=[NOTIFICATIONS, PRESSURE_INJURY]"), none)
    }
    @Test fun `escolha das abas`() {
        val parsed = parse(only("NOTIFICACOES", "METAS", "EVENTOS ADVERSOS"))
        assertEquals(parsed.available, parsed.selection(emptySet()))
        assertEquals(listOf(SpreadsheetBlock.COMPLIANCE), parsed.selection(setOf(SpreadsheetBlock.COMPLIANCE)))
        // Escolhida sem dado é ignorada; a ordem é a do enum, não a da escolha.
        assertEquals(listOf(SpreadsheetBlock.NOTIFICATIONS, SpreadsheetBlock.ADVERSE_EVENTS),
            parsed.selection(linkedSetOf(SpreadsheetBlock.ADVERSE_EVENTS, SpreadsheetBlock.FALL_RISK, SpreadsheetBlock.NOTIFICATIONS)))
        assertEquals(listOf(SpreadsheetBlock.COMPLIANCE), parsed.rowsOf(listOf(SpreadsheetBlock.COMPLIANCE)).map { it.block })
        val ex = assertFailsWith<SpreadsheetValidationException> { parsed.selection(setOf(SpreadsheetBlock.FALL_RISK, SpreadsheetBlock.PRESSURE_INJURY)) }
        assertTrue(ex.details.toString().contains("field=blocks") && ex.details.toString().contains(SpreadsheetMessages.NO_SELECTED_DATA), ex.details.toString())
    }
    @Test fun `lista do ano com SETOR NOTIFICADOR sozinha continua sendo reconhecida`() {
        val list = mapOf("NOTIFICAÇÃO 2025" to listOf(listOf("MÊS", "SETOR NOTIFICADOR", "SETOR NOTIFICADO", "CLASSIFICAÇÃO DO EVENTO"), listOf("JAN", "Ala Fictícia", "Ala Fictícia", "INCIDENTE")))
        assertTrue(assertFailsWith<SpreadsheetValidationException> { parse(list) }.details.toString().contains("NOTIFICATION_LIST"))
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
    @Test fun `valor ruim diz aba, linha e coluna como o Excel mostra`() {
        val data = cells(); data["METAS"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "0,91", "abc", "93", "94", "95", "96", "97", "98"))
        val ex = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(data, mapOf("METAS" to listOf(1, 5)))).selection(null) }
        val text = ex.details.toString()
        assertTrue(text.contains("METAS, linha 5, coluna C"), text); assertTrue(text.contains("abc")); assertTrue(text.contains("BAD_NUMBER"))
        val ratio = cells(); ratio["RISCO QUEDA"] = listOf(listOf("UNIDADE"), listOf("Ala Fictícia", "10", "20", "30", "9", "4"))
        assertTrue(assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(ratio)).selection(null) }.details.toString().contains("RISCO QUEDA, linha 2, coluna E"))
    }
    @Test fun `aba que falta e ignorada e coluna que falta diz onde procurar`() {
        val noSheet = cells(); noSheet.remove("EVENTOS ADVERSOS")
        assertFalse(SpreadsheetBlock.ADVERSE_EVENTS in SpreadsheetPolicy.parse(SpreadsheetCells(noSheet)).available)
        val empty = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(mapOf("OUTRA" to listOf(listOf("x"))))) }.details.toString()
        assertTrue(empty.contains("EMPTY") && empty.contains("Abas encontradas: OUTRA"), empty)
        // Aba NOTIFICAÇÕES só com o título errado e sem linhas: é aba vazia, ignorada.
        val headerOnly = cells(); headerOnly["NOTIFICACOES"] = listOf(listOf("OUTRA"))
        assertFalse(SpreadsheetBlock.NOTIFICATIONS in SpreadsheetPolicy.parse(SpreadsheetCells(headerOnly)).available)
        val noColumn = cells(); noColumn["NOTIFICACOES"] = listOf(listOf("OUTRA"), listOf("x"))
        val column = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(noColumn)).selection(null) }.details.toString()
        assertTrue(column.contains("MISSING_COLUMN") && column.contains("na aba NOTIFICACOES (linha dos títulos)"), column)
    }
    @Test fun `lista de notificacoes do ano enviada como planilha do mes e reconhecida`() {
        val list = linkedMapOf("NOTIFICAÇÃO 2025" to listOf(listOf("MÊS", "SETOR NOTIFICADO", "CLASSIFICAÇÃO DO EVENTO"), listOf("JAN", "Ala Fictícia", "INCIDENTE")))
        val ex = assertFailsWith<SpreadsheetValidationException> { SpreadsheetPolicy.parse(SpreadsheetCells(list)) }
        assertTrue(ex.details.toString().contains("NOTIFICATION_LIST") && ex.details.toString().contains("lista de notificações do ano"))
    }
    @Test fun `a planilha diz de que mes e`() {
        val titled = cells(); titled["EVENTOS ADVERSOS"] = listOf(listOf("AGOSTO (2026)", "", ""), listOf("SETOR", "Casos", "Notificações"), listOf("Ala Fictícia", "5", "12"))
        assertEquals(8 to 2026, SpreadsheetPolicy.parse(SpreadsheetCells(titled)).let { it.sheetMonth!! to it.sheetYear!! })
        val dated = cells(); dated["NOTIFICACOES"] = listOf(listOf("SETOR NOTIFICADOR", "DATA DA NOTIFICAÇÃO"), listOf("Ala Fictícia", "46091.0"), listOf("Ala Fictícia", "10/03/2026"), listOf("Ala Fictícia", "46092"))
        assertEquals(3 to 2026, SpreadsheetPolicy.parse(SpreadsheetCells(dated)).let { it.sheetMonth!! to it.sheetYear!! })
        assertNull(SpreadsheetPolicy.parse(SpreadsheetCells(cells())).sheetMonth)
        // Com uma só das duas abas o mês continua detectado.
        val titledOnly = titled.filterKeys { it == "EVENTOS ADVERSOS" }
        assertEquals(8 to 2026, SpreadsheetPolicy.parse(SpreadsheetCells(titledOnly)).let { it.sheetMonth!! to it.sheetYear!! })
        val datedOnly = dated.filterKeys { it == "NOTIFICACOES" }
        assertEquals(3 to 2026, SpreadsheetPolicy.parse(SpreadsheetCells(datedOnly)).let { it.sheetMonth!! to it.sheetYear!! })
        assertEquals(8 to 2026, SheetPeriod.detect(null, titled.getValue("EVENTOS ADVERSOS")))
        assertEquals(3 to 2026, SheetPeriod.detect(dated.getValue("NOTIFICACOES"), null))
        assertNull(SheetPeriod.detect(null, null))
    }
}
