package com.nsp.dashboard.surgery.adapter.spreadsheet

import com.nsp.dashboard.shared.spreadsheet.*
import com.nsp.dashboard.shared.domain.PatientInitials
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.*
import org.apache.poi.ss.usermodel.*
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Boundary translation only; unrecognised signatures are reported with their original text. */
@Component
class PoiSurgeryWorkbookReader: SurgeryWorkbookReaderPort {
    override fun read(bytes: ByteArray, fileName: String, choices: ImportColumnChoices): SurgeryWorkbook = try {
        CompactWorkbook.read(bytes, allowLegacy = true) { book ->
            // Sem a aba do Forms, tenta a planilha anual do hospital (uma aba "MMM AAAA" por mês).
            val sheet = book.getSheet("Respostas ao formulário 1") ?: return@read PoiSurgeryAnnualSheetReader().read(book, fileName, choices)
            val formatter = DataFormatter(java.util.Locale.ROOT)
            fun value(row: Row, i: Int): String = row.getCell(i)?.let { formatter.formatCellValue(it).trim() }.orEmpty()
            val header = sheet.getRow(0) ?: throw ValidationException("file", "Cabeçalho ausente")
            val headers = (0 until header.lastCellNum.toInt()).map { norm(value(header,it)) }
            fun index(name: String) = headers.indexOf(norm(name))
            for (required in listOf("Carimbo de data/hora", "NOME COMPLETO DO PACIENTE", "REGISTRO", "DATA DO PROCEDIMENTO"))
                if (index(required) < 0) throw ValidationException("file", "Cabeçalho obrigatório ausente: $required")
            val issues = mutableListOf<SurgeryImportIssue>()
            val titles = (0 until header.lastCellNum.toInt()).map { value(header,it) }
            val numbers = headers.map { number(it) }
            // Ensinar coluna (V36): o apelido pelo título vem antes do reconhecimento pelo número; colunas fixas (registro, datas, assinaturas) não se ensinam.
            val teachable = headers.indices.filter { i -> headers[i].isNotEmpty() && headers[i] !in KNOWN && !headers[i].startsWith("ASSINATURA") }
                .map { TaughtColumns.Header(it,titles[it],ImportColumnKey.of(titles[it])) }.filter { it.key.isNotEmpty() }
            val recognized = numbers.withIndex().mapNotNull { (i,n) -> n?.let { SurgeryFormsQuestions.groups[it] }?.let { i to it.first() } }.toMap()
            val resolution = TaughtColumns.resolve(teachable,recognized,choices,SurgeryFormsQuestions::canonical,SurgeryFormsQuestions::label)
            resolution.warnings.forEach { issues += SurgeryImportIssue(1,it) }
            val targetOf = resolution.targets
            // A repeated number (the second "15.") duplicates the same question: it only fills in when the first column is blank.
            val duplicate = headers.indices.map { i -> targetOf[i] != null && targetOf.filterValues { it == targetOf[i] }.keys.min() != i }
            val questions = headers.indices.map { i -> targetOf[i]?.let(SurgeryFormsQuestions::keys).orEmpty() }
            val rows = mutableListOf<SurgeryChecklist>()
            val unknown = teachable.filter { it.index !in targetOf && it.index !in resolution.ignored }
            // Coluna desconhecida que a pessoa pode ensinar já aparece em `columns.unknown` (a tela pergunta "Qual pergunta é esta?"):
            // não repete como aviso. O aviso fica só para a que não dá para ensinar (título sem letra nem número).
            val asked = unknown.map { it.index }.toSet()
            headers.forEachIndexed { i,h ->
                if (duplicate[i]) issues += SurgeryImportIssue(1,"Coluna ${columnLetter(i)} repete a pergunta ${numbers[i] ?: SurgeryFormsQuestions.label(targetOf.getValue(i))}. O sistema usa a primeira e só olha esta quando a primeira está vazia. Não precisa fazer nada.")
                else if (questions[i].isEmpty() && i !in resolution.ignored && i !in asked && h !in KNOWN && !h.startsWith("ASSINATURA"))
                    issues += SurgeryImportIssue(1,"Coluna ${columnLetter(i)} não é de nenhuma pergunta do checklist e fica de fora da carga.")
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
                // Formulário novo (desde o fim de agosto/2026): DATA DO PROCEDIMENTO vem vazia e valem as colunas "… 2", DATA COLETA e MES DA COLETA.
                val newForm = index("DATA DO PROCEDIMENTO").let { it >= 0 && value(row,it).isEmpty() }
                val procedure = date("DATA DO PROCEDIMENTO") ?: if (newForm) date("DATA DO PROCEDIMENTO 2") else null
                val collected = if (newForm) date("DATA COLETA") else null
                val collection = date("DATA DA COLETA") ?: collected
                val stampCell = row.getCell(index("Carimbo de data/hora"))
                val stamp = if (stampCell?.cellType == CellType.NUMERIC) stampCell.numericCellValue.toString() else get("Carimbo de data/hora")
                val competence = if (!newForm) (collection ?: procedure)?.take(7) else {
                    val month = MONTHS[norm(get("MES DA COLETA"))]
                    val year = collected?.take(4)?.toInt()
                        ?: if (stampCell?.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(stampCell)) stampCell.localDateTimeCellValue.year
                        else Regex("\\d{4}").find(stamp)?.value?.toInt()
                    if (month != null && year != null) "%04d-%02d".format(year,month)
                    else collected?.take(7).also { if (it != null && get("MES DA COLETA").isNotEmpty()) issues += SurgeryImportIssue(r+1,"Mês da coleta não reconhecido; usada a data da coleta") }
                }
                if (competence == null) { issues += SurgeryImportIssue(r+1,"Sem data válida para determinar a competência; linha não carregada"); continue }
                val record = get("REGISTRO").ifEmpty { if (newForm) get("REGISTRO 2") else "" }.replace(Regex("[^0-9]"), "").take(12)
                if (stamp.isBlank() || (record.isBlank() && !newForm)) { issues += SurgeryImportIssue(r+1,"Carimbo ou registro ausente; linha não carregada"); continue }
                val sector = when(norm(get("UNIDADE CIRURGICA"))) { "HH", "HOSPITAL DO HOMEM" -> "HH"; "CC", "CENTRO CIRURGICO" -> "CC"; else -> null }
                if (sector == null) { issues += SurgeryImportIssue(r+1,"Unidade cirúrgica (setor) não reconhecida; linha não carregada"); continue }
                val unit = get("UNIDADE HOSPITALAR").let { raw -> SurgeryCatalog.units.firstOrNull { norm(it) == norm(raw) } ?: raw.uppercase().take(40) }.ifEmpty { null }
                val answers = linkedMapOf<String,String>()
                val staff = linkedMapOf<String,String>()
                // Pergunta do Forms pelo número; coluna ensinada para item sem número aparece pela letra.
                val unfilled = java.util.TreeMap<String, List<String>>(compareBy<String> { it.toDoubleOrNull() ?: Double.MAX_VALUE }.thenBy { it })
                headers.forEachIndexed { i,h ->
                    val v = value(row,i)
                    if (h.startsWith("ASSINATURA") || h == "RESPONSAVEL PELA COLETA") staff[h] = v
                    val keys = questions[i]
                    if (keys.isEmpty() || v.isEmpty()) return@forEachIndexed
                    if (duplicate[i] && keys.any { it in answers }) return@forEachIndexed
                    val a = when(norm(v)) {
                        "SIM" -> "SIM"; "NAO" -> "NÃO"; "NAO SE APLICA", "NA" -> "NÃO SE APLICA"
                        // Decisão do Douglas (03/11/2026): NEGA na pergunta 4 é "paciente sem alergia", gravado como a tela grava (NÃO).
                        "NEGA" -> if (keys == listOf("alergia")) "NÃO" else null
                        // Decisão do Douglas (03/11/2026): "não preenchido" conta como NÃO (falha de preenchimento); resolvido após a linha.
                        in UNFILLED -> { unfilled.getOrPut(SurgeryFormsQuestions.number(targetOf.getValue(i)) ?: "coluna ${columnLetter(i)}") { keys }; return@forEachIndexed }
                        else -> null
                    }
                    if (a == null) issues += SurgeryImportIssue(r+1,"Resposta não reconhecida na coluna ${columnLetter(i)}. Ficou em branco; se precisar, corrija na planilha e carregue de novo.")
                    else keys.forEach { key -> if (key !in answers) answers[key] = a else if (answers[key] != a) issues += SurgeryImportIssue(r+1,"Respostas divergentes para $key; primeira coluna mantida") }
                }
                // A second column of the same question (the duplicated "15.") may already have supplied a real answer.
                val defaulted = unfilled.filter { (_,keys) -> keys.any { it !in answers } }
                // Competência >= 2026-11: o texto "NÃO PREENCHIDO" fica como resposta própria; até 2026-10 continua gravado como NÃO (decisão de 03/11).
                val newRule = SurgeryRules.unfilledRule(competence)
                defaulted.values.forEach { keys -> keys.forEach { answers.putIfAbsent(it,if (newRule) SurgeryRules.UNFILLED else "NÃO") } }
                if (defaulted.isNotEmpty() && !newRule) issues += SurgeryImportIssue(r+1,"Pergunta ${defaulted.keys.joinToString(", ")} veio NÃO PREENCHIDO na planilha; gravada como NÃO")
                val signatures = (1..4).map { get("ASSINATURA $it") }.filter { it.isNotEmpty() }
                if (signatures.isNotEmpty()) {
                    val onlyUnfilled = newRule && signatures.all { norm(it) in UNFILLED }
                    SIGNATURES.values.toSet().forEach { answers[it] = if (onlyUnfilled) SurgeryRules.UNFILLED else "NÃO" }
                    signatures.forEach { raw ->
                        val key = SIGNATURES[norm(raw)]
                        if (key != null) answers[key] = "SIM"
                        else if (norm(raw) !in UNFILLED) issues += SurgeryImportIssue(r+1,"Assinatura não reconhecida: $raw")
                    }
                }
                if (newRule) {
                    // Célula vazia de pergunta do Forms não é gravada: o cálculo já a conta como Não preenchido (o que o Forms não traz fica fora). O aviso diz isso por linha.
                    val missing = java.util.TreeMap<String, Boolean>(compareBy<String> { it.toDoubleOrNull() ?: Double.MAX_VALUE }.thenBy { it })
                    headers.indices.filter { i -> questions[i].isNotEmpty() && !duplicate[i] }.forEach { i ->
                        val blank = questions[i].any { k -> BY_KEY[k]?.let { q -> q.kind == "conf" && q.applies(answers) && answers[k].let { it.isNullOrEmpty() || it == SurgeryRules.UNFILLED } } == true }
                        if (blank) {
                            missing[SurgeryFormsQuestions.number(targetOf.getValue(i)) ?: "coluna ${columnLetter(i)}"] = true
                            // Coluna ensinada: o cálculo só conhece as colunas do Forms, então a ausência fica marcada no próprio checklist.
                            questions[i].filter { it !in SurgeryFormsQuestions.keys && answers[it].isNullOrEmpty() && BY_KEY[it]?.let { q -> q.kind == "conf" && q.applies(answers) } == true }
                                .forEach { answers[it] = SurgeryRules.UNFILLED }
                        }
                    }
                    if (missing.isNotEmpty()) issues += SurgeryImportIssue(r+1,"Pergunta ${missing.keys.joinToString(", ")} veio sem resposta; contado como Não preenchido")
                }
                val hash = MessageDigest.getInstance("SHA-256").digest("$stamp|$record|${procedure.orEmpty()}".toByteArray()).joinToString("") { "%02x".format(it) }.take(38)
                rows += SurgeryChecklist("P$hash",competence,"planilha",sector,unit,procedure,
                    date("DATA DA INTERNACAO"),collection,PatientInitials.of(get("NOME COMPLETO DO PACIENTE")).take(12),record.ifEmpty { null },answers,
                    invalidDates = invalid.ifEmpty { null },sheet = fileName.take(255),row = r+1, collaborators = staff)
            }
            val samples = unknown.associate { it.index to ImportColumnSample(::extraAnswer) }
            for (r in 1..sheet.lastRowNum) { val row = sheet.getRow(r) ?: continue; samples.forEach { (i,sample) -> sample.add(value(row,i)) } }
            val assigned = targetOf.values.toSet()
            SurgeryWorkbook(rows,issues,ImportColumnsReading(true,
                unknown.map { samples.getValue(it.index).result(columnLetter(it.index),it.title,it.key) },resolution.taught,
                SurgeryFormsQuestions.targets.filter { it !in assigned }.map { t ->
                    PendingImportQuestion(t,SurgeryFormsQuestions.label(t),SurgeryFormsQuestions.number(t),
                        SurgeryCatalog.questions.first { it.key == t }.column,SurgeryFormsQuestions.number(t) != null) }))
        }
    } catch (e: ValidationException) { throw e } catch (_: Exception) { throw ValidationException("file", "Não foi possível ler a planilha .xlsx") }

