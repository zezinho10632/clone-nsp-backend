package com.nsp.dashboard.surgery.adapter.spreadsheet

import com.nsp.dashboard.shared.domain.PatientInitials
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.*
import org.apache.poi.ss.usermodel.*
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * Planilha anual do hospital ("CHECK LIST - CIRURGIA SEGURA AAAA JAN A DEZ"): uma aba "MMM AAAA" por mês, linha 1 = momentos,
 * linha 2 = cabeçalho, dados a partir da linha 3. Cada coluna é um item do catálogo, lido pela POSIÇÃO dentro do bloco
 * (blocos separados por coluna sem cabeçalho) e conferido pelo texto, porque há nomes repetidos (SÍTIO CIRÚRGICO, PROCEDIMENTO…).
 */
internal class PoiSurgeryAnnualSheetReader {
    fun read(book: Workbook, fileName: String, choices: ImportColumnChoices = ImportColumnChoices()): SurgeryWorkbook {
        // Ensinar coluna não vale aqui: as colunas são lidas pela POSIÇÃO no bloco e há títulos repetidos (SÍTIO CIRÚRGICO, PROCEDIMENTO…),
        // então um apelido por título poderia cair no momento errado. As colunas desconhecidas só são listadas (V36).
        if (choices.explicit.isNotEmpty()) throw ValidationException("columns","Ensinar coluna vale só para a planilha do Google Forms; a planilha anual é lida pela posição das colunas")
        val formatter = DataFormatter(java.util.Locale.ROOT)
        val issues = mutableListOf<SurgeryImportIssue>()
        val unknown = linkedMapOf<Pair<String,String>,Pair<String,ImportColumnSample>>()
        val rows = mutableListOf<SurgeryChecklist>()
        var tabs = 0
        for (sheet in book.sheetIterator().asSequence()) {
            val tab = sheet.sheetName.trim().uppercase()
            val competence = competenceOf(tab)
            if (competence == null) { issues += SurgeryImportIssue(0,"Aba \"${sheet.sheetName}\" ignorada: o nome não é mês e ano (ex.: SET 2026)"); continue }
            fun value(row: Row, i: Int): String = if (i < 0) "" else row.getCell(i)?.let { formatter.formatCellValue(it).trim() }.orEmpty()
            val header = sheet.getRow(1)
            if (header == null || (0 until header.lastCellNum.toInt()).all { value(header,it).isEmpty() }) {
                issues += SurgeryImportIssue(0,"$tab: aba sem cabeçalho na linha 2; ignorada"); continue
            }
            val headers = (0 until header.lastCellNum.toInt()).map { surgeryNorm(value(header,it)) }
            fun index(name: String) = headers.indexOf(name)
            for (required in listOf("REGISTRO","DATA DO PROCEDIMENTO","SETOR","NOME DO PACIENTE"))
                if (index(required) < 0) throw ValidationException("file","$tab: cabeçalho obrigatório ausente na linha 2: $required")
            tabs++
            // Blocos de itens: depois do nome do paciente, separados por colunas sem cabeçalho.
            val blocks = mutableListOf<MutableList<Int>>()
            var current: MutableList<Int>? = null
            for (i in index("NOME DO PACIENTE") + 1 until headers.size) {
                if (headers[i].isEmpty()) current = null
                else { if (current == null) { current = mutableListOf(); blocks += current }; current += i }
            }
            val keyOf = mutableMapOf<Int,String>()
            val strange = mutableListOf<Int>()
            blocks.forEachIndexed { b,columns -> columns.forEachIndexed { p,i ->
                val spec = LAYOUT.getOrNull(b)?.getOrNull(p)
                if (spec != null && spec.second in headers[i]) keyOf[i] = spec.first
                else { strange += i; issues += SurgeryImportIssue(2,"$tab: coluna ${columnLetter(i)} não é de nenhuma pergunta do checklist e fica de fora da carga.") }
            } }
            for (i in strange) {
                val title = value(header,i)
                val (_,sample) = unknown.getOrPut(columnLetter(i) to ImportColumnKey.of(title)) { title to ImportColumnSample() }
                for (r in 2..sheet.lastRowNum) sheet.getRow(r)?.let { sample.add(value(it,i)) }
            }
            val occurrences = mutableMapOf<String,Int>()
            for (r in 2..sheet.lastRowNum) {
                val row = sheet.getRow(r) ?: continue
                fun get(name: String) = value(row,index(name))
                if (get("REGISTRO").isEmpty() && get("DATA DO PROCEDIMENTO").isEmpty()) continue
                val invalid = linkedMapOf<String,String>()
                fun date(name: String): String? {
                    val i = index(name); if (i < 0 || value(row,i).isEmpty()) return null
                    val cell = row.getCell(i)
                    if (cell.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) return cell.localDateTimeCellValue.toLocalDate().toString()
                    val raw = value(row,i)
                    for (format in listOf("uuuu-MM-dd","d/M/uuuu")) {
                        val parsed = runCatching { LocalDate.parse(raw,DateTimeFormatter.ofPattern(format).withResolverStyle(ResolverStyle.STRICT)) }.getOrNull()
                        if (parsed != null) return parsed.toString()
                    }
                    invalid[name] = "Data digitada errada na planilha"
                    issues += SurgeryImportIssue(r+1,"$tab: data digitada errada na planilha (${name.lowercase()})")
                    return null
                }
                val sectorCode = when (surgeryNorm(get("SETOR"))) { "CENTRO CIRURGICO","CC" -> "CC"; "HOSPITAL DO HOMEM","HH" -> "HH"; else -> null }
                if (sectorCode == null) { issues += SurgeryImportIssue(r+1,"$tab: setor não reconhecido; linha não carregada"); continue }
                val procedure = date("DATA DO PROCEDIMENTO")
                val record = get("REGISTRO").replace(Regex("[^0-9]"),"").take(12)
                if (procedure != null && procedure.take(7) != competence)
                    issues += SurgeryImportIssue(r+1,"$tab: data do procedimento fora do mês da aba; mantida na aba")
                val unit = get("UNIDADE").let { raw -> SurgeryCatalog.units.firstOrNull { surgeryNorm(it) == surgeryNorm(raw) } ?: raw.uppercase().take(40) }.ifEmpty { null }
                val answers = linkedMapOf<String,String>()
                keyOf.forEach { (i,key) ->
                    val v = value(row,i)
                    if (v.isEmpty()) return@forEach
                    when (surgeryNorm(v)) {
                        "SIM" -> answers[key] = "SIM"
                        "NAO" -> answers[key] = "NÃO"
                        // "NÃO SE APLCIA" é erro de digitação recorrente da planilha.
                        "NAO SE APLICA","NAO SE APLCIA","NA" -> answers[key] = "NÃO SE APLICA"
                        else -> issues += SurgeryImportIssue(r+1,"$tab: resposta não reconhecida na coluna ${columnLetter(i)}. Ficou em branco; se precisar, corrija na planilha e carregue de novo.")
                    }
                }
                val key = "$sectorCode|$record|${procedure.orEmpty()}|$tab"
                val occurrence = occurrences.getOrDefault(key,0) + 1
                occurrences[key] = occurrence
                // A primeira ocorrência conserva o id já gravado; até linhas idênticas são cirurgias distintas.
                val identity = if (occurrence == 1) key else "$key|$occurrence"
                val hash = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
                    .joinToString("") { "%02x".format(it) }.take(38)
                rows += SurgeryChecklist("A$hash",competence,"planilha",sectorCode,unit,procedure,date("ADMISSAO"),date("DATA DA COLETA"),
                    initialsOf(get("INICIAIS DO PACIENTE"),get("NOME DO PACIENTE")),record.ifEmpty { null },answers,
                    invalidDates = invalid.ifEmpty { null },sheet = "$fileName ($tab)".take(255),row = r+1)
            }
        }
        if (tabs == 0) throw ValidationException("file","Aba Respostas ao formulário 1 ou abas de mês (ex.: SET 2026) não encontradas")
        return SurgeryWorkbook(rows,issues,ImportColumnsReading(false,unknown.map { (k,v) -> v.second.result(k.first,v.first,k.second) }))
    }

