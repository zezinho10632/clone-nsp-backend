package com.nsp.dashboard.monitoring.domain

import com.nsp.dashboard.shared.domain.SameName
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.spreadsheet.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.UUID

/** Célula lida da planilha: o texto que a pessoa vê e, quando a célula é data, a data. */
data class ImportCell(val text: String, val date: LocalDate? = null)
data class ImportRow(val number: Int, val cells: List<ImportCell?>) { fun at(index: Int?) = index?.let { cells.getOrNull(it) } }
data class ImportSheet(val name: String, val rows: List<ImportRow>)

/** `blocking` = a linha não entra; os demais avisos deixam só aquela resposta em branco. */
data class ImportIssue(val sheet: String?, val row: Int?, val unit: String?, val patient: String?, val message: String, val blocking: Boolean = false)

data class ImportedPatient(
    val unit: String, val record: String, val name: String, val bed: String?,
    val admissionDate: LocalDate?, val monitoringDate: LocalDate?,
    val answers: Map<String, Map<String, String>>,
)
data class ImportedHygiene(
    val unit: String, val row: Int, val date: LocalDate?, val professional: String?, val shift: String?, val adornment: String?,
    val technique: String?, val moments: Map<String, String>,
) {
    /** Conteúdo sem a linha: duas observações iguais na mesma unidade só se distinguem pela ordem. */
    fun content() = listOf(unit, date, professional, shift, adornment, technique, moments.toSortedMap().toString()).joinToString("|")
}
data class MonitoringImportReading(
    val person: String?, val competence: String?, val patients: List<ImportedPatient>,
    val hygiene: List<ImportedHygiene>, val issues: List<ImportIssue>, val metaSheets: Int = 0,
    /** Colunas desconhecidas, ensinadas e perguntas sem coluna (01/12/2026; "ensinar coluna"). A chave da coluna leva a aba: "M06 TITULO". */
    val columns: ImportColumnsReading = ImportColumnsReading.NONE,
) { val units get() = (patients.map { it.unit } + hygiene.map { it.unit }).distinct() }

/**
 * Lê a planilha de monitoramento que os colaboradores preenchem no tablet (uma aba por meta, uma linha por paciente
 * ou observação) e devolve os lançamentos do sistema. Nada é inventado: valor que não é resposta válida fica em
 * branco e vira aviso; linha sem registro do paciente não entra.
 */
object MonitoringWorkbookImport {
    private val dates = listOf("dd/MM/yyyy", "d/M/yyyy", "dd/MM/yy", "yyyy-MM-dd").map(DateTimeFormatter::ofPattern)
    private val months = listOf("JANEIRO", "FEVEREIRO", "MARCO", "ABRIL", "MAIO", "JUNHO", "JULHO", "AGOSTO", "SETEMBRO", "OUTUBRO", "NOVEMBRO", "DEZEMBRO")

