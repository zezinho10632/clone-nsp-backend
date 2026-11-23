package com.nsp.dashboard.birth.adapter.spreadsheet

import com.nsp.dashboard.shared.spreadsheet.*
import com.nsp.dashboard.birth.domain.BirthImportTargets
import com.nsp.dashboard.birth.domain.BirthCatalog
import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.domain.BirthQuestion
import com.nsp.dashboard.birth.usecase.port.*
import com.nsp.dashboard.shared.domain.PatientInitials
import com.nsp.dashboard.shared.domain.ValidationException
import org.apache.poi.ss.usermodel.*
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * Planilha mensal do Google Forms do Parto Seguro (aba qualquer, cabeçalho na linha 1, dados da linha 2).
 * Cada coluna é mapeada pelo texto do cabeçalho (sem acento/caixa/pontuação); a letra da coluna (A…AN, igual à `column` do
 * [BirthCatalog]) é só reserva. Avisos nunca repetem o conteúdo das células (nome do paciente não sai da leitura).
 */
@Component
class PoiBirthWorkbookReader: BirthWorkbookReaderPort {
    private sealed interface Target {
        data object Stamp: Target
        data object Name: Target
        data object Record: Target
        data object BirthDate: Target
        data object BloodMl: Target
        data object BloodIc: Target
        data class Question(val question: BirthQuestion): Target
    }

