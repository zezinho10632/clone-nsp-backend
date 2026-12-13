package com.nsp.dashboard.files.domain

import com.nsp.dashboard.shared.domain.DomainException
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

/** `rowNumbers`: número da linha no Excel (1 = primeira) de cada linha lida, quando o leitor conhece; serve só para a revisão. */
data class SpreadsheetCells(val sheets: Map<String, List<List<String>>>, val rowNumbers: Map<String, List<Int>> = emptyMap())
enum class SpreadsheetBlock { NOTIFICATIONS, COMPLIANCE, FALL_RISK, PRESSURE_INJURY, ADVERSE_EVENTS }
data class SpreadsheetRow(val block: SpreadsheetBlock, val sector: String, val values: Map<String, Double?>,
    val notifiedSector: String? = null, val category: String? = null, val classification: String? = null, val description: String? = null,
    /** De onde saiu cada valor: campo → "ABA!B12" (aba como escrita na planilha). */
    val sources: Map<String, String> = emptyMap(), val sheet: String? = null, val line: Int? = null)
/** Erro de conteúdo de um bloco (número inválido, coluna que falta...): guardado na leitura e só lançado se o bloco entrar na carga. */
data class SpreadsheetBlockProblem(val block: SpreadsheetBlock, val field: String, val message: String, val kind: String?)
/**
 * `sheetMonth`/`sheetYear`: mês que a própria planilha diz ser (datas das notificações ou título do EVENTOS ADVERSOS); nulo se não dá para saber.
 * `available`: blocos (abas) com dado no arquivo, na ordem do enum, inclusive os que têm problema (`problems`). A carga é modular (13/12/2026):
 * cada aba é opcional e quem carrega escolhe quais entram (`selection`); as outras não entram na carga nem são tocadas no banco.
 */
data class ParsedSpreadsheet(val rows: List<SpreadsheetRow>, val sheetMonth: Int? = null, val sheetYear: Int? = null,
    val problems: List<SpreadsheetBlockProblem> = emptyList(),
    val available: List<SpreadsheetBlock> = SpreadsheetBlock.entries.filter { block -> rows.any { it.block == block } || problems.any { it.block == block } }) {
    /**
     * Blocos que entram na carga, na ordem do enum. Sem escolha (nula ou vazia): todos os que têm dado, e qualquer problema de bloco é lançado
     * (o primeiro na ordem do enum), como antes da carga modular. Com escolha: só os escolhidos que têm dado (escolhido sem dado é ignorado;
     * nenhum → recusa); problema de bloco escolhido é lançado, o de bloco não escolhido não impede nada. O erro lançado traz `block` e
     * `availableBlocks`, para a tela oferecer carregar sem a aba com problema.
     */
    fun selection(blocks: Set<SpreadsheetBlock>?): List<SpreadsheetBlock> {
        val chosen = if (blocks.isNullOrEmpty()) available else available.filter { it in blocks }.ifEmpty {
            throw SpreadsheetValidationException("blocks", SpreadsheetMessages.NO_SELECTED_DATA, "EMPTY_SELECTION", mapOf("availableBlocks" to available.map { it.name }))
        }
        problems.sortedBy { it.block.ordinal }.firstOrNull { it.block in chosen }?.let { problem ->
            throw SpreadsheetValidationException(problem.field, problem.message, problem.kind,
                mapOf("block" to problem.block.name, "availableBlocks" to available.map { it.name }))
        }
        return chosen
    }
    /** Só as linhas dos blocos escolhidos. */
    fun rowsOf(blocks: Collection<SpreadsheetBlock>): List<SpreadsheetRow> = rows.filter { it.block in blocks }
}
/**
 * `kind` diz que tipo de problema é (MISSING_COLUMN, BAD_NUMBER, EMPTY, EMPTY_SELECTION, NOTIFICATION_LIST...) para a tela sugerir o que fazer.
 * `extra` entra no mesmo item de `fields` (ex.: `block` e `availableBlocks` do problema de um bloco).
 */
class SpreadsheetValidationException(val field: String, val reason: String, val kind: String? = null, extra: Map<String, Any> = emptyMap()) : DomainException("VALIDATION_ERROR", "Erro de validação",
    mapOf("fields" to listOf(listOfNotNull("field" to field, "message" to reason, kind?.let { "kind" to it }).toMap() + extra)))