    /** Títulos de coluna usados nas planilhas de 2026, por pergunta. Pergunta nova cai na comparação com o texto. */
    private val headers: Map<String, Map<String, List<String>>> = mapOf(
        "01" to mapOf("pulseira" to listOf("PULSEIRA", "O PACIENTE USA PULSEIRA"), "pulseira_correta" to listOf("PULSEIRA CORRETA", "A PULSEIRA ESTA CORRETA"),
            "pulseira_queda" to listOf("PULSEIRA DE RISCO DE QUEDA"), "pulseira_alergia" to listOf("PULSEIRA DE RISCO DE ALERGIA", "PULSEIRA DE ALERGIA"),
            "placa_identificacao" to listOf("PLACA DE IDENTIFICACAO CORRETA", "PLACA DE IDENTIFICACAO"),
            "tipo" to listOf("PAPEL PERMANENTE", "TIPO DE PULSEIRA"), "obs" to listOf("OBSERVACAO")),
        "02" to mapOf("apresentam" to listOf("OS PROFISSIONAIS APRESENTAM SE", "PROFISSIONAIS APRESENTAM SE"), "boletim" to listOf("PASSAGEM DE BOLETIM"),
            "bioimagem" to listOf("FICHA DE TRANSICAO BIOIMAGEM"), "mudanca" to listOf("FICHA DE TRANSICAO MUDANCA", "FICHA DE TRANSICAO DE MUDANCA")),
        "03" to mapOf("identificadas" to listOf("MEDICACOES IDENTIFICADA", "MEDICACAO IDENTIFICADA"), "aprazamento" to listOf("APRAZAMENTO E CHECAGEM", "PRESCRICAO APRAZADA", "PRESCRICAO APRAZADA E CHECADA"),
            "alergia_pront" to listOf("SINALIZACAO DE ALERGIA", "ALERGIA SINALIZADA EM PRONTUARIO"), "infusao" to listOf("PACIENTE COM MEDICACAO EM INFUSAO", "INFUSAO"),
            "r_nasc" to listOf("DT NASCIMENTO", "DATA DE NASCIMENTO"), "r_solucao" to listOf("SOLUCAO"), "r_dose" to listOf("CONCETRACAO", "CONCENTRACAO"),
            "r_volume" to listOf("VOLUME"), "r_velocidade" to listOf("VELOCIDADE"), "r_hora" to listOf("HORA"), "r_validade" to listOf("VALIDADE"),
            "r_assinatura" to listOf("ASSINATURA")),
        "06" to mapOf("menos24h" to listOf("MENO DE 24H"), "mews_adm" to listOf("ESCALA DE MEW NA ADMISSAO", "ESCALA DE MEW ADMISSAO"), "mews_dia" to listOf("ESCALA DE MEW DIARI", "ESCALA DE MEW DIARIO"),
            "escala_adm" to listOf("ESCALA DE RISCO DE QUEDA NA ADMISSAO"), "diaria" to listOf("DIARIA"),
            "orientacao" to listOf("RECEBEU ORIENTACAO"), "folder" to listOf("RECEBEU O FOLDER")),
        "07" to mapOf("menos24h" to listOf("MENO DE 24H"), "risco_adm" to listOf("ADMISSAO"), "escala" to listOf("ESCALA DE LPP", "ESCALA LP"),
            "diaria" to listOf("DIARIA"), "orientacao" to listOf("RECEBEU ORIENTACAO"), "cartilha" to listOf("CONHECE A CARTILHA")),
    ).mapValues { (_, byQuestion) -> byQuestion.mapValues { (_, titles) -> titles.map(SameName::key) } }
    /** Títulos extras só para as unidades neonatais (planilha de 07/11/2026): Meta 02 nova, PEWS no lugar de MEWS e a aba da Meta 7.1. */
    private val neonatalHeaders: Map<String, Map<String, List<String>>> = mapOf(
        "01" to mapOf("pulseira" to listOf("Parturiente , Puérpera e/ou RN (paciente) com pulseira em punho e tornozelo."),
            "pulseira_queda" to listOf("Pulseira de risco queda (genitora)"), "pulseira_alergia" to listOf("Pulseira de risco alergia"),
            "placa_identificacao" to listOf("Placa de identificação está preenchida corretamente?")),
        "02" to mapOf("apresentam" to listOf("PROFISSIONAIS APRESENTAM SE AO PACIENTE ACOMPANHANTE"),
            "testes" to listOf("TESTES OLHINHO CORACAOZINHO LINGUINHA PEZINHO ORELHINHA", "TESTES"), "amamentacao_ordenha" to listOf("AMAMENTACAO ORDENHA"),
            "vacinas" to listOf("VACINAS"), "licencas_beneficios" to listOf("LICENCAS BENEFICIOS CERTIDAO NASCIMENTO", "LICENCAS BENEFICIOS CERTIDAO DE NASCIMENTO"),
            "cuidados_seguros_rn" to listOf("CUIDADOS SEGUROS COM RN"), "uso_sog_sng" to listOf("EM USO DE SOG SNG"), "preparo_alta" to listOf("PREPARO PARA ALTA HOSPITALAR")),
        "06" to mapOf("mews_adm" to listOf("ESCALA DE PEWS NA ADMISSAO", "ESCALA DE PEWS ADMISSAO", "ESCALA ADMISSÃO MEOWS"), "mews_dia" to listOf("ESCALA DE PEWS DIARIA", "ESCALA DE PEWS DIARIO", "ESCALA DIARIA MEOWS")),
        "71" to mapOf("lesao_mamas" to listOf("PRESENCA DE LESAO EM MAMAS"), "mamas_turgidas" to listOf("MAMAS TURGIDAS"), "edemas" to listOf("EDEMAS"),
            "fototerapia" to listOf("RN EM USO DE FOTOTERAPIA"), "ferida_operatoria" to listOf("FERIDA OPERATORIA SE COMPLICACOES", "FERIDA OPERATÓRIA (MÃE ACOMPANHANTE)"),
            "orientacao_amamentacao" to listOf("RECEBEU ORIENTACAO REFERENTE A AMAMAMENTACAO PARA MITIGAR PROVAVEIS LESOES", "RECEBEU ORIENTACAO REFERENTE A AMAMENTACAO PARA MITIGAR PROVAVEIS LESOES")),
    ).mapValues { (_, byQuestion) -> byQuestion.mapValues { (_, titles) -> titles.map(SameName::key) } }
    /** Nome da aba da Meta 7.1 (cuidados específicos): não tem número, é reconhecida pelo começo do nome. */
    private val careSheetPrefix = SameName.key("AVALIAÇÃO DE CUIDADOS ESPECIFIC")
    private val momentHeaders =mapOf("antes_contato" to "ANTES DO CONTATO", "antes_asseptico" to "ANTES DE REALIZACAO", "apos_fluidos" to "APO RISCO",
        "apos_contato" to "APO O CONTATO", "apos_areas" to "APO CONTATO COM AREA").mapValues { SameName.key(it.value) }