    override fun read(bytes: ByteArray, fileName: String, choices: ImportColumnChoices): BirthWorkbook = try {
        CompactWorkbook.read(bytes, allowLegacy = true) { book ->
            if (book.numberOfSheets == 0) throw ValidationException("file","Planilha sem abas")
            val sheet = book.getSheetAt(0)
            val formatter = DataFormatter(java.util.Locale.ROOT)
            fun value(row: Row, i: Int): String = row.getCell(i)?.let { formatter.formatCellValue(it).trim() }.orEmpty()
            val header = sheet.getRow(0) ?: throw ValidationException("file","Cabeçalho ausente")
            val width = header.lastCellNum.toInt().coerceAtLeast(0)
            val issues = mutableListOf<BirthImportIssue>()
            if (book.numberOfSheets > 1) issues += BirthImportIssue(1,"A planilha tem ${book.numberOfSheets} abas; só a primeira foi lida")

            // 0) coluna ensinada pelo título (V36); 1) pelo texto do cabeçalho; 2) pela letra da coluna, quando o texto não é reconhecido.
            val titles = (0 until width).map { value(header,it) }
            val byText = (0 until width).map { i -> BY_TEXT[tokens(titles[i])] }
            // Carimbo, nome, registro e data do parto reconhecidos pelo texto não se ensinam (a carga depende deles).
            val teachable = (0 until width).filter { titles[it].isNotEmpty() && byText[it] !in FIXED }
                .map { TaughtColumns.Header(it,titles[it],ImportColumnKey.of(titles[it])) }.filter { it.key.isNotEmpty() }
            val recognized = byText.withIndex().mapNotNull { (i,t) -> t?.let { i to keyOf(it) } }.toMap()
            val resolution = TaughtColumns.resolve(teachable,recognized,choices,BirthImportTargets::canonical,BirthImportTargets::label)
            resolution.warnings.forEach { issues += BirthImportIssue(1,it) }
            val claimed = resolution.targets.values.toSet()
            val targets = arrayOfNulls<Target>(width)
            val positional = mutableListOf<String>(); val unknown = mutableListOf<String>(); val unknownIndexes = mutableListOf<Int>()
            for (i in 0 until width) {
                val text = titles[i]
                val resolved = resolution.targets[i]
                if (resolved != null) { targets[i] = BY_KEY.getValue(resolved); continue }
                if (i in resolution.ignored) continue
                val fallback = BY_LETTER[letter(i)]
                // Coluna reconhecida pelo texto mas tirada por uma coluna ensinada não cai na posição: fica desconhecida.
                if (fallback != null && keyOf(fallback) !in claimed && i !in recognized) { targets[i] = fallback; positional += if (text.isEmpty()) letter(i) else "${letter(i)} (\"$text\")" }
                else if (text.isNotEmpty()) { unknown += "${letter(i)} (\"$text\")"; unknownIndexes += i }
            }
            if (resolution.targets.values.count { BY_KEY[it] is Target.Question } < 3)
                throw ValidationException("file","Esta planilha não parece ser a do Parto Seguro: os cabeçalhos das perguntas não foram reconhecidos")
            if (positional.isNotEmpty()) issues += BirthImportIssue(1,"O título não foi reconhecido, então o sistema usou a posição da coluna: ${positional.joinToString(", ")}. Confira se as colunas da planilha continuam na mesma ordem.")
            // Coluna desconhecida que a pessoa pode ensinar já aparece em `columns.unknown` (a tela pergunta "Qual pergunta é esta?"):
            // não repete como aviso. O aviso fica só para a que não dá para ensinar.
            val asked = teachable.map { it.index }.toSet()
            val leftOut = unknownIndexes.filter { it !in asked }.map { "${letter(it)} (\"${titles[it]}\")" }
            if (leftOut.isNotEmpty()) issues += BirthImportIssue(1,
                if (leftOut.size == 1) "Coluna ${leftOut.single()} não é de nenhuma pergunta do checklist e fica de fora da carga."
                else "Colunas ${leftOut.joinToString(", ")} não são de nenhuma pergunta do checklist e ficam de fora da carga.")

            val rows = mutableListOf<BirthChecklist>()
            for (r in 1..sheet.lastRowNum) {
                val row = sheet.getRow(r) ?: continue
                if ((0 until width).all { value(row,it).isEmpty() }) continue
                val line = r + 1
                fun at(target: Target) = targets.indexOfFirst { it == target }
                fun text(target: Target) = at(target).takeIf { it >= 0 }?.let { value(row,it) }.orEmpty()

                val dateIndex = at(Target.BirthDate)
                val birthDate = if (dateIndex < 0) null else date(row.getCell(dateIndex),value(row,dateIndex))
                if (birthDate == null) { issues += BirthImportIssue(line,"Sem data do parto válida; linha não carregada"); continue }
                val stampCell = at(Target.Stamp).takeIf { it >= 0 }?.let(row::getCell)
                val stamp = if (stampCell?.cellType == CellType.NUMERIC) stampCell.numericCellValue.toString() else text(Target.Stamp)
                val shownStamp = if (stampCell?.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(stampCell))
                    stampCell.localDateTimeCellValue.format(STAMP_FORMAT) else text(Target.Stamp).take(19)
                val record = text(Target.Record).replace(Regex("[^0-9]"),"").take(12)

                val answers = linkedMapOf<String,String>(); val multi = linkedMapOf<String,List<String>>()
                val unfilled = mutableListOf<String>()
                var ml: Double? = null; var ic: Double? = null
                targets.forEachIndexed { i,target ->
                    val v = value(row,i)
                    if (target == null || v.isEmpty()) return@forEachIndexed
                    fun bad() { issues += BirthImportIssue(line,"Resposta não reconhecida na coluna ${letter(i)}. Ficou em branco; se precisar, corrija na planilha e carregue de novo.") }
                    when (target) {
                        is Target.Question -> {
                            val q = target.question
                            when (q.type) {
                                "multi" -> {
                                    val parsed = items(v).map { it to option(q,it) }
                                    if (parsed.any { it.second == null }) bad()
                                    val picked = parsed.mapNotNull { it.second }.distinct()
                                    if (picked.isNotEmpty()) multi[q.key] = q.options!!.filter { it in picked }
                                }
                                "risk" -> (RISKS[norm(v)])?.let { answers[q.key] = it } ?: bad()
                                else -> when (val a = yesNo(v)) {
                                    "SIM", "NÃO" -> answers[q.key] = a
                                    UNFILLED -> { answers[q.key] = "NÃO"; unfilled += letter(i) }
                                    else -> bad()
                                }
                            }
                        }
                        Target.BloodMl -> number(v,10000.0).let { n -> if (n == null) issues += BirthImportIssue(line,"Valor inválido na coluna ${letter(i)}. Ficou em branco; se precisar, corrija na planilha e carregue de novo.") else ml = n }
                        Target.BloodIc -> number(v,10.0).let { n -> if (n == null) issues += BirthImportIssue(line,"Valor inválido na coluna ${letter(i)}. Ficou em branco; se precisar, corrija na planilha e carregue de novo.") else ic = n }
                        else -> {}
                    }
                }
                if (unfilled.isNotEmpty()) issues += BirthImportIssue(line,
                    "${if (unfilled.size == 1) "Coluna" else "Colunas"} ${unfilled.joinToString(", ")} ${if (unfilled.size == 1) "veio" else "vieram"} NÃO PREENCHIDO na planilha; ${if (unfilled.size == 1) "gravada" else "gravadas"} como NÃO")
                val hash = MessageDigest.getInstance("SHA-256").digest("$stamp|$record|$birthDate".toByteArray()).joinToString("") { "%02x".format(it) }.take(38)
                rows += BirthChecklist("P$hash",birthDate.take(7),"planilha",birthDate = birthDate,submittedAt = shownStamp.ifEmpty { null },
                    initials = PatientInitials.of(text(Target.Name)).take(12).ifEmpty { null },record = record.ifEmpty { null },
                    answers = answers,multi = multi,bloodLossMl = ml,bloodLossIc = ic,row = line)
            }
            val samples = unknownIndexes.associateWith { ImportColumnSample(::extraAnswer) }
            for (r in 1..sheet.lastRowNum) { val row = sheet.getRow(r) ?: continue; samples.forEach { (i,sample) -> sample.add(value(row,i)) } }
            val assigned = targets.filterNotNull().map(::keyOf).toSet()
            BirthWorkbook(rows,issues,ImportColumnsReading(true,
                unknownIndexes.filter { teachable.any { h -> h.index == it } }.map { samples.getValue(it).result(letter(it),titles[it],ImportColumnKey.of(titles[it])) },
                resolution.taught,
                BirthImportTargets.all.filter { it.key !in assigned }.map { PendingImportQuestion(it.key,it.label,null,it.column,true) }))
        }
    } catch (e: ValidationException) { throw e } catch (_: Exception) { throw ValidationException("file","Não foi possível ler a planilha .xlsx") }

