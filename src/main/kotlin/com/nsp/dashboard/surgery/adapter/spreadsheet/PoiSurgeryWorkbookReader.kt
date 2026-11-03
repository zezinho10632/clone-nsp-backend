package com.nsp.dashboard.surgery.adapter.spreadsheet

import com.nsp.dashboard.shared.domain.PatientInitials
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.*
import org.apache.poi.ss.usermodel.*
import org.springframework.stereotype.Component
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Boundary translation only; unrecognised headers/answers are reported without exposing cell contents. */
@Component
class PoiSurgeryWorkbookReader: SurgeryWorkbookReaderPort {
    override fun read(bytes: ByteArray, fileName: String): SurgeryWorkbook = try {
        WorkbookFactory.create(ByteArrayInputStream(bytes)).use { book ->
            val sheet = book.getSheet("Respostas ao formulário 1") ?: throw ValidationException("file", "Aba Respostas ao formulário 1 não encontrada")
            val formatter = DataFormatter(java.util.Locale.ROOT)
            fun value(row: Row, i: Int): String = row.getCell(i)?.let { formatter.formatCellValue(it).trim() }.orEmpty()
            val header = sheet.getRow(0) ?: throw ValidationException("file", "Cabeçalho ausente")
            val headers = (0 until header.lastCellNum.toInt()).map { norm(value(header,it)) }
            fun index(name: String) = headers.indexOf(norm(name))
            for (required in listOf("Carimbo de data/hora", "NOME COMPLETO DO PACIENTE", "REGISTRO", "DATA DO PROCEDIMENTO"))
                if (index(required) < 0) throw ValidationException("file", "Cabeçalho obrigatório ausente: $required")
            val issues = mutableListOf<SurgeryImportIssue>()
            val questions = headers.map { question(it) }
            val known = setOf("CARIMBO DE DATA/HORA", "NOME COMPLETO DO PACIENTE", "REGISTRO", "DATA DE NASCIMENTO", "DATA DO PROCEDIMENTO", "UNIDADE CIRURGICA", "RESPONSAVEL PELA COLETA", "DATA DA COLETA", "UNIDADE HOSPITALAR", "DATA COLETA", "DATA DA INTERNACAO", "MES DA COLETA", "REGISTRO 2", "DATA DO PROCEDIMENTO 2")
            val rows = mutableListOf<SurgeryChecklist>()
            var firstSterilization = true
            headers.forEachIndexed { i,h ->
                if (questions[i].isEmpty() && h !in known && !h.startsWith("ASSINATURA"))
                    issues += SurgeryImportIssue(1,"Coluna ${i+1} sem pergunta correspondente no catálogo; não incorporada")
                if (questions[i].contains("esterilizacao")) {
                    if (!firstSterilization) issues += SurgeryImportIssue(1,"Coluna ${i+1}: segunda coluna da pergunta 15 (esterilização); só a primeira é usada")
                    firstSterilization = false
                }
            }
            for (r in 1..sheet.lastRowNum) {
                val row = sheet.getRow(r) ?: continue
                if (headers.indices.all { value(row,it).isEmpty() }) continue
                fun get(name: String) = index(name).takeIf { it >= 0 }?.let { value(row,it) }.orEmpty()
                val invalid = linkedMapOf<String,String>()
                fun date(name: String): String? {
                    val i = index(name); if (i < 0 || value(row,i).isEmpty()) return null
                    val cell = row.getCell(i)
                    if (cell.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) return cell.localDateTimeCellValue.toLocalDate().toString()
                    val raw = value(row,i)
                    for (format in listOf("uuuu-MM-dd", "d/M/uuuu")) {
                        val parsed = runCatching { LocalDate.parse(raw,DateTimeFormatter.ofPattern(format).withResolverStyle(ResolverStyle.STRICT)) }.getOrNull()
                        if (parsed != null) return parsed.toString()
                    }
                    invalid[name] = "Data digitada errada na planilha"
                    issues += SurgeryImportIssue(r+1,"Data digitada errada na planilha ($name)")
                    return null
                }
                val procedure = date("DATA DO PROCEDIMENTO 2") ?: date("DATA DO PROCEDIMENTO")
                val collection = date("DATA COLETA") ?: date("DATA DA COLETA")
                val competence = (collection ?: procedure)?.take(7)
                if (competence == null) { issues += SurgeryImportIssue(r+1,"Sem data válida para determinar a competência; linha não carregada"); continue }
                val stampCell = row.getCell(index("Carimbo de data/hora"))
                val stamp = if (stampCell?.cellType == CellType.NUMERIC) stampCell.numericCellValue.toString() else get("Carimbo de data/hora")
                val record = (get("REGISTRO 2").ifEmpty { get("REGISTRO") }).replace(Regex("[^0-9]"), "").take(12)
                if (stamp.isBlank() || record.isBlank()) { issues += SurgeryImportIssue(r+1,"Carimbo ou registro ausente; linha não carregada"); continue }
                val sector = when(norm(get("UNIDADE HOSPITALAR"))) { "HH", "HOSPITAL DO HOMEM" -> "HH"; "CC", "CENTRO CIRURGICO" -> "CC"; else -> null }
                if (sector == null) { issues += SurgeryImportIssue(r+1,"Unidade hospitalar não reconhecida; linha não carregada"); continue }
                val answers = linkedMapOf<String,String>()
                val staff = linkedMapOf<String,String>()
                headers.forEachIndexed { i,h ->
                    val v = value(row,i)
                    if (h.startsWith("ASSINATURA") || h == "RESPONSAVEL PELA COLETA") staff[h] = v
                    val keys = questions[i]
                    if (i > 0 && keys.contains("esterilizacao") && questions.indexOfFirst { it.contains("esterilizacao") } != i) return@forEachIndexed
                    if (keys.isNotEmpty() && v.isNotEmpty()) {
                        val a = when(norm(v)) { "SIM" -> "SIM"; "NAO" -> "NÃO"; "NAO SE APLICA", "NA" -> "NÃO SE APLICA"; else -> null }
                        if (a == null) issues += SurgeryImportIssue(r+1,"Resposta não reconhecida na coluna ${i+1}; não incorporada")
                        else keys.forEach { key -> if (key !in answers) answers[key] = a else if (answers[key] != a) issues += SurgeryImportIssue(r+1,"Respostas divergentes para $key; primeira coluna mantida") }
                    }
                }
                val hash = MessageDigest.getInstance("SHA-256").digest("$stamp|$record|${procedure.orEmpty()}".toByteArray()).joinToString("") { "%02x".format(it) }.take(38)
                rows += SurgeryChecklist("P$hash",competence,"planilha",sector,get("UNIDADE CIRURGICA").take(40),procedure,
                    date("DATA DA INTERNACAO"),collection,PatientInitials.of(get("NOME COMPLETO DO PACIENTE")).take(12),record,answers,
                    invalidDates = invalid.ifEmpty { null },sheet = fileName.take(255),row = r+1, collaborators = staff)
            }
            SurgeryWorkbook(rows,issues)
        }
    } catch (e: ValidationException) { throw e } catch (_: Exception) { throw ValidationException("file", "Não foi possível ler a planilha .xlsx") }

