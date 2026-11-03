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
        val result = MonitoringWorkbookImport.read(listOf(sheet("META 01", "Ágata de Çedro Élios"), sheet("META 02", "A.C.E.")), F.fields())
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
            val result = MonitoringWorkbookImport.read(listOf(sheet), F.fields())
            assertEquals(expected, result.patients.single().name, raw)
        }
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
        val fields = F.fields()
        fun q(meta: String, key: String) = fields.metas.getValue(meta).single { it.key == key }
        assertEquals("NÃO", MonitoringWorkbookImport.normalize("nao", q("01", "pulseira")))
        assertEquals("NÃO SE APLICA", MonitoringWorkbookImport.normalize("N/A", q("01", "pulseira")))
        assertNull(MonitoringWorkbookImport.normalize("NÃO SE APLICA", q("06", "orientacao")), "pergunta SIM/NÃO não aceita N/A")
        assertEquals("PONTUAÇÃO 3 OU 4", MonitoringWorkbookImport.normalize("PONTUAÇÃO 3 ou 4", q("06", "mews_adm")))
        assertNull(MonitoringWorkbookImport.normalize("#ERRO", q("01", "pulseira")))
        assertEquals("TEC. EM ENFERMAGEM", MonitoringWorkbookImport.option("TEC. EM ENFERMAGEN", MonitoringMetas.professionals))
    }
}