    private fun date(cell: Cell?, raw: String): String? {
        if (cell == null || raw.isEmpty()) return null
        if (cell.cellType == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) return cell.localDateTimeCellValue.toLocalDate().toString()
        val day = raw.substringBefore(' ').substringBefore('T')
        for (format in listOf("uuuu-MM-dd","d/M/uuuu")) {
            val parsed = runCatching { LocalDate.parse(day,DateTimeFormatter.ofPattern(format).withResolverStyle(ResolverStyle.STRICT)) }.getOrNull()
            if (parsed != null) return parsed.toString()
        }
        return null
    }

    private fun number(raw: String, max: Double): Double? {
        val n = raw.replace(',','.').trim().toDoubleOrNull() ?: return null
        return if (n.isFinite() && n >= 0 && n <= max) Math.round(n * 10) / 10.0 else null
    }

    /** SIM (com ou sem detalhe: "SIM, QUAL?"), NÃO, [UNFILLED] ("NÃO PREENCHIDO" e variações) ou null (não reconhecido). */
    private fun yesNo(raw: String): String? {
        val t = norm(raw)
        return when {
            t == "NAO" -> "NÃO"
            t == "SIM" || t.startsWith("SIM ") -> "SIM"
            t.startsWith("NAO PREENCHID") || t.startsWith("NAO INFORM") -> UNFILLED
            else -> null
        }
    }

