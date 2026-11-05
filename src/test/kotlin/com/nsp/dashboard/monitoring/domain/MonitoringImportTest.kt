package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class MonitoringImportTest {
    private val sectors = listOf("UTI PEDIÁTRICA", "EMERGÊNCIA PEDIÁTRICA", "2B NEUROCLINICA", "UTI NEUROLÓGICA", "2A - GASTRO", "2A ONCOHEMATO", "2B - CARDIO", "UTI GERAL 1", "UTI GERAL 2")
        .map { UUID.nameUUIDFromBytes(it.toByteArray()) to it }
    private fun id(name: String) = sectors.single { it.second == name }.first

    @Test fun `LGPD importacao compara iniciais com registro entre abas e preserva responsavel`() {
        fun sheet(meta: String, name: String) = ImportSheet(meta, listOf(
            ImportRow(1, listOf("UNIDADE", "REGISTRO", "NOME", "RESPONSAVEL").map { ImportCell(it) }),
            ImportRow(2, listOf("UNIDADE FICTICIA", "12345", name, "Responsável Fictícia").map { ImportCell(it) }),
        ))
        val result = MonitoringWorkbookImport.read(listOf(sheet("META 01", "Ágata de Çedro Élios"), sheet("META 02", "A.C.E.")), F.fieldsWithPlaca())
        assertEquals(1, result.patients.size); assertEquals("ACE", result.patients.single().name)
        assertEquals("12345", result.patients.single().record)
        assertEquals("RESPONSÁVEL FICTÍCIA", result.person)
    }
    @Test fun `LGPD converte uma vez no import incluindo palavra maiuscula inicial E e vazio`() {
        for ((raw, expected) in listOf("MARIA" to "M", "Ester" to "E", "JOAO DA SILVA SANTOS" to "JSS", "" to "")) {
            val sheet = ImportSheet("META 01", listOf(
                ImportRow(1, listOf("UNIDADE", "REGISTRO", "NOME").map { ImportCell(it) }),
                ImportRow(2, listOf("UNIDADE FICTICIA", "12345", raw).map { ImportCell(it) }),
            ))
            val result = MonitoringWorkbookImport.read(listOf(sheet), F.fieldsWithPlaca())
            assertEquals(expected, result.patients.single().name, raw)
        }
    }
    private fun row(number: Int, vararg cells: String) = ImportRow(number, cells.map { ImportCell(it) })
    private fun patientSheet(meta: String, titles: List<String>, vararg answers: List<String>) = ImportSheet("META $meta", listOf(
        row(1, "UNIDADE", "REGISTRO", "NOME", *titles.toTypedArray(), "RESPONSÁVEL PELO LANÇAMENTO", "", "TOTAL"),
    ) + answers.mapIndexed { i, a -> row(i + 2, "UNIDADE FICTICIA", "12345", "Pessoa Ficticia", *a.toTypedArray(), "Colaboradora Ficticia") })

    @Test fun `titulos reais da planilha casam com as perguntas e o resto vira aviso agregado`() {
        val meta01 = MonitoringWorkbookImport.read(listOf(patientSheet("01",
            listOf("O PACIENTE USA PULSEIRA", "A PULSEIRA ESTÁ CORRETA", "PULSEIRA  DE RISCO DE QUEDA", "PLACA DE IDENTIFICAÇÃO CORRETA"),
            listOf("SIM", "NÃO", "N/A", "SIM"))), F.fieldsWithPlaca())
        assertEquals(mapOf("pulseira" to "SIM", "pulseira_correta" to "NÃO", "pulseira_queda" to "NÃO SE APLICA", "placa_identificacao" to "SIM"), meta01.patients.single().answers["01"])
        assertTrue(meta01.issues.none { it.message.startsWith("Colunas não reconhecidas") })
        val meta03 = MonitoringWorkbookImport.read(listOf(patientSheet("03", listOf("ALERGIAS SINALIZADAS EM PRONTUÁRIO", "PRESCRIÇÃO APRAZADA E CHECADA"), listOf("SIM", "NÃO"))), F.fieldsWithPlaca())
        assertEquals(mapOf("alergia_pront" to "SIM", "aprazamento" to "NÃO"), meta03.patients.single().answers["03"])
        val meta06 = MonitoringWorkbookImport.read(listOf(patientSheet("06",
            listOf("ESCALA DE MEWS ADMISSÃO ", "ESCALA DE MEWS DIÁRIO", "ESCALA DE MEOWS OBSTÉTRICA", "ESCALA DE MEOWS DIARIA "),
            listOf("PONTUAÇÃO 1", "SIM", "SIM", "SIM"))), F.fieldsWithPlaca())
        assertEquals(mapOf("mews_adm" to "PONTUAÇÃO 1", "mews_dia" to "SIM"), meta06.patients.single().answers["06"])
        val warning = meta06.issues.single { it.message.startsWith("Colunas não reconhecidas") }
        assertEquals(0, warning.row); assertEquals("META 06", warning.sheet); assertFalse(warning.blocking)
        assertEquals("Colunas não reconhecidas: ESCALA DE MEOWS OBSTÉTRICA, ESCALA DE MEOWS DIARIA", warning.message)
    }
    @Test fun `titulos de outra colaboradora continuam funcionando`() {
        val meta01 = MonitoringWorkbookImport.read(listOf(patientSheet("01", listOf("PULSEIRA", "PULSEIRA CORRETA"), listOf("SIM", "SIM"))), F.fieldsWithPlaca())
        assertEquals(mapOf("pulseira" to "SIM", "pulseira_correta" to "SIM"), meta01.patients.single().answers["01"])
        val meta03 = MonitoringWorkbookImport.read(listOf(patientSheet("03", listOf("SINALIZAÇÃO DE ALERGIAS EM PRONTUÁRIO"), listOf("NÃO"))), F.fieldsWithPlaca())
        assertEquals(mapOf("alergia_pront" to "NÃO"), meta03.patients.single().answers["03"])
        assertTrue((meta01.issues + meta03.issues).none { it.message.startsWith("Colunas não reconhecidas") })
    }
    @Test fun `meta 02 sem as colunas de transicao deixa as respostas em branco`() {
        val reading = MonitoringWorkbookImport.read(listOf(patientSheet("02", listOf("OS PROFISSIONAIS APRESENTAM-SE", "PASSAGEM DE BOLETIM"), listOf("SIM", "SIM"))), F.fieldsWithPlaca())
        assertEquals(setOf("apresentam", "boletim"), reading.patients.single().answers.getValue("02").keys)
    }
    @Test fun `recarga preenche brancos sem apagar nem sobrescrever o que ja esta no sistema`() {
        val base = F.patient(mapOf("01" to mapOf("pulseira" to "SIM", "pulseira_correta" to "")), )
        val sheet = F.patient(mapOf("01" to mapOf("pulseira_correta" to "NÃO", "placa_identificacao" to "SIM"), "06" to mapOf("mews_dia" to "SIM")))
        val reload = MonitoringWorkbookImport.reload(base, sheet)
        assertEquals(mapOf("pulseira" to "SIM", "pulseira_correta" to "NÃO", "placa_identificacao" to "SIM"), reload.data.answers["01"])
        assertEquals(3, reload.filled)
        // Branco na planilha não apaga; resposta editada na tela e igual à da planilha não conta como nova.
        val edited = F.patient(mapOf("01" to mapOf("pulseira" to "NÃO", "placa_identificacao" to "SIM")))
        val again = MonitoringWorkbookImport.reload(edited, F.patient(mapOf("01" to mapOf("placa_identificacao" to "SIM"))))
        assertEquals(edited, again.data); assertEquals(0, again.filled)
        // Resposta diferente segue a regra de "muda", mas não conta como preenchimento.
        val changed = MonitoringWorkbookImport.reload(edited, F.patient(mapOf("01" to mapOf("pulseira" to "SIM"))))
        assertEquals("SIM", changed.data.answers["01"]!!["pulseira"]); assertEquals(0, changed.filled)
    }
    @Test fun `nome abreviado da planilha encontra a unidade cadastrada`() {
        mapOf("UTI PED" to "UTI PEDIÁTRICA", "EME. PED" to "EMERGÊNCIA PEDIÁTRICA", "2B NEURO" to "2B NEUROCLINICA", "UTI NEURO" to "UTI NEUROLÓGICA",
            "2A GASTRO" to "2A - GASTRO", "2B CARDIO" to "2B - CARDIO", "uti geral 1" to "UTI GERAL 1").forEach { (source, expected) ->
            assertEquals(SectorNameMatcher.Match(id(expected), true), SectorNameMatcher.match(source, sectors, emptyMap()), source)
        }
    }
    @Test fun `palavra desconhecida vira so sugestao e nome confirmado antes vale`() {
        assertEquals(SectorNameMatcher.Match(id("2A - GASTRO"), false), SectorNameMatcher.match("ENFERMARIA GASTRO", sectors, emptyMap()))
        assertEquals(SectorNameMatcher.Match(id("2A - GASTRO"), true), SectorNameMatcher.match("Enfermaria Gastro", sectors, mapOf("ENFERMARIA GASTRO" to id("2A - GASTRO"))))
        assertEquals(SectorNameMatcher.Match(null, false), SectorNameMatcher.match("UTI", sectors, emptyMap()))
    }
    @Test fun `respostas da planilha viram as aceitas e o resto fica em branco`() {
        val fields = F.fieldsWithPlaca()
        fun q(meta: String, key: String) = fields.metas.getValue(meta).single { it.key == key }
        assertEquals("NÃO", MonitoringWorkbookImport.normalize("nao", q("01", "pulseira")))
        assertEquals("NÃO SE APLICA", MonitoringWorkbookImport.normalize("N/A", q("01", "pulseira")))
        assertNull(MonitoringWorkbookImport.normalize("NÃO SE APLICA", q("06", "orientacao")), "pergunta SIM/NÃO não aceita N/A")
        assertEquals("PONTUAÇÃO 3 OU 4", MonitoringWorkbookImport.normalize("PONTUAÇÃO 3 ou 4", q("06", "mews_adm")))
        assertNull(MonitoringWorkbookImport.normalize("#ERRO", q("01", "pulseira")))
        assertEquals("TEC. EM ENFERMAGEM", MonitoringWorkbookImport.option("TEC. EM ENFERMAGEN", MonitoringMetas.professionals))
    }
}