    private fun norm(s: String) = Normalizer.normalize(s,Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").uppercase().trim().replace(Regex("\\s+"), " ")
    /** Numbered Forms questions are resolved by meaning, never by Excel position (legacy catalog.column is a different workbook). */
    private fun question(h: String): List<String> {
        if (!Regex("^\\d+([.]\\d+)?[. )].*").matches(h)) return emptyList()
        val rules = listOf(
            "SUA IDENTIDADE" to listOf("nome","sitio","procedimento"), "IGNORADO" to listOf("ignorado"),
            "CONSENTIMENTO" to (if ("ANEST" in h) listOf("termo_anest") else listOf("termo_cir")),
            "LATERALIDADE" to listOf("lateralidade"), "ALERG" to listOf("alergia"), "ACESSO VENOSO" to listOf("acesso"),
            "MATERIAIS" to listOf("materiais"), "OPME" to listOf("opme"),
            "ANTIBIOTICO" to (if ("60" in h) listOf("atb_60") else listOf("atb_necessidade")),
            "EQUIPAMENTO ANEST" to listOf("equip_anest"), "MONITORIZ" to listOf("monitorizacao"), "MEDICACOES" to listOf("medicacoes"),
            "VIA AEREA" to (if ("EQUIP" in h) listOf("vad_equip") else listOf("vad")),
            "PERDA SANG" to listOf("perda_sangue"), "RESERVA DE SANGUE" to listOf("reserva_sangue"), "RESERVA DE UTI" to listOf("reserva_uti"),
            "LEITO" to listOf("leito"), "TEV" to listOf("tev"), "HIPOTERMIA" to listOf("hipotermia"), "AQUECEDOR" to listOf("aquecedor"),
            "NOME E FUNCAO" to listOf("equipe"), "ESTERILIZACAO" to listOf("esterilizacao"),
            "PREOCUPACOES OU ORIENTACOES" to listOf("cuidados_cir","cuidados_anest"),
            "BIOPSIA" to (if ("IDENTIFIC" in h) listOf("biopsia_id") else listOf("biopsia")),
            "INTERCORRENCIA" to listOf("intercorrencia"), "PROBLEMA COM EQUIP" to listOf("problema_equip"))
        return rules.firstOrNull { it.first in h }?.second ?: emptyList()
    }
}