    /**
     * Planilha que não serve para o monitoramento (outra planilha do hospital, ou a do tablet sem nada preenchido):
     * devolve o aviso para a pessoa em vez de mostrar uma prévia vazia.
     */
    fun unusable(reading: MonitoringImportReading, sheets: List<ImportSheet>, fileName: String): String? {
        if (reading.patients.isNotEmpty() || reading.hygiene.isNotEmpty()) return null
        if (reading.metaSheets > 0) return "A planilha tem as abas das metas, mas nenhuma linha com paciente ou observação preenchida."
        val names = SameName.key(fileName + " " + sheets.joinToString(" ") { it.name })
        val guess = when {
            "CIRURGIA" in names -> " Ela parece ser da Cirurgia Segura."
            "PARTO" in names -> " Ela parece ser do Parto Seguro."
            else -> ""
        }
        return "Esta planilha não é a do monitoramento das metas: ela não tem as abas META 01 a META 07.$guess"
    }

    /**
     * `profileCompetence` = competência da carga; `profileOf` devolve o perfil de perguntas da unidade escrita na planilha, na competência.
     * Sem competência, 3A/3B usam padrão. Chamadores sem cadastro (testes de domínio) usam nomes já canônicos.
     */
    fun read(sheets: List<ImportSheet>, fields: MonitoringFields, fileName: String = "", profileCompetence: String = "", profileOf: (unit: String, competence: String) -> String = { _, _ -> MonitoringProfiles.standard },
        choices: ImportColumnChoices = ImportColumnChoices()): MonitoringImportReading {
        val issues = mutableListOf<ImportIssue>()
        val teach = ColumnsCollector()
        val people = mutableListOf<String>()
        val monitored = mutableListOf<LocalDate>()
        val patients = linkedMapOf<String, PatientDraft>()
        val hygiene = mutableListOf<ImportedHygiene>()
        var metaSheets = 0
        for (sheet in sheets) {
            val care = SameName.key(sheet.name).startsWith(careSheetPrefix)
            val meta = if (care) MonitoringMetas.careMeta else Regex("(\\d+)").find(sheet.name)?.groupValues?.get(1)?.padStart(2, '0') ?: continue
            if (!care && meta !in MonitoringMetas.all) continue
            metaSheets++
            if (care && fields.profileMetas(MonitoringProfiles.neonatal)[meta].isNullOrEmpty()) {
                issues += ImportIssue(sheet.name, null, null, null, "Aba da Meta 7.1 sem perguntas configuradas no sistema; não foi lida", true); continue
            }
            val headerIndex = sheet.rows.indexOfFirst { row -> row.cells.any { SameName.key(it?.text.orEmpty()) == "UNIDADE" } }
            if (headerIndex < 0) { issues += ImportIssue(sheet.name, null, null, null, "Aba sem a coluna UNIDADE; não foi lida", true); continue }
            val columns = mainColumns(sheet.rows[headerIndex])
            val body = sheet.rows.drop(headerIndex + 1)
            if (meta == "05") hygiene += readHygiene(sheet.name, columns, body, issues, people, monitored)
            else readPatients(meta, sheet.name, columns, sheet.rows[headerIndex], body, fields, issues, people, monitored, patients, profileCompetence, profileOf, choices, teach)
        }
        val imported = patients.values.mapNotNull { it.finish(fields, issues, profileCompetence, profileOf) }
        val person = people.groupingBy { SameName.key(it) }.eachCount().maxByOrNull { it.value }?.key
            ?.let { key -> people.first { SameName.key(it) == key } }
        return MonitoringImportReading(person?.uppercase(), competence(monitored, fileName), imported, hygiene, issues + teach.warnings.map { ImportIssue(null, null, null, null, it) }, metaSheets,
            ImportColumnsReading(true, teach.unknown, teach.taught, teach.pending))
    }

    /** Colunas do lançamento: da primeira até a primeira vazia ou "TOTAL" (à direita ficam as tabelas de resumo). */
    private fun mainColumns(header: ImportRow): List<Pair<Int, String>> {
        val result = mutableListOf<Pair<Int, String>>()
        for ((index, cell) in header.cells.withIndex()) {
            val key = SameName.key(cell?.text.orEmpty())
            if (key.isEmpty() || key == "TOTAL" || key.startsWith("TOTAL SETOR MONITORADO")) break
            result += index to key
        }
        return result
    }

    /** Junta o que as abas dizem sobre colunas: desconhecidas, ensinadas, perguntas sem coluna e avisos. */
    private class ColumnsCollector {
        val unknown = mutableListOf<UnknownImportColumn>(); val taught = mutableListOf<TaughtImportColumn>()
        val pending = mutableListOf<PendingImportQuestion>(); val warnings = mutableListOf<String>()
    }

