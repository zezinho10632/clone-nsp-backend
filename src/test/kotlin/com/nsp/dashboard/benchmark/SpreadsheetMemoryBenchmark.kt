package com.nsp.dashboard.benchmark

import com.nsp.dashboard.monitoring.adapter.spreadsheet.PoiMonitoringWorkbookReader
import com.nsp.dashboard.surgery.adapter.spreadsheet.PoiSurgeryWorkbookReader
import org.apache.poi.xssf.streaming.SXSSFWorkbook
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.lang.management.ManagementFactory
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.test.assertEquals

/** Dados exclusivamente fictícios. Não participa de `test`; execute spreadsheetMemoryBenchmark. */
@Tag("memory-benchmark")
class SpreadsheetMemoryBenchmark {
    @Test fun measure() {
        for (kind in listOf("monitoring", "forms", "annual")) {
            val bytes = fixture(kind)
            fun read(): Int = if (kind == "monitoring") PoiMonitoringWorkbookReader().read(bytes).sumOf { sheet ->
                sheet.rows.count { row -> row.number > 1 && row.cells.any { !it?.text.isNullOrEmpty() } }
            } else PoiSurgeryWorkbookReader().read(bytes,"ficticia.xlsx").rows.size
            read() // Aquecimento de classes/JIT fora da medição.
            repeat(3) { iteration ->
                System.gc(); Thread.sleep(150)
                val memory = ManagementFactory.getMemoryMXBean()
                val baseline = memory.heapMemoryUsage.used
                val peak = AtomicLong(baseline)
                val running = AtomicBoolean(true)
                val sampler = thread(isDaemon = true) {
                    while (running.get()) { peak.accumulateAndGet(memory.heapMemoryUsage.used, ::maxOf); Thread.sleep(2) }
                }
                val allocation = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
                val id = Thread.currentThread().threadId()
                val allocated = allocation.getThreadAllocatedBytes(id)
                val start = System.nanoTime()
                val rows = try { read() } finally { running.set(false); sampler.join() }
                val elapsed = (System.nanoTime() - start) / 1e6
                val allocatedMb = (allocation.getThreadAllocatedBytes(id) - allocated) / 1048576.0
                assertEquals(if (kind == "monitoring") 600 else if (kind == "annual") 1200 else 100, rows)
                println("MEMORY $kind run=${iteration+1} rows=$rows baselineMiB=${baseline/1048576.0} peakMiB=${peak.get()/1048576.0} deltaMiB=${(peak.get()-baseline)/1048576.0} allocatedMiB=$allocatedMb ms=$elapsed")
            }
        }
    }

    private val annualHeaders: List<String?> = listOf("ADMISSÃO","Data da coleta","REGISTRO","UNIDADE","SETOR","DATA DO PROCEDIMENTO","INICIAIS DO PACIENTE","NOME DO PACIENTE",
        "PACIENTE IGNORADO","TERMO DE CONSENTIMENTO DA CIRURGIA","TERMO DE CONSENTIMENTO DA ANESTESIA","SÍTIO CIRÚRGICO","PROCEDIMENTO","DEMARCAÇÃO DA LATERALIDADE",
        "ALERGIA / REAÇÃO CONHECIDA","ACESSO VENOSO PÉRVIO","MATERIAIS E EQUIPAMENTOS NECESSÁRIOS PARA CIRURGIA ESTÃO DISPONÍVEIS, TESTADOS E FUNCIONANTES",
        "DISPONÍVEL EM SALA OPERATÓRIA OPME","NECESSIDADE DE ANTIBIÓTICO PROFILÁTICO","FUNCIONAMENTO ADEQUADO DO EQUIPAMENTO ANESTÉSICO","MONITORIZAÇÃO DO PACIENTE",
        "MEDICAÇÕES ANESTÉSICAS EM SALA","PACIENTE POSSUI VIA AÉREA DIFICIL","SE SIM, EQUIPAMENTO PARA VIA AÉREA DIFÍCIL DISPONÍVEL",
        "RISCO DE PERDA SANGUÍNEA (>500ML EM ADULTO OU >7ML/KG EM CRIANÇA ATE 8 ANOS)","RESERVA DE SANGUE","RESERVA DE UTI","LEITO CONFIRMADO",
        "PROFILAXIA DE TEV INTRAOPERATÓRIA","RISCO DE HIPOTEMIA","AQUECEDOR DISPONÍVEL",null,
        "NOME E FUNÇÃO DA EQUIPE CIRÚRGICA QUE ATUARÁ NO PROCEDIMENTO","SÍTIO CIRÚRGICO","PROCEDIMENTO","ANTIBIÓTICO PROFILÁTICO ATÉ 60MIN ANTES DA INCISÃO (DEGERMAÇÃO)",
        "A ESTERILIZAÇÃO DOS INTRUMENTAIS ESTÁ ADEQUADA(EMBALAGEM INTEGRA, DATA DE VALIDADE E INTEGRADOR QUÍMICO)","CONTAGEM DE COMPRESSAS","CONTAGEM DE INSTRUMENTAIS",
        "CONTAGEM PERFURO",null,"PROCEDIMENTO CIRÚRGICO REALIZADO","CONTAGEM DE COMPRESSAS ESTÃO CORRETAS","CONTAGEM DE INSTRUMENTAIS ESTÃO CORRETAS",
        "CONTAGEM DE PERFURO ESTÃO CORRETAS","HOUVE AMOSTRA PARA BIÓPSIA","ESTÁ DEVIDAMENTE IDENTIFICADA","HOUVE ALGUM PROBLEMA COM EQUIPAMENTOS QUE DEVE SER RESOLVIDO",
        "HOUVE ALGUMA INTERCORRENCIA COM O PACIENTE","CUIDADOS IMPORTANTES PARA A RECUPERAÇÃO CIRÚRGICA","CUIDADOS IMPORTANTES PARA A RECUPERAÇÃO ANESTÉSICA",
        "ASSINATURA DO CONDUTOR DA LISTA","ANESTESISTA","CIRURGIÃO","ENFERMEIRA",null)