class SpreadsheetBadRequest : DomainException("BAD_REQUEST", "Dados ausentes ou inválidos no corpo da requisição")

object SpreadsheetMessages {
    const val NO_SECTOR_COLUMN = "Falta a coluna SETOR NOTIFICADOR"
    const val NO_DATA = "A planilha não tem dados em nenhuma das abas NOTIFICAÇÕES, METAS, RISCO QUEDA, RISCO LP ou EVENTOS ADVERSOS."
    const val NO_SELECTED_DATA = "Escolha ao menos uma aba que tenha dados na planilha."
    const val UNKNOWN_BLOCK = "Aba desconhecida:"
    const val IS_NOTIFICATION_LIST = "Este arquivo parece a lista de notificações do ano (tem a coluna MÊS), não a planilha do mês."
    const val READY = "Nenhuma pendência encontrada. A planilha está pronta para importação."
}

object SectorNames {
    fun aliasKey(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]+"), " ").trim()
    // Acentos são preservados no casamento com o cadastro, conforme o código recuperado.
    fun catalogKey(value: String): String = value.trim().lowercase(Locale.ROOT).replace(Regex("[-_/()\\s]"), "")
    fun canonical(value: String, aliases: Map<String, String>) = aliases[aliasKey(value)] ?: value.trim()
}

