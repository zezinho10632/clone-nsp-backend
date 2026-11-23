package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.monitoring.MonitoringFixtures as F
import com.nsp.dashboard.monitoring.adapter.spreadsheet.PoiMonitoringWorkbookReader
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import kotlin.test.*

/** Títulos da planilha de outubro da 3A; conteúdo inteiramente fictício. */
class Monitoring3AWorkbookTest {
    private val fields = F.fieldsWithNeonatal()
    private fun row(n: Int, vararg text: String) = ImportRow(n, text.map(::ImportCell))
    private fun sheets() = listOf(
        ImportSheet("META 01", listOf(
            row(1, "UNIDADE", "REGISTRO", "GENITORA (para 3 A E 3 B) / RN (PACIENTE DA UCINCA)",
                "Parturiente , Puérpera e/ou RN (paciente) com pulseira em punho e tornozelo.",
                "A pulseira está correta.", "Pulseira de risco  queda (genitora). ", "Pulseira de risco  alergia. ",
                "Placa de identificação está preenchida corretamente?", "PAPEL / PERMANENTE ", "RESPONSÁVEL"),
            row(2, "ENFERMARIA 3A", "990001", "Ágata de Cedro Fictícia", "SIM", "NÃO", "SIM", "NÃO", "SIM", "PERMANENTE", "Colaboradora Fictícia"),
            row(3, "ENFERMARIA 3A", "#ERRO", "", "SIM"),
        )),
        ImportSheet("META 02", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", "VACINAS"), row(2, "ENFERMARIA 3A", "990001", "A.C.F.", "SIM"),
        )),
        ImportSheet("META 06", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", "ESCALA ADMISSÃO MEOWS", "ESCALA DIARIA MEOWS", "Recebeu o folder de orientação de queda?"),
            row(2, "ENFERMARIA 3A", "990001", "A.C.F.", "PONTUAÇÃO 3 OU 4", "SIM", "NÃO SE APLICA"),
            row(3, "ENFERMARIA 3A", "990002", "Pessoa Fictícia Beta", "OPÇÃO INVÁLIDA", "NÃO", "N/A"),
        )),
        ImportSheet("AVALIAÇÃO DE CUIDADOS ESPECIFIC", listOf(
            row(1, "UNIDADE", "REGISTRO", "NOME", "PRESENÇA DE LESÃO EM MAMAS", "MAMAS TURGIDAS", "RN EM USO DE FOTOTERAPIA",
                "FERIDA OPERATÓRIA (MÃE ACOMPANHANTE)", "ORIENTAÇÃO DO SERVIÇO SOCIAL / DIREITOS DOS USUARIOS",
                "ORIENTAÇÕES DE PREPARO PARA ALTA HOSPITALAR", "TOTAL SETOR MONITORADOS", "RESUMO FICTÍCIO"),
            row(2, "", "990001", "A.C.F.", "SIM", "NÃO", "SIM", "NÃO", "SIM", "SIM", "99", "99"),
        )),
    )
    private fun read(sheets: List<ImportSheet>, month: String = "2026-10", sector: String = "3A") =
        MonitoringWorkbookImport.read(sheets, fields, profileCompetence = month, profileOf = legacyProfileOf { sector })

    @Test fun `xlsx mapeia por titulo sem deslocamento LGPD e erros nao bloqueiam demais linhas`() {
        // Inclui o adaptador POI para conferir que as posições das células são preservadas.
        val bytes = XSSFWorkbook().use { book ->
            sheets().forEach { source ->
                val sheet = book.createSheet(source.name.take(31))
                source.rows.forEach { sourceRow ->
                    val row = sheet.createRow(sourceRow.number - 1)
                    sourceRow.cells.forEachIndexed { index, cell -> cell?.let { row.createCell(index).setCellValue(it.text) } }
                }
            }
            ByteArrayOutputStream().also { book.write(it) }.toByteArray()
        }
        val result = read(PoiMonitoringWorkbookReader().read(bytes))
        assertEquals(2, result.patients.size)
        val patient = result.patients.first()
        assertEquals("ACF", patient.name)
        assertEquals(mapOf("pulseira" to "SIM", "pulseira_correta" to "NÃO", "pulseira_queda" to "SIM", "pulseira_alergia" to "NÃO",
            "placa_identificacao" to "SIM", "tipo" to "PERMANENTE"), patient.answers["01"])
        assertEquals(mapOf("vacinas" to "SIM"), patient.answers["02"])
        assertEquals(mapOf("mews_adm" to "PONTUAÇÃO 3 OU 4", "mews_dia" to "SIM"), patient.answers["06"])
        assertEquals(mapOf("lesao_mamas" to "SIM", "mamas_turgidas" to "NÃO", "fototerapia" to "SIM", "ferida_operatoria" to "NÃO"), patient.answers["71"])
        assertEquals(4, result.issues.size, result.issues.toString())
        assertTrue(result.issues.none { it.blocking })
        assertEquals(1, result.issues.count { it.message == "Linha sem número de registro do paciente; não entrou" })
        assertEquals(1, result.issues.count { it.message.contains("OPÇÃO INVÁLIDA") })
        assertEquals(1, result.issues.count { it.row == 0 && it.sheet == "META 06" && it.message == "2 respostas NÃO SE APLICA em perguntas só SIM/NÃO ficaram em branco" })
        val unknown = result.issues.single { it.message.startsWith("Colunas não reconhecidas") }
        assertEquals("Colunas não reconhecidas: ORIENTAÇÃO DO SERVIÇO SOCIAL / DIREITOS DOS USUARIOS, ORIENTAÇÕES DE PREPARO PARA ALTA HOSPITALAR", unknown.message)
        val old = F.patient(mapOf("06" to mapOf("folder" to "SIM")))
        assertEquals("SIM", MonitoringWorkbookImport.reload(old, old.copy(answers = patient.answers)).data.answers["06"]?.get("folder"))
    }

    @Test fun `MEOWS admissao conserva todas as opcoes configuradas`() {
        val question = fields.forSector("3A", "2026-10").metas.getValue("06").single { it.key == "mews_adm" }
        for (option in question.options) {
            val sheet = ImportSheet("META 06", listOf(row(1, "UNIDADE", "REGISTRO", "ESCALA ADMISSÃO MEOWS"), row(2, "ENFERMARIA 3A", "990003", option)))
            val result = read(listOf(sheet))
            assertEquals(option, result.patients.single().answers["06"]?.get("mews_adm"))
            assertTrue(result.issues.isEmpty())
        }
    }

    @Test fun `cadastro e competencia prevalecem sobre texto neonatal da planilha`() {
        for ((sector, month) in listOf("3A" to "2026-09", "3B" to "2026-10", "UNIDADE FICTÍCIA" to "2026-10")) {
            val result = read(sheets(), month, sector)
            assertTrue(result.patients.all { it.answers["71"] == null && it.answers["02"].orEmpty().isEmpty() && it.answers["06"].orEmpty().isEmpty() })
            assertTrue(result.issues.any { it.message.startsWith("Meta 7.1 é só") })
        }
    }

    @Test fun `sem pergunta de ferida operatoria configurada coluna continua desconhecida`() {
        val configured = fields.copy(neonatal = fields.neonatal + ("71" to fields.neonatal.getValue("71").filter { it.key != "ferida_operatoria" }))
        val result = MonitoringWorkbookImport.read(sheets(), configured, profileCompetence = "2026-10", profileOf = legacyProfileOf { "3A" })
        assertNull(result.patients.first().answers["71"]?.get("ferida_operatoria"))
        assertTrue(result.issues.single { it.message.startsWith("Colunas não reconhecidas") }.message.contains("FERIDA OPERATÓRIA"))
    }
}