    private class PatientDraft(val record: String) {
        var unit: String? = null; var name: String? = null; var bed: String? = null
        var admission: LocalDate? = null; var monitoring: LocalDate? = null
        val answers = linkedMapOf<String, MutableMap<String, String>>()
        val sources = mutableListOf<Pair<String, Int>>()
        fun finish(fields: MonitoringFields, issues: MutableList<ImportIssue>, competence: String, profileOf: (String, String) -> String): ImportedPatient? {
            val label = name ?: "Registro $record"
            val unit = unit ?: run { issues += ImportIssue(sources.first().first, sources.first().second, null, label, "Paciente sem unidade; não entrou", true); return null }
            if (admission != null && monitoring != null && admission!! > monitoring!!)
                issues += ImportIssue(null, null, unit, label, "Data de admissão (${br(admission!!)}) depois da data do monitoramento (${br(monitoring!!)}); confira na planilha")
            // A Meta 7.1 só existe nas unidades neonatais; em outra unidade a aba não vale e vira aviso.
            if (answers.containsKey(MonitoringMetas.careMeta) && profileOf(unit, competence) != MonitoringProfiles.neonatal) {
                answers.remove(MonitoringMetas.careMeta)
                issues += ImportIssue(sources.first().first, sources.first().second, unit, label, "Meta 7.1 é só das unidades neonatais; as respostas de $unit não entraram")
            }
            answers["03"]?.let { meta3 -> inferInfusion(meta3, fields) }
            // readPatients já converteu o nome antes de comparar as abas.
            return ImportedPatient(unit, record, name.orEmpty(), bed, admission, monitoring, answers.mapValues { it.value.toMap() })
        }
        /** A planilha não tem a pergunta "em infusão?": o rótulo preenchido mostra que há infusão; só N/A mostra que não há. */
        private fun inferInfusion(values: MutableMap<String, String>, fields: MonitoringFields) {
            val question = fields.metas.getValue("03").find { it.key == "infusao" } ?: return
            if (values.containsKey(question.key)) return
            val label = fields.metas.getValue("03").filter { it.`when` == listOf("infusao", "SIM") }.mapNotNull { values[it.key] }
            when {
                label.any { it == "SIM" || it == "NÃO" } -> values["infusao"] = "SIM"
                label.isNotEmpty() -> { values["infusao"] = "NÃO"; fields.metas.getValue("03").filter { it.`when` == listOf("infusao", "SIM") }.forEach { values.remove(it.key) } }
            }
        }
    }