/** Interpreta posições e regras da planilha, independente do leitor OOXML. */
object SpreadsheetPolicy {
    val complianceFields = listOf("completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence",
        "fallRiskAssessmentAdmission", "fallRiskAssessment", "pressureInjuryRiskAssessmentAdmission", "pressureInjuryRiskAssessment")
    val fallFields = listOf("lowRisk", "mediumRisk", "highRisk")
    val pressureFields = listOf("notAssessed", "lowRisk", "moderateRisk", "mediumRisk", "highRisk", "veryHigh")
    fun fields(block: SpreadsheetBlock): List<String> = when (block) {
        SpreadsheetBlock.COMPLIANCE -> complianceFields
        SpreadsheetBlock.FALL_RISK -> fallFields + "assessedOnAdmission"
        SpreadsheetBlock.PRESSURE_INJURY -> pressureFields + "assessedOnAdmission"
        SpreadsheetBlock.ADVERSE_EVENTS -> listOf("quantityCases", "quantityNotifications")
        SpreadsheetBlock.NOTIFICATIONS -> emptyList()
    }
    /**
     * Leitura tolerante (13/12/2026): aba que não existe, ou que existe sem nenhuma linha de dado, é ignorada; METAS, RISCO QUEDA, RISCO LP,
     * EVENTOS ADVERSOS e as notificações são blocos independentes, lidos um a um. Erro de conteúdo de um bloco (coluna que falta, número inválido)
     * não é lançado aqui: vira `problems` e só recusa a carga se o bloco entrar (`ParsedSpreadsheet.selection`). Erros do arquivo continuam
     * lançados: nenhum bloco com dado (bloco com problema conta como com dado) e lista do ano.
     */
    fun parse(cells: SpreadsheetCells): ParsedSpreadsheet {
        val sheets = cells.sheets.mapKeys { SectorNames.aliasKey(it.key) }
        val sheetNames = cells.sheets.keys.associateBy { SectorNames.aliasKey(it) }
        val rowNumbers = cells.rowNumbers.mapKeys { SectorNames.aliasKey(it.key) }
        fun line(sheet: String, index: Int) = rowNumbers[sheet]?.getOrNull(index) ?: (index + 1)
        fun where(sheet: String, column: Int, index: Int) = "${sheetNames[sheet] ?: sheet}, linha ${line(sheet, index)}, coluna ${columnLetter(column)}"
        fun cell(sheet: String, column: Int, index: Int) = "${sheetNames[sheet] ?: sheet}!${columnLetter(column)}${line(sheet, index)}"
        val found = cells.sheets.keys.joinToString(", ").ifEmpty { "nenhuma" }
        val problems = mutableListOf<SpreadsheetBlockProblem>()
        /** Lê um bloco; erro de conteúdo vira problema do bloco (o bloco fica sem linhas) em vez de recusar o arquivo. */
        fun guarded(block: SpreadsheetBlock, read: () -> List<SpreadsheetRow>): List<SpreadsheetRow> = try { read() }
            catch (ex: SpreadsheetValidationException) { problems.add(SpreadsheetBlockProblem(block, ex.field, ex.reason, ex.kind)); emptyList() }
        fun hasNotifierColumn(sheet: List<List<String>>) = sheet.firstOrNull()?.any { c -> SectorNames.aliasKey(c) == "SETOR NOTIFICADOR" } == true
        val named = sheets["NOTIFICACOES"]
        val notificationSheet = named?.takeIf(::hasNotifierColumn) ?: sheets.values.firstOrNull(::hasNotifierColumn)
        val notifications = guarded(SpreadsheetBlock.NOTIFICATIONS) {
            // A aba NOTIFICAÇÕES com linhas preenchidas mas sem a coluna chave é erro de formato, não aba vazia.
            if (notificationSheet == null && named != null && named.drop(1).any { row -> row.any { it.isNotBlank() } })
                fail("${SpreadsheetMessages.NO_SECTOR_COLUMN} na aba ${sheetNames["NOTIFICACOES"]} (linha dos títulos).", "MISSING_COLUMN")
            notificationSheet?.let { sheet ->
                val header = sheet.first().map(SectorNames::aliasKey)
                val key = sheets.entries.first { it.value === sheet }.key
                fun text(row: List<String>, column: String) = row.getOrNull(header.indexOf(column))?.trim()?.takeIf { it.isNotEmpty() }
                sheet.drop(1).mapIndexedNotNull { index, row ->
                    text(row, "SETOR NOTIFICADOR")?.let { sector -> SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector, emptyMap(),
                        text(row, "SETOR NOTIFICADO"), text(row, "CATEGORIA DO PROFISSIONAL NOTIFICADOR"),
                        text(row, "CLASSIFICACAO DO EVENTO"), text(row, "DESCRICAO DO EVENTO COMPLEMENTAR"),
                        sheet = sheetNames[key] ?: key, line = line(key, index + 1)) }
                }
            }.orEmpty()
        }
        // Bloco com dado: notificações com ao menos um SETOR NOTIFICADOR; os outros com ao menos um valor. Sem dado, o bloco fica de fora.
        fun withData(rows: List<SpreadsheetRow>) = rows.takeIf { it.any { row -> row.values.values.any { v -> v != null } } }.orEmpty()
        fun indicator(sheet: String, block: SpreadsheetBlock, columns: List<String>, numerator: Int? = null, denominator: Int? = null): List<SpreadsheetRow> = guarded(block) {
            withData(sheets[sheet].orEmpty().mapIndexedNotNull { index, row ->
                val sector = row.firstOrNull()?.trim().orEmpty()
                if (skip(sector)) null else {
                    val values = columns.mapIndexed { i, field -> field to percentage(row.getOrNull(i + 1).orEmpty(), where(sheet, i + 1, index)) }.toMap().toMutableMap()
                    if (numerator != null && denominator != null) values["assessedOnAdmission"] = ratio(row.getOrNull(numerator).orEmpty(), row.getOrNull(denominator).orEmpty(), where(sheet, numerator, index))
                    val sources = columns.mapIndexed { i, field -> field to cell(sheet, i + 1, index) }.toMap().toMutableMap()
                    if (numerator != null && denominator != null) sources["assessedOnAdmission"] = "${cell(sheet, numerator, index)} ÷ ${columnLetter(denominator)}${line(sheet, index)}"
                    SpreadsheetRow(block, sector, values, sources = sources, sheet = sheetNames[sheet] ?: sheet, line = line(sheet, index))
                }
            })
        }
        val adverseSheet = sheets["EVENTOS ADVERSOS"]
        // O app original pula as duas primeiras linhas (título "MÊS (ANO)" e cabeçalho). O modelo fictício
        // tem só o cabeçalho, então aqui a linha de título é reconhecida pelo conteúdo: só a primeira célula preenchida.
        val adverse = guarded(SpreadsheetBlock.ADVERSE_EVENTS) { withData(adverseSheet.orEmpty().mapIndexedNotNull { index, row ->
            val sector = row.firstOrNull()?.trim().orEmpty()
            val titleRow = index < 2 && row.drop(1).all { it.isBlank() }
            if (titleRow || skip(sector) || SectorNames.aliasKey(sector) in setOf("SETOR", "SETORES", "EVENTOS ADVERSOS")) null
            else SpreadsheetRow(SpreadsheetBlock.ADVERSE_EVENTS, sector, mapOf(
                "quantityCases" to count(row.getOrNull(1).orEmpty(), where("EVENTOS ADVERSOS", 1, index)),
                "quantityNotifications" to count(row.getOrNull(2).orEmpty(), where("EVENTOS ADVERSOS", 2, index))),
                sources = mapOf("quantityCases" to cell("EVENTOS ADVERSOS", 1, index), "quantityNotifications" to cell("EVENTOS ADVERSOS", 2, index)),
                sheet = sheetNames["EVENTOS ADVERSOS"], line = line("EVENTOS ADVERSOS", index))
        }) }
        val rows = notifications + indicator("METAS", SpreadsheetBlock.COMPLIANCE, complianceFields) +
            indicator("RISCO QUEDA", SpreadsheetBlock.FALL_RISK, fallFields, 4, 5) +
            indicator("RISCO LP", SpreadsheetBlock.PRESSURE_INJURY, pressureFields, 7, 8) + adverse
        val parsed = ParsedSpreadsheet(rows, problems = problems.sortedBy { it.block.ordinal })
        if (parsed.available.isEmpty()) failMonthly(cells, "EMPTY", "${SpreadsheetMessages.NO_DATA} Abas encontradas: $found.")
        // A lista do ano pode ter a coluna SETOR NOTIFICADOR: sozinha, sem nenhum outro bloco, é ela e não a planilha do mês.
        if (parsed.available == listOf(SpreadsheetBlock.NOTIFICATIONS) && NotificationListPolicy.looksLikeList(cells))
            fail(SpreadsheetMessages.IS_NOTIFICATION_LIST, "NOTIFICATION_LIST")
        val period = SheetPeriod.detect(notificationSheet, adverseSheet)
        return parsed.copy(sheetMonth = period?.first, sheetYear = period?.second)
    }
    /** 0 → A, 25 → Z, 26 → AA. */
    fun columnLetter(index: Int): String = if (index < 26) ('A' + index).toString() else columnLetter(index / 26 - 1) + ('A' + index % 26)
    private fun skip(value: String): Boolean = SectorNames.aliasKey(value).let { it.isEmpty() || it in setOf("UNIDADE", "TOTAL", "SETOR", "SETOR NOTIFICADOR") || it.contains("SETORES") }
    private fun fail(message: String, kind: String? = null): Nothing = throw SpreadsheetValidationException("file", message, kind)
    /** Falha da planilha mensal; se o arquivo é na verdade a lista de notificações do ano, diz isso em vez de falar de abas. */
    private fun failMonthly(cells: SpreadsheetCells, kind: String, message: String): Nothing =
        if (NotificationListPolicy.looksLikeList(cells)) fail(SpreadsheetMessages.IS_NOTIFICATION_LIST, "NOTIFICATION_LIST") else fail(message, kind)
    fun number(value: String, field: String): Double? {
        val raw = value.trim().removeSuffix("%").replace(',', '.')
        if (raw in setOf("", "-", "—")) return null
        val v = raw.toDoubleOrNull()
        if (v == null || !v.isFinite()) throw SpreadsheetValidationException(field, "$field: o valor \"${value.trim().take(30)}\" não é um número.", "BAD_NUMBER")
        if (v < 0) throw SpreadsheetValidationException(field, "$field: o valor \"${value.trim().take(30)}\" é negativo; use 0 ou mais.", "BAD_NUMBER")
        return v
    }
    fun round(value: Double) = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    fun percentage(value: String, field: String): Double? = number(value, field)?.let {
        val v = round(if (it <= 1 && !value.trim().endsWith('%')) it * 100 else it)
        if (v > 100) throw SpreadsheetValidationException(field, "$field: o valor \"${value.trim().take(30)}\" passa de 100%.", "BAD_NUMBER")
        v
    }
    fun ratio(numerator: String, denominator: String, field: String): Double? {
        val n = number(numerator, field); val d = number(denominator, field)
        if (n == null || d == null || d == 0.0) return null
        val result = round(n / d * 100)
        if (result > 100) throw SpreadsheetValidationException(field, "$field: o numerador é maior que o total (passa de 100%).", "BAD_NUMBER")
        return result
    }
    fun count(value: String, field: String): Double? = number(value, field)?.also {
        if (it > Int.MAX_VALUE || it % 1 != 0.0) throw SpreadsheetValidationException(field, "$field: o valor \"${value.trim().take(30)}\" precisa ser um número inteiro.", "BAD_NUMBER")
    }
}