    /**
     * Só iniciais (LGPD). A coluna vale como está apenas se cada parte tiver 1 letra ("A.M.S.M.", "C M S") ou se for uma
     * palavra única de até 4 letras sem ponto ("AMSM"). Qualquer outro caso (nome inteiro, vazia) passa por PatientInitials.
     */
    private fun initialsOf(initials: String, name: String): String? {
        val typed = Normalizer.normalize(initials,Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"").trim()
        val abbreviated = Regex("[A-Za-z](?:[.\\s]+[A-Za-z])*\\.?").matches(typed) || Regex("[A-Za-z]{1,4}").matches(typed)
        val result = if (abbreviated) typed.filter { it.isLetter() }.uppercase()
            else PatientInitials.of(initials.ifBlank { name })
        return result.take(12).ifEmpty { null }
    }

    private fun competenceOf(tab: String): String? {
        val match = Regex("^([A-Z]{3})\\s+(\\d{4})$").find(surgeryNorm(tab)) ?: return null
        val month = MONTHS.indexOf(match.groupValues[1]).takeIf { it >= 0 } ?: return null
        return "%s-%02d".format(match.groupValues[2],month+1)
    }

    internal companion object {
        val MONTHS = listOf("JAN","FEV","MAR","ABR","MAI","JUN","JUL","AGO","SET","OUT","NOV","DEZ")
        /** Item do catálogo e trecho do cabeçalho (sem acento), na ordem de cada bloco. O item `nome` não tem coluna nesta planilha. */
        val LAYOUT: List<List<Pair<String,String>>> = listOf(
            listOf("ignorado" to "PACIENTE IGNORADO","termo_cir" to "CONSENTIMENTO DA CIRURGIA","termo_anest" to "CONSENTIMENTO DA ANESTESIA",
                "sitio" to "SITIO CIRURGICO","procedimento" to "PROCEDIMENTO","lateralidade" to "LATERALIDADE","alergia" to "ALERGIA","acesso" to "ACESSO VENOSO",
                "materiais" to "MATERIAIS E EQUIPAMENTOS","opme" to "OPME","atb_necessidade" to "NECESSIDADE DE ANTIBIOTICO","equip_anest" to "EQUIPAMENTO ANESTESICO",
                "monitorizacao" to "MONITORIZACAO","medicacoes" to "MEDICACOES ANESTESICAS","vad" to "POSSUI VIA AEREA","vad_equip" to "EQUIPAMENTO PARA VIA AEREA",
                "perda_sangue" to "PERDA SANGUINEA","reserva_sangue" to "RESERVA DE SANGUE","reserva_uti" to "RESERVA DE UTI","leito" to "LEITO CONFIRMADO",
                "tev" to "TEV","hipotermia" to "HIPOTE","aquecedor" to "AQUECEDOR"),
            listOf("equipe" to "EQUIPE CIRURGICA","to_sitio" to "SITIO CIRURGICO","to_procedimento" to "PROCEDIMENTO","atb_60" to "ANTIBIOTICO PROFILATICO",
                "esterilizacao" to "ESTERILIZACAO","cont_compressas" to "CONTAGEM DE COMPRESSAS","cont_instrumentais" to "CONTAGEM DE INSTRUMENTAIS","cont_perfuro" to "CONTAGEM PERFURO"),
            listOf("proc_realizado" to "PROCEDIMENTO CIRURGICO REALIZADO","so_compressas" to "COMPRESSAS","so_instrumentais" to "INSTRUMENTAIS","so_perfuro" to "PERFURO",
                "biopsia" to "AMOSTRA PARA BIOPSIA","biopsia_id" to "IDENTIFICADA","problema_equip" to "PROBLEMA COM EQUIPAMENTOS","intercorrencia" to "INTERCORRENCIA",
                "cuidados_cir" to "RECUPERACAO CIRURGICA","cuidados_anest" to "RECUPERACAO ANESTESICA",
                // As 4 assinaturas (SIM/NÃO de assinatura presente) vêm coladas ao Sign out, sem coluna separadora.
                "ass_condutor" to "CONDUTOR","ass_anestesista" to "ANESTESISTA","ass_cirurgiao" to "CIRURGIAO","ass_enfermeira" to "ENFERMEIRA"))
    }
}

internal fun surgeryNorm(s: String) = Normalizer.normalize(s,Normalizer.Form.NFD).replace(Regex("\\p{M}"),"").uppercase().trim().replace(Regex("\\s+")," ")