    private fun readPatients(
        meta: String, sheet: String, columns: List<Pair<Int, String>>, header: ImportRow, body: List<ImportRow>, fields: MonitoringFields,
        issues: MutableList<ImportIssue>, people: MutableList<String>, monitored: MutableList<LocalDate>, patients: MutableMap<String, PatientDraft>,
        competence: String, profileOf: (String, String) -> String, choices: ImportColumnChoices, teach: ColumnsCollector,
    ) {
        fun first(vararg keys: String) = columns.firstOrNull { (_, key) -> keys.any { key == it } }?.first
        fun starting(prefix: String) = columns.firstOrNull { it.second.startsWith(prefix) }?.first
        val unitColumn = first("UNIDADE")!!
        val recordColumn = first("REGISTRO")
        val nameColumn = first("NOME", SameName.key("GENITORA (para 3 A E 3 B) / RN (PACIENTE DA UCINCA)"))
        val bedColumn = first("LEITO")
        val admissionColumn = starting("DATA DE ADMISSAO")?.let { index ->
            // Numa aba a coluna de nomes ficou com o título "DATA DE ADMISSÃO"; a de datas é a seguinte com o mesmo título.
            columns.filter { it.second.startsWith("DATA DE ADMISSAO") }.map { it.first }.firstOrNull { col -> body.any { it.at(col)?.date != null } } ?: index
        }
        val monitoringColumn = starting("DATA DO MONITORAMENTO")
        val responsibleColumn = starting("RESPONSAVEL")
        // Cada perfil lê suas perguntas; a linha usa o setor resolvido e a competência (a 7.1 é conferida ao finalizar).
        val used = setOfNotNull(unitColumn, recordColumn, nameColumn, bedColumn, admissionColumn, monitoringColumn, responsibleColumn)
        val profiles = if (meta == MonitoringMetas.careMeta) listOf(MonitoringProfiles.neonatal) else MonitoringProfiles.all
        val recognizedByProfile = profiles.associateWith { profile ->
            mapQuestions(meta, columns, fields.forProfile(profile).metas[meta].orEmpty(), used, if (profile == MonitoringProfiles.neonatal) neonatalHeaders[meta].orEmpty() else emptyMap())
        }
        // Ensinar coluna: título dentro da área de perguntas que a pessoa pode ligar a uma pergunta (ou ignorar).
        val teachable = columns.filter { (col, key) -> col !in used && key.isNotEmpty() && (responsibleColumn == null || col < responsibleColumn) &&
            !key.startsWith("DATA DE ADMISSAO") && !key.startsWith("DATA DO MONITORAMENTO") }
            .mapNotNull { (col, _) -> header.at(col)?.text?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }?.let { title ->
                TaughtColumns.Header(col, title, MonitoringColumnTargets.key(meta, ImportColumnKey.of(title))) } }
        val teachKeys = teachable.map { it.key }.toSet()
        val applies = choices.explicit.keys.any { it in teachKeys } || choices.remembered.keys.any { it in teachKeys }
        var ignored = emptySet<Int>()
        val mappedByProfile = if (!applies) recognizedByProfile else {
            val recognized = linkedMapOf<Int, String>()
            recognizedByProfile.values.forEach { list -> list.forEach { (col, q) -> recognized.putIfAbsent(col, MonitoringColumnTargets.target(meta, q.key)) } }
            val resolution = TaughtColumns.resolve(teachable, recognized.filterKeys { col -> teachable.any { it.index == col } },
                ImportColumnChoices(choices.explicit.filterKeys { it in teachKeys }, choices.remembered.filterKeys { it in teachKeys }),
                { MonitoringColumnTargets.canonical(fields, it) }, { MonitoringColumnTargets.label(fields, it) })
            resolution.taught.firstOrNull { it.target != IGNORE_COLUMN && MonitoringColumnTargets.metaOf(it.target) != meta }?.let {
                throw ValidationException("columns", "A coluna ${it.letter} (\"${it.title}\") está na aba META ${meta}, mas a pergunta escolhida é da Meta ${MonitoringMetas.display(MonitoringColumnTargets.metaOf(it.target))}")
            }
            ignored = resolution.ignored
            teach.warnings += resolution.warnings
            teach.taught += resolution.taught
            profiles.associateWith { profile ->
                val questions = fields.forProfile(profile).metas[meta].orEmpty().associateBy { it.key }
                val fromTeaching = resolution.targets.mapNotNull { (col, target) -> questions[MonitoringColumnTargets.questionOf(target)]?.let { col to it } }
                fromTeaching + recognizedByProfile.getValue(profile).filter { (col, _) -> teachable.none { it.index == col } }
            }
        }
        val mappedColumns = mappedByProfile.values.flatMap { list -> list.map { it.first } }.toSet()
        // Título dentro da área de perguntas (antes de RESPONSÁVEL; as colunas de resumo à direita não contam) que não virou pergunta.
        val unknown = columns.filter { (col, key) -> (responsibleColumn == null || col < responsibleColumn) && col !in mappedColumns && col !in ignored &&
            col !in setOfNotNull(unitColumn, recordColumn, nameColumn, bedColumn, admissionColumn, monitoringColumn) &&
            !key.startsWith("DATA DE ADMISSAO") && !key.startsWith("DATA DO MONITORAMENTO") }
            .map { (col, _) -> header.at(col)?.text.orEmpty().trim().replace(Regex("\\s+"), " ") }
        if (unknown.isNotEmpty()) issues += ImportIssue(sheet, 0, null, null, "Colunas não reconhecidas: ${unknown.joinToString(", ")}")
        teachable.filter { it.index !in mappedColumns && it.index !in ignored }.forEach { h ->
            val sample = ImportColumnSample()
            body.forEach { row -> sample.add(row.at(h.index)?.text.orEmpty()) }
            teach.unknown += sample.result(columnLetter(h.index), "${h.title} (aba META ${MonitoringMetas.display(meta)})", h.key)
        }
        // Perguntas desta aba que nenhuma coluna alimentou (`expected` = o perfil padrão tem a pergunta).
        val fed = mappedByProfile.values.flatMap { list -> list.map { MonitoringColumnTargets.target(meta, it.second.key) } }.toSet()
        profiles.flatMap { profile -> fields.forProfile(profile).metas[meta].orEmpty().filter { it.active && it.key != "infusao" }.map { profile to it } }
            .distinctBy { it.second.key }.filter { MonitoringColumnTargets.target(meta, it.second.key) !in fed }
            .forEach { (profile, q) -> teach.pending += PendingImportQuestion(MonitoringColumnTargets.target(meta, q.key), MonitoringColumnTargets.label(fields, MonitoringColumnTargets.target(meta, q.key)),
                null, null, profile == MonitoringProfiles.standard) }
        val seen = mutableSetOf<String>()
        var notApplicable = 0
        for (row in body) {
            // Linhas-modelo puxadas por fórmula chegam com 0 em unidade e registro: são linhas vazias.
            val unit = row.at(unitColumn)?.text?.trim().orEmpty().takeUnless { it == "0" }.orEmpty()
            val rawRecord = row.at(recordColumn)?.text?.trim().orEmpty().takeUnless { it.trimStart('0').isEmpty() }.orEmpty()
            val name = row.at(nameColumn)?.text?.let(com.nsp.dashboard.shared.domain.PatientInitials::of)?.takeIf { it.isNotEmpty() && it != "0" && row.at(nameColumn)?.date == null }
            val answered = mappedColumns.any { col -> row.at(col)?.text?.isNotBlank() == true }
            // Linha só com unidade e responsável já preenchidos é linha reservada que ninguém usou.
            if (rawRecord.isEmpty() && name == null && !answered) continue
            // Sem registro nesta aba: só recupera o registro se as iniciais na mesma unidade identificam uma única ficha.
            val record = rawRecord.removeSuffix(".0").filter(Char::isDigit).ifEmpty {
                name?.let { n -> patients.values.filter { it.name != null && SameName.key(it.name!!) == SameName.key(n) && (unit.isEmpty() || SameName.key(it.unit.orEmpty()) == SameName.key(unit)) }
                    .singleOrNull()?.record }.orEmpty()
            }
            if (record.isEmpty()) { issues += ImportIssue(sheet, row.number, unit.ifEmpty { null }, name, "Linha sem número de registro do paciente; não entrou"); continue }
            if (!seen.add(record)) { issues += ImportIssue(sheet, row.number, unit, name, "Registro $record repetido nesta aba; a segunda linha não entrou", true); continue }
            row.at(responsibleColumn)?.text?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("#") }?.let(people::add)
            val draft = patients.getOrPut(record) { PatientDraft(record) }
            draft.sources += sheet to row.number
            if (unit.isNotEmpty()) {
                if (draft.unit == null) draft.unit = unit
                else if (SameName.key(draft.unit!!) != SameName.key(unit)) issues += ImportIssue(sheet, row.number, unit, name ?: draft.name, "Registro $record aparece em ${draft.unit} e em $unit; ficou em ${draft.unit}")
            }
            if (draft.name == null && name != null) draft.name = name.trim()
            if (draft.bed == null) draft.bed = row.at(bedColumn)?.text?.trim()?.removeSuffix(".0")?.takeIf { it.isNotEmpty() }
            fun date(col: Int?, label: String): LocalDate? {
                val cell = row.at(col) ?: return null
                return cell.date ?: parseDate(cell.text) ?: cell.text.trim().takeIf { it.isNotEmpty() }?.let {
                    issues += ImportIssue(sheet, row.number, unit, draft.name, "$label \"$it\" não é uma data válida; ficou em branco"); null
                }
            }
            date(admissionColumn, "Data de admissão")?.let { if (draft.admission == null) draft.admission = it }
            date(monitoringColumn, "Data do monitoramento")?.let { if (draft.monitoring == null) { draft.monitoring = it; monitored += it } }
            val values = draft.answers.getOrPut(meta) { linkedMapOf() }
            val profile = if (meta == MonitoringMetas.careMeta) MonitoringProfiles.neonatal else profileOf(draft.unit ?: unit, competence)
            for ((col, question) in mappedByProfile.getValue(profile)) {
                val raw = row.at(col)?.text?.trim().orEmpty()
                if (raw.isEmpty()) continue
                if (question.type == "sn" && SameName.key(raw) in setOf("NAO SE APLICA", "N A", "NA")) { notApplicable++; continue }
                val value = normalize(raw, question)
                if (value == null) issues += ImportIssue(sheet, row.number, unit, draft.name, "\"$raw\" não é resposta válida para \"${question.text}\"${hint(question)}; ficou em branco")
                else values[question.key] = value
            }
        }
        if (notApplicable > 0) issues += ImportIssue(sheet, 0, null, null,
            "$notApplicable respostas NÃO SE APLICA em perguntas só SIM/NÃO ficaram em branco")
    }

    /** Liga cada coluna a uma pergunta. Na Meta 03 a segunda NOME/REGISTRO/DATA é do rótulo da infusão. */
    private fun mapQuestions(meta: String, columns: List<Pair<Int, String>>, questions: List<MonitoringQuestion>, used: Set<Int>, extraAliases: Map<String, List<String>> = emptyMap()): List<Pair<Int, MonitoringQuestion>> {
        val result = mutableListOf<Pair<Int, MonitoringQuestion>>()
        val taken = mutableSetOf<String>()
        val base = headers[meta].orEmpty()
        val aliases = base + extraAliases.mapValues { (key, titles) -> base[key].orEmpty() + titles }
        for ((col, key) in columns) {
            if (col in used) continue
            if (meta == "03" && key == "DATA") { questions.find { it.key == "r_data" }?.let { result += col to it; taken += it.key }; continue }
            if (meta == "03" && key in setOf("NOME", "REGISTRO")) {
                questions.find { it.key == if (key == "NOME") "r_nome" else "r_registro" }?.takeIf { it.key !in taken }?.let { result += col to it; taken += it.key }
                continue
            }
            val question = questions.filter { it.key !in taken }.let { open ->
                open.firstOrNull { q -> aliases[q.key].orEmpty().any { key == it } }
                    ?: open.firstOrNull { q -> SameName.key(q.text) == key }
                    ?: open.firstOrNull { q -> aliases[q.key].orEmpty().any { key.startsWith(it) } }
            } ?: continue
            result += col to question; taken += question.key
        }
        return result
    }

    private fun readHygiene(sheet: String, columns: List<Pair<Int, String>>, body: List<ImportRow>, issues: MutableList<ImportIssue>, people: MutableList<String>, monitored: MutableList<LocalDate>): List<ImportedHygiene> {
        fun col(prefix: String) = columns.firstOrNull { it.second.startsWith(prefix) }?.first
        val unitColumn = col("UNIDADE")!!
        val moments = momentHeaders.mapNotNull { (moment, prefix) -> col(prefix)?.let { it to moment } }
        val result = mutableListOf<ImportedHygiene>()
        for (row in body) {
            val unit = row.at(unitColumn)?.text?.trim().orEmpty()
            val professionalRaw = row.at(col("PROFISSIONAL"))?.text?.trim().orEmpty()
            val observed = moments.mapNotNull { (c, moment) -> row.at(c)?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { moment to it } }
            if (unit.isEmpty() && professionalRaw.isEmpty() && observed.isEmpty()) continue
            if (unit.isEmpty()) { issues += ImportIssue(sheet, row.number, null, null, "Observação sem unidade; não entrou", true); continue }
            row.at(col("RESPONSAVEL"))?.text?.trim()?.takeIf { it.isNotEmpty() }?.let(people::add)
            val date = row.at(col("DATA"))?.date?.also(monitored::add)
            fun pick(raw: String, options: List<String>, label: String): String? {
                if (raw.isEmpty()) return null
                return option(raw, options) ?: null.also { issues += ImportIssue(sheet, row.number, unit, null, "\"$raw\" não é opção de $label; ficou em branco") }
            }
            val momentValues = observed.mapNotNull { (moment, raw) -> pick(raw, MonitoringMetas.actions, MonitoringMetas.momentLabels.getValue(moment).lowercase())?.let { moment to it } }.toMap()
            if (momentValues.isEmpty()) issues += ImportIssue(sheet, row.number, unit, null, "Observação sem nenhum momento preenchido; entra incompleta")
            result += ImportedHygiene(unit, row.number, date,
                pick(professionalRaw, MonitoringMetas.professionals, "categoria profissional"),
                pick(row.at(col("TURNO"))?.text?.trim().orEmpty(), MonitoringMetas.shifts, "turno"),
                pick(row.at(col("ADORNO"))?.text?.trim().orEmpty(), listOf("SIM", "NÃO"), "adorno"),
                pick(row.at(col("TECNICA"))?.text?.trim().orEmpty(), MonitoringMetas.techniques, "técnica"),
                momentValues)
        }
        return result
    }

    /** Resposta da planilha → resposta aceita pela pergunta (maiúsculas, acento e "N/A" não importam). */
    fun normalize(raw: String, question: MonitoringQuestion): String? {
        if (raw.startsWith("#")) return null
        return when (question.type) {
            "text" -> raw.take(4000)
            "list" -> option(raw, question.options)
            else -> when (SameName.key(raw)) {
                "SIM", "S" -> "SIM"
                "NAO", "N" -> "NÃO"
                "NAO SE APLICA", "N A", "NA" -> "NÃO SE APLICA"
                else -> null
            }?.takeIf(question::accepts)
        }
    }

    /** Opção igual ignorando acento e caixa; aceita um erro de digitação ("ENFERMAGEN"). */
    fun option(raw: String, options: List<String>): String? {
        val key = SameName.key(raw)
        options.firstOrNull { SameName.key(it) == key }?.let { return it }
        return options.filter { distance(SameName.key(it), key) <= 1 }.singleOrNull()?.takeIf { key.length >= 6 }
    }

    private fun hint(question: MonitoringQuestion) = when (question.type) {
        "sn" -> " (aceita só SIM ou NÃO)"
        "yn" -> " (aceita SIM, NÃO ou NÃO SE APLICA)"
        "list" -> " (opções: ${question.options.joinToString(", ")})"
        else -> ""
    }

    private fun competence(dates: List<LocalDate>, fileName: String): String? {
        dates.groupingBy { YearMonth.from(it) }.eachCount().maxByOrNull { it.value }?.key?.let { return it.toString() }
        val name = SameName.key(fileName)
        val month = months.indexOfFirst { Regex("\\b$it\\b").containsMatchIn(name) }.takeIf { it >= 0 } ?: return null
        val year = Regex("\\b(20\\d\\d)\\b").find(name)?.value?.toInt() ?: return null
        return YearMonth.of(year, month + 1).toString()
    }

    private fun parseDate(text: String): LocalDate? = dates.firstNotNullOfOrNull { runCatching { LocalDate.parse(text.trim(), it) }.getOrNull() }
    private fun br(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    private fun distance(a: String, b: String): Int {
        val row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var previous = row[0]; row[0] = i
            for (j in 1..b.length) { val temp = row[j]; row[j] = minOf(row[j] + 1, row[j - 1] + 1, previous + if (a[i - 1] == b[j - 1]) 0 else 1); previous = temp }
        }
        return row[b.length]
    }

    /**
     * Recarga de uma linha já gravada: o que a planilha traz vale (resposta diferente muda), mas branco na planilha nunca apaga
     * o que já está no sistema (preenchido antes ou editado na tela). [filled] = respostas que estavam em branco e ganharam valor.
     */
    data class Reload(val data: MonitoringEntryData, val filled: Int)
    fun reload(old: MonitoringEntryData, sheet: MonitoringEntryData): Reload {
        fun <K> overlay(before: Map<K, String>, after: Map<K, String>) = before + after.filterValues { it.isNotBlank() }
        val answers = (old.answers.keys + sheet.answers.keys).associateWith { meta -> overlay(old.answers[meta].orEmpty(), sheet.answers[meta].orEmpty()) }
        val merged = sheet.copy(
            name = sheet.name?.takeIf { it.isNotBlank() } ?: old.name, record = sheet.record?.takeIf { it.isNotBlank() } ?: old.record,
            bed = sheet.bed?.takeIf { it.isNotBlank() } ?: old.bed, admissionDate = sheet.admissionDate ?: old.admissionDate,
            monitoringDate = sheet.monitoringDate ?: old.monitoringDate, answers = answers, notApplicable = old.notApplicable + sheet.notApplicable,
            professional = sheet.professional ?: old.professional, shift = sheet.shift ?: old.shift, adornment = sheet.adornment ?: old.adornment,
            technique = sheet.technique ?: old.technique, moments = overlay(old.moments, sheet.moments),
        )
        val before = old.flattened(); val after = merged.flattened()
        val filled = after.count { (key, value) -> value != null && before[key] == null &&
            (key.startsWith("answers.") || key.startsWith("moments.") || key in setOf("professional", "shift", "adornment", "technique")) }
        return Reload(merged, filled)
    }

    /** Id estável: carregar a mesma planilha de novo atualiza o lançamento em vez de duplicar. */
    fun patientId(competence: String, sectorId: UUID, author: UUID, record: String): UUID = patientId(competence, sectorId, author.toString(), record)
    fun patientId(competence: String, sectorId: UUID, owner: String, record: String): UUID =
        UUID.nameUUIDFromBytes("monitoring-import|patient|$competence|$sectorId|$owner|$record".toByteArray())
    fun hygieneIds(competence: String, sectorId: UUID, author: UUID, observations: List<ImportedHygiene>): List<UUID> = hygieneIds(competence, sectorId, author.toString(), observations)
    fun hygieneIds(competence: String, sectorId: UUID, owner: String, observations: List<ImportedHygiene>): List<UUID> {
        val seen = mutableMapOf<String, Int>()
        return observations.map { item ->
            val occurrence = seen.merge(item.content(), 1, Int::plus)!!
            UUID.nameUUIDFromBytes("monitoring-import|hygiene|$competence|$sectorId|$owner|${item.content()}|$occurrence".toByteArray())
        }
    }
}