    private val formsHeaders = listOf("Carimbo de data/hora","NOME COMPLETO DO PACIENTE","REGISTRO","DATA DE NASCIMENTO","DATA DO PROCEDIMENTO","UNIDADE CIRURGICA",
        "1. Sua identidade, local da cirurgia e procedimento a ser realizado   ","2. Termo de consentimento cirúrgico no prontuário  ",
        "2.1 Termo de consentimento anestésico no prontuário ","3. Sítio e/ou lateralidade demarcada ","SE SIM, QUAL?","4. Alergia/reação conhecida ",
        "5. Materiais e equipamentos necessários para cirurgia estão testados, disponíveis e funcionantes ","6. Necessidade de antibiótico profilático ",
        "7. Monitorização do paciente ","8. Risco perda sanguínea > 500ml em adultos ou >7ml/Kg em crianças até 8 anos) ","9. Reserva de sangue ",
        "10. Reserva de UTI ","11. Profilaxia de TEV intraoperatória ","12. Risco de hipotermia ","12.1 Aquecedor disponível ",
        "13. Equipe completa identificada confirma sítio cirúrgico e procedimento","14. Antibiótico profilático até 60 min antes da incisão (degermação) ",
        "15. Esterilização adequada dos instrumentais ","15. Esterilização adequada dos instrumentais  2","16. Contagem de compressas ",
        "17. Contagem de instrumentais ","18. Contagem de perfuros (agulhas e lâminas) ","19. Procedimento cirúrgico proposto foi realizado  ",
        "20. Contagem de compressas ","21. Contagem de instrumentais ","22. Contagem dos perfuros ","23. Houve amostra para biópsia ",
        "24. Houve algum problema com equipamentos ","25. Houve alguma intercorrência com o paciente ","26. Preocupações ou orientações pós-operatórias ",
        "ASSINATURA 1","ASSINATURA 2","ASSINATURA 3","ASSINATURA 4","RESPONSÁVEL PELA COLETA","DATA DA COLETA","CIRURGIA DE EMERGÊNCIA","UNIDADE HOSPITALAR",
        "DATA COLETA","DATA DA INTERNAÇÃO","MES DA COLETA","REGISTRO 2","DATA DO PROCEDIMENTO 2","CIRURGIA DE EMERGÊNCIA 2")

    private fun fixture(kind: String): ByteArray {
        val path = Files.createTempFile("nsp-ficticia-", ".xlsx")
        try {
            SXSSFWorkbook(20).use { book ->
                val style = book.createCellStyle().also { it.dataFormat = book.createDataFormat().getFormat("@") }
                val names = when(kind) {
                    "monitoring" -> listOf("META 01","META 02","META 03","META 05","META 06","META 07")
                    "annual" -> listOf("JAN","FEV","MAR","ABR","MAI","JUN","JUL","AGO","SET","OUT","NOV","DEZ").map { "$it 2026" }
                    else -> listOf("Respostas ao formulário 1")
                }
                names.forEachIndexed { month, name ->
                    val sheet = book.createSheet(name)
                    val headers = when(kind) {
                        "monitoring" -> listOf("UNIDADE","REGISTRO","NOME") + (3..59).map { "Pergunta fictícia $it" }
                        "annual" -> annualHeaders
                        else -> formsHeaders
                    }
                    val headerIndex = if (kind == "annual") 1 else 0
                    if (headerIndex == 1) sheet.createRow(0).createCell(0).setCellValue("Momento fictício")
                    val header = sheet.createRow(headerIndex)
                    headers.forEachIndexed { c, text -> if (text != null) header.createCell(c).setCellValue(text) }
                    for (r in 1..1000) {
                        val row = sheet.createRow(headerIndex+r)
                        for (c in 0 until 60) {
                            val cell = row.createCell(c); cell.cellStyle = style
                            if (r <= 100) {
                                val date = "2026-%02d-10".format(month+1)
                                val values = when(kind) {
                                    "monitoring" -> listOf("1A", "$r", "Pessoa Fictícia")
                                    "annual" -> listOf(date,date,"$r","1A","CC",date,"PF","Pessoa Fictícia") + annualHeaders.drop(8).map { if (it == null) "" else "SIM" }
                                    else -> MutableList(50) { "" }.also { values ->
                                        values[0] = "10/01/2026 10:00:$r"; values[1] = "Pessoa Fictícia"
                                        values[2] = "$r"; values[4] = date; values[5] = "CC"
                                        for (i in 6..35) values[i] = "SIM"
                                        values[10] = "Esquerdo"; values[24] = ""
                                        values[36] = "CONDUTOR"; values[41] = date; values[43] = "1A"
                                    }
                                }
                                if (c < values.size) cell.setCellValue(values[c])
                                else if (kind == "monitoring") cell.setCellValue("SIM")
                            }
                            // Resumo à direita, como nos arquivos de uso; não exige abandonar a compactação.
                            if (r == 1 && c == 59) cell.cellFormula = "COUNTA(B2:B101)"
                        }
                    }
                }
                Files.newOutputStream(path).use(book::write)
            }
            return Files.readAllBytes(path)
        } finally { Files.deleteIfExists(path) }
    }
}