    private fun norm(s: String) = surgeryNorm(s)
    /** NEGA (pergunta 4) também é resposta conhecida; pode aparecer como exemplo de coluna desconhecida. */
    private fun extraAnswer(key: String) = if (key == "NEGA") "NEGA" else null
    /** "2.1 Termo…" -> "2.1"; "15. Esterilização…  2" -> "15"; headers that are not questions -> null. */
    private fun number(h: String) = Regex("^(\\d+(?:[.]\\d+)?)(?:[.]|\\s)").find(h)?.groupValues?.get(1)

    private companion object {
        val SIGNATURES = buildMap {
            for (role in listOf("CONDUTOR", "CONDUTORA", "CONDUTORES", "CONDUTORAS")) {
                put(role,"ass_condutor"); put("$role DA LISTA","ass_condutor")
            }
            listOf("ENFERMEIRO", "ENFERMEIRA", "ENFERMEIROS", "ENFERMEIRAS").forEach { put(it,"ass_enfermeira") }
            listOf("ANESTESISTA", "ANESTESISTAS", "ANESTESIOLOGISTA", "ANESTESIOLOGISTAS").forEach { put(it,"ass_anestesista") }
            listOf("CIRURGIAO", "CIRURGIA", "CIRURGIOES", "CIRURGIAS").forEach { put(it,"ass_cirurgiao") }
        }
        val MONTHS = listOf("JANEIRO","FEVEREIRO","MARCO","ABRIL","MAIO","JUNHO","JULHO","AGOSTO","SETEMBRO","OUTUBRO","NOVEMBRO","DEZEMBRO")
            .withIndex().associate { (i,m) -> m to i+1 }
        val BY_KEY = SurgeryCatalog.questions.associateBy { it.key }
        val UNFILLED = setOf("NAO PREENCHIDO", "NAO INFORMOU", "NAO INFORMADO")
        /** Known non-question columns; MES DA COLETA, "… 2" and DATA COLETA are read only for the new form (newForm); CIRURGIA DE EMERGENCIA has no field in the model. */
        val KNOWN = setOf("CARIMBO DE DATA/HORA", "NOME COMPLETO DO PACIENTE", "REGISTRO", "DATA DE NASCIMENTO", "DATA DO PROCEDIMENTO", "UNIDADE CIRURGICA",
            "SE SIM, QUAL?", "RESPONSAVEL PELA COLETA", "DATA DA COLETA", "CIRURGIA DE EMERGENCIA", "UNIDADE HOSPITALAR", "DATA COLETA", "DATA DA INTERNACAO",
            "MES DA COLETA", "REGISTRO 2", "DATA DO PROCEDIMENTO 2", "CIRURGIA DE EMERGENCIA 2")
    }
}