/**
 * Dono do lançamento que a planilha cria (defeito de 01/12/2026: a mesma planilha carregada com outro "quem lançou" duplicava os pacientes).
 *
 * A causa: o id estável do lançamento levava o id de QUEM CARREGOU, e quem carrega pode ser a pessoa errada na primeira vez ou outra
 * (gestora, administrador) na segunda. O dono passa a ser a pessoa que preencheu a planilha (a coluna RESPONSÁVEL, `person`), que não muda
 * de uma carga para a outra. Dois colaboradores que monitoraram o mesmo paciente continuam com dois lançamentos (donos diferentes).
 *
 * Ids já gravados não mudam: antes de criar, procura o lançamento com o id do dono novo, depois o id antigo de quem está carregando
 * (`author`) e o das pessoas que já criaram lançamentos desta unidade e mês com o mesmo primeiro nome da planilha. Sem pessoa na planilha,
 * vale o comportamento de sempre (o autor da carga).
 */
class ImportOwners(person: String?, private val author: UUID, existing: List<MonitoringEntry>) {
    private val personKey = person?.let(SameName::key)?.takeIf { it.isNotEmpty() }
    /** Dono dos lançamentos novos. */
    val primary: String = personKey?.let { "planilha:$it" } ?: author.toString()
    private val candidates: List<String> = buildList {
        add(primary); add(author.toString())
        if (personKey != null) {
            val first = personKey.substringBefore(' ')
            existing.map { it.createdBy }.distinctBy { it.id }.filter { SameName.key(it.name).substringBefore(' ') == first }.forEach { add(it.id.toString()) }
        }
    }.distinct()
    private val existingIds = existing.map { it.id }.toSet()

