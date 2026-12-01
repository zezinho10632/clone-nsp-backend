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
/** `sheetMonth`/`sheetYear`: mês que a própria planilha diz ser (datas das notificações ou título do EVENTOS ADVERSOS); nulo se não dá para saber. */
data class ParsedSpreadsheet(val rows: List<SpreadsheetRow>, val sheetMonth: Int? = null, val sheetYear: Int? = null)
/** `kind` diz que tipo de problema é (MISSING_SHEET, MISSING_COLUMN, BAD_NUMBER, EMPTY, NOT_MONTHLY_SHEET...) para a tela sugerir o que fazer. */
class SpreadsheetValidationException(field: String, message: String, kind: String? = null) : DomainException("VALIDATION_ERROR", "Erro de validação",
    mapOf("fields" to listOf(listOfNotNull("field" to field, "message" to message, kind?.let { "kind" to it }).toMap())))
class SpreadsheetBadRequest : DomainException("BAD_REQUEST", "Dados ausentes ou inválidos no corpo da requisição")

object SpreadsheetMessages {
    const val NO_NOTIFICATIONS = "Nenhuma aba de notificações com o cabeçalho SETOR NOTIFICADOR foi encontrada."
    const val NO_SECTOR_COLUMN = "A aba de notificações não contém a coluna SETOR NOTIFICADOR."
    const val EMPTY_NOTIFICATIONS = "A planilha não contém linhas de notificação."
    const val EMPTY_INDICATORS = "As abas METAS/RISCO QUEDA/RISCO LP não contêm dados válidos."
    const val NO_ADVERSE_EVENTS = "Aba \"EVENTOS ADVERSOS\" não encontrada na planilha."
    const val EMPTY_ADVERSE_EVENTS = "A aba \"EVENTOS ADVERSOS\" não contém setores com dados válidos."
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
    fun parse(cells: SpreadsheetCells): ParsedSpreadsheet {
        val sheets = cells.sheets.mapKeys { SectorNames.aliasKey(it.key) }
        val sheetNames = cells.sheets.keys.associateBy { SectorNames.aliasKey(it) }
        val rowNumbers = cells.rowNumbers.mapKeys { SectorNames.aliasKey(it.key) }
        fun line(sheet: String, index: Int) = rowNumbers[sheet]?.getOrNull(index) ?: (index + 1)
        fun where(sheet: String, column: Int, index: Int) = "${sheetNames[sheet] ?: sheet}, linha ${line(sheet, index)}, coluna ${columnLetter(column)}"
        fun cell(sheet: String, column: Int, index: Int) = "${sheetNames[sheet] ?: sheet}!${columnLetter(column)}${line(sheet, index)}"
        val named = sheets["NOTIFICACOES"]
        val found = cells.sheets.keys.joinToString(", ").ifEmpty { "nenhuma" }
        val notificationSheet = named?.takeIf { it.firstOrNull()?.any { c -> SectorNames.aliasKey(c) == "SETOR NOTIFICADOR" } == true }
            ?: sheets.values.firstOrNull { it.firstOrNull()?.any { c -> SectorNames.aliasKey(c) == "SETOR NOTIFICADOR" } == true }
            ?: failMonthly(cells, if (named == null) "MISSING_SHEET" else "MISSING_COLUMN",
                if (named == null) "${SpreadsheetMessages.NO_NOTIFICATIONS} Abas encontradas: $found."
                else "${SpreadsheetMessages.NO_SECTOR_COLUMN} Aba ${sheetNames["NOTIFICACOES"]}, linha ${rowNumbers["NOTIFICACOES"]?.firstOrNull() ?: 1}.")
        val header = notificationSheet.first().map(SectorNames::aliasKey)
        val notificationKey = sheets.entries.first { it.value === notificationSheet }.key
        fun text(row: List<String>, column: String) = row.getOrNull(header.indexOf(column))?.trim()?.takeIf { it.isNotEmpty() }
        val notifications = notificationSheet.drop(1).mapIndexedNotNull { index, row ->
            text(row, "SETOR NOTIFICADOR")?.let { sector -> SpreadsheetRow(SpreadsheetBlock.NOTIFICATIONS, sector, emptyMap(),
                text(row, "SETOR NOTIFICADO"), text(row, "CATEGORIA DO PROFISSIONAL NOTIFICADOR"),
                text(row, "CLASSIFICACAO DO EVENTO"), text(row, "DESCRICAO DO EVENTO COMPLEMENTAR"),
                sheet = sheetNames[notificationKey] ?: notificationKey, line = line(notificationKey, index + 1)) }
        }
        if (notifications.isEmpty()) failMonthly(cells, "EMPTY", "${SpreadsheetMessages.EMPTY_NOTIFICATIONS} Confira a aba ${sheetNames[notificationKey] ?: notificationKey}: a partir da linha 2 a coluna SETOR NOTIFICADOR precisa ter o nome das unidades.")
        fun indicator(sheet: String, block: SpreadsheetBlock, columns: List<String>, numerator: Int? = null, denominator: Int? = null): List<SpreadsheetRow> =
            sheets[sheet].orEmpty().mapIndexedNotNull { index, row ->
                val sector = row.firstOrNull()?.trim().orEmpty()
                if (skip(sector)) null else {
                    val values = columns.mapIndexed { i, field -> field to percentage(row.getOrNull(i + 1).orEmpty(), where(sheet, i + 1, index)) }.toMap().toMutableMap()
                    if (numerator != null && denominator != null) values["assessedOnAdmission"] = ratio(row.getOrNull(numerator).orEmpty(), row.getOrNull(denominator).orEmpty(), where(sheet, numerator, index))
                    val sources = columns.mapIndexed { i, field -> field to cell(sheet, i + 1, index) }.toMap().toMutableMap()
                    if (numerator != null && denominator != null) sources["assessedOnAdmission"] = "${cell(sheet, numerator, index)} ÷ ${columnLetter(denominator)}${line(sheet, index)}"
                    SpreadsheetRow(block, sector, values, sources = sources, sheet = sheetNames[sheet] ?: sheet, line = line(sheet, index))
                }
            }
        val indicators = indicator("METAS", SpreadsheetBlock.COMPLIANCE, complianceFields) +
            indicator("RISCO QUEDA", SpreadsheetBlock.FALL_RISK, fallFields, 4, 5) +
            indicator("RISCO LP", SpreadsheetBlock.PRESSURE_INJURY, pressureFields, 7, 8)
        if (indicators.none { it.values.values.any { v -> v != null } })
            failMonthly(cells, "EMPTY", "${SpreadsheetMessages.EMPTY_INDICATORS} Confira se as abas METAS, RISCO QUEDA e RISCO LP têm números a partir da linha 2 (unidade na coluna A).")
        val adverseSheet = sheets["EVENTOS ADVERSOS"] ?: failMonthly(cells, "MISSING_SHEET", "${SpreadsheetMessages.NO_ADVERSE_EVENTS} Abas encontradas: $found.")
        // O app original pula as duas primeiras linhas (título "MÊS (ANO)" e cabeçalho). O modelo fictício
        // tem só o cabeçalho, então aqui a linha de título é reconhecida pelo conteúdo: só a primeira célula preenchida.
        val adverse = adverseSheet.mapIndexedNotNull { index, row ->
            val sector = row.firstOrNull()?.trim().orEmpty()
            val titleRow = index < 2 && row.drop(1).all { it.isBlank() }
            if (titleRow || skip(sector) || SectorNames.aliasKey(sector) in setOf("SETOR", "SETORES", "EVENTOS ADVERSOS")) null
            else SpreadsheetRow(SpreadsheetBlock.ADVERSE_EVENTS, sector, mapOf(
                "quantityCases" to count(row.getOrNull(1).orEmpty(), where("EVENTOS ADVERSOS", 1, index)),
                "quantityNotifications" to count(row.getOrNull(2).orEmpty(), where("EVENTOS ADVERSOS", 2, index))),
                sources = mapOf("quantityCases" to cell("EVENTOS ADVERSOS", 1, index), "quantityNotifications" to cell("EVENTOS ADVERSOS", 2, index)),
                sheet = sheetNames["EVENTOS ADVERSOS"], line = line("EVENTOS ADVERSOS", index))
        }
        if (adverse.none { it.values.values.any { v -> v != null } })
            failMonthly(cells, "EMPTY", "${SpreadsheetMessages.EMPTY_ADVERSE_EVENTS} Confira a aba ${sheetNames["EVENTOS ADVERSOS"]}: unidade na coluna A, casos na B e notificações na C.")
        val period = SheetPeriod.detect(notificationSheet, adverseSheet)
        return ParsedSpreadsheet(notifications + indicators + adverse, period?.first, period?.second)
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