    /** Divide a lista por vírgula ou ponto e vírgula fora de parênteses ("CONDUTOR (TÉCNICO DE ENFERMAGEM), ENFERMEIRA"). */
    private fun items(raw: String): List<String> {
        val out = mutableListOf<String>(); val current = StringBuilder(); var depth = 0
        for (c in raw) {
            when {
                c == '(' -> { depth++; current.append(c) }
                c == ')' -> { depth = maxOf(0,depth - 1); current.append(c) }
                (c == ',' || c == ';') && depth == 0 -> { out += current.toString(); current.clear() }
                else -> current.append(c)
            }
        }
        out += current.toString()
        return out.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun option(q: BirthQuestion, item: String): String? {
        val t = norm(item.replace(Regex("\\(.*?\\)"),""))
        return q.options!!.firstOrNull { norm(it) == t } ?: ALIASES[t]?.takeIf { it in q.options } ?: if (q.key == "assinaturas" && t.startsWith("CONDUTOR")) "CONDUTOR" else null
    }

    private fun letter(index: Int) = columnLetter(index)
    /** "SIM, QUAL?" e afins valem só como SIM (o detalhe pode ser dado do paciente); risco de HPP também é resposta conhecida. */
    private fun extraAnswer(key: String) = when {
        key.startsWith("SIM ") -> "SIM"
        else -> RISKS[key]
    }
    private fun keyOf(target: Target): String = when (target) {
        Target.Stamp -> BirthImportTargets.STAMP; Target.Name -> BirthImportTargets.NAME; Target.Record -> BirthImportTargets.RECORD
        Target.BirthDate -> BirthImportTargets.BIRTH_DATE; Target.BloodMl -> BirthImportTargets.BLOOD_ML; Target.BloodIc -> BirthImportTargets.BLOOD_IC
        is Target.Question -> target.question.key
    }

    private companion object {
        const val UNFILLED = "?"
        val STAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss")
        val RISKS = BirthCatalog.risks.associateBy { norm(it) }
        val ALIASES = mapOf("TECNICO DE ENFERMAGEM" to "TÉCNICA DE ENFERMAGEM", "OBSTETRICA" to "OBSTETRA", "OBSTETRICO" to "OBSTETRA",
            "ANESTESISTA" to "ANESTESIOLOGISTA")

        fun norm(s: String) = Normalizer.normalize(s,Normalizer.Form.NFD).replace(Regex("\\p{M}"),"").uppercase()
            .replace(Regex("[^A-Z0-9]+")," ").trim()
        private val STOP = setOf("P","PARA","DE","DA","DO","DAS","DOS","E","O","A","AS","OS","COM","EM","FOI","NO","NA")
        /** Chave de comparação do cabeçalho: palavras sem artigos/preposições e sem o "S" do plural. */
        fun tokens(s: String) = norm(s).split(' ').filter { it.isNotEmpty() && it !in STOP }.map { if (it.length > 3 && it.endsWith("S")) it.dropLast(1) else it }.toSet()

        val BY_TEXT: Map<Set<String>, Target> = buildMap {
            put(tokens("Carimbo de data/hora"),Target.Stamp)
            put(tokens("Nome completo"),Target.Name); put(tokens("Nome completo da paciente"),Target.Name)
            put(tokens("REGISTRO"),Target.Record)
            put(tokens("DATA DO PARTO"),Target.BirthDate)
            put(tokens("QUANTIFICAÇÃO DE PERDA SANGUÍNEA ML"),Target.BloodMl)
            put(tokens("QUANTIFICAÇÃO DE PERDA SANGUÍNEA IC"),Target.BloodIc)
            BirthCatalog.questions.forEach { put(tokens(it.label),Target.Question(it)) }
            put(tokens("CATEGORIAIS PROFISSIONAIS PRESENTE EM SALA"),Target.Question(BirthCatalog.questions.first { it.key == "categorias" }))
        }
        val FIXED: Set<Target> = setOf(Target.Stamp, Target.Name, Target.Record, Target.BirthDate)
        val BY_KEY: Map<String, Target> = buildMap {
            put(BirthImportTargets.STAMP,Target.Stamp); put(BirthImportTargets.NAME,Target.Name); put(BirthImportTargets.RECORD,Target.Record)
            put(BirthImportTargets.BIRTH_DATE,Target.BirthDate); put(BirthImportTargets.BLOOD_ML,Target.BloodMl); put(BirthImportTargets.BLOOD_IC,Target.BloodIc)
            BirthCatalog.questions.forEach { put(it.key,Target.Question(it)) }
        }
        val BY_LETTER: Map<String, Target> = buildMap {
            put("A",Target.Stamp); put("B",Target.Name); put("C",Target.Record); put("D",Target.BirthDate)
            put("AI",Target.BloodMl); put("AJ",Target.BloodIc)
            BirthCatalog.questions.forEach { put(it.column,Target.Question(it)) }
        }
    }
}