    fun patientId(competence: String, sectorId: UUID, record: String): UUID =
        candidates.map { MonitoringWorkbookImport.patientId(competence, sectorId, it, record) }.firstOrNull { it in existingIds }
            ?: MonitoringWorkbookImport.patientId(competence, sectorId, primary, record)
    fun hygieneIds(competence: String, sectorId: UUID, observations: List<ImportedHygiene>): List<UUID> {
        val byOwner = candidates.map { MonitoringWorkbookImport.hygieneIds(competence, sectorId, it, observations) }
        return observations.indices.map { i -> byOwner.map { it[i] }.firstOrNull { it in existingIds } ?: byOwner.first()[i] }
    }
}

/** Liga o nome da unidade escrito na planilha ("UTI PED", "EME. PED") à unidade cadastrada. */
object SectorNameMatcher {
    data class Match(val sectorId: UUID?, val sure: Boolean)
    fun match(source: String, sectors: List<Pair<UUID, String>>, aliases: Map<String, UUID>): Match {
        val key = SameName.key(source)
        aliases[key]?.let { id -> if (sectors.any { it.first == id }) return Match(id, true) }
        sectors.firstOrNull { SameName.key(it.second) == key }?.let { return Match(it.first, true) }
        val words = key.split(' ')
        fun covers(name: String) = SameName.key(name).split(' ').let { target -> words.all { word -> target.any { it.startsWith(word) } } }
        sectors.filter { covers(it.second) }.singleOrNull()?.let { return Match(it.first, true) }
        // Palavra que não existe em nenhuma unidade ("ENFERMARIA") fica de fora; o resultado é só sugestão.
        val partial = sectors.filter { sector -> val target = SameName.key(sector.second).split(' ')
            words.count { word -> target.any { it.startsWith(word) } }.let { it > 0 && it == words.count { word -> sectors.any { s -> SameName.key(s.second).split(' ').any { t -> t.startsWith(word) } } } } }
        return Match(partial.singleOrNull()?.first, false)
    }
}
