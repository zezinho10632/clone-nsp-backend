package com.nsp.dashboard.files.domain

import com.nsp.dashboard.shared.domain.DomainException
import com.nsp.dashboard.shared.domain.SameName
import java.util.UUID

/**
 * Lista de notificações do NQSP: uma linha por notificação, com a coluna MÊS (ex.: "NOTIFICAÇÃO 2025.xlsx", jan–set/2025).
 * Pedido do usuário (26/10/2026): o assistente tem que conseguir carregar essa planilha. Diferente da planilha mensal, ela
 * traz vários meses numa aba só e nenhuma aba de metas ou de eventos adversos.
 */
data class NotificationListRow(val month: Int, val notified: String?, val notifier: String?, val classification: String?,
    val category: String?, val description: String?, val line: Int)
data class NotificationList(val sheet: String, val year: Int?, val rows: List<NotificationListRow>, val invalidMonthLines: List<Int>,
    val hasNotifier: Boolean, val hasDescription: Boolean) {
    val months: List<Int> get() = rows.map { it.month }.distinct().sorted()
}
class NotANotificationListException : DomainException("NOT_NOTIFICATION_LIST", NotificationListPolicy.NOT_A_LIST)

data class CatalogOption(val id: UUID, val name: String)
/** `sector` resolvido sem dúvida; senão `candidates` (unidades que começam igual) e `hint` (regra do sistema antigo). */
data class UnitMatch(val sector: CatalogOption?, val candidates: List<CatalogOption>, val hint: CatalogOption?)
data class NameMatch(val target: CatalogOption?, val suggestions: List<CatalogOption>)

object NotificationListPolicy {
    const val NOT_A_LIST = "Esta planilha não é uma lista de notificações: falta uma aba com as colunas MÊS, SETOR NOTIFICADO (ou NOTIFICAÇÃO RECEBIDA) e CLASSIFICAÇÃO DO EVENTO."
    private val monthNames = listOf("JAN", "FEV", "MAR", "ABR", "MAI", "JUN", "JUL", "AGO", "SET", "OUT", "NOV", "DEZ")

    private fun isMonth(key: String) = key == "MES" || key.startsWith("MES ")
    // "NOTIFICAÇÃO RECEBIDAS" é como a planilha de 2025 chama o setor notificado.
    private fun isNotified(key: String) = key == "SETOR NOTIFICADO" || key.startsWith("SETOR NOTIFICADO ") || (key.startsWith("NOTIFICAC") && "RECEBID" in key)
    private fun isNotifier(key: String) = key == "SETOR NOTIFICADOR" || key.startsWith("SETOR NOTIFICADOR ")
    private fun isClassification(key: String) = key.startsWith("CLASSIFICACAO")
    private fun isCategory(key: String) = key.startsWith("CATEGORIA")
    private fun isDescription(key: String) = key.startsWith("DESCRICAO")

    /** O arquivo tem a forma de lista de notificações do ano (aba com MÊS, setor notificado e classificação)? */
    fun looksLikeList(cells: SpreadsheetCells): Boolean = runCatching { parse(cells, "") }.isSuccess

    fun parse(cells: SpreadsheetCells, fileName: String): NotificationList {
        for ((sheet, rows) in cells.sheets) {
            val headerIndex = rows.take(5).indexOfFirst { row ->
                val keys = row.map(SectorNames::aliasKey)
                keys.any(::isMonth) && keys.any(::isNotified) && keys.any(::isClassification)
            }
            if (headerIndex < 0) continue
            val header = rows[headerIndex].map(SectorNames::aliasKey)
            fun column(test: (String) -> Boolean) = header.indexOfFirst(test).takeIf { it >= 0 }
            val month = column(::isMonth)!!; val notified = column(::isNotified)!!; val classification = column(::isClassification)!!
            val notifier = column(::isNotifier); val category = column(::isCategory); val description = column(::isDescription)
            val lines = cells.rowNumbers[sheet]
            val invalid = mutableListOf<Int>()
            val parsed = rows.drop(headerIndex + 1).mapIndexedNotNull { index, row ->
                fun text(column: Int?) = column?.let { row.getOrNull(it)?.trim()?.takeIf(String::isNotEmpty) }
                if (row.all { it.isBlank() }) return@mapIndexedNotNull null
                val line = lines?.getOrNull(headerIndex + 1 + index) ?: (headerIndex + 2 + index)
                val m = month(text(month))
                if (m == null) { invalid += line; return@mapIndexedNotNull null }
                NotificationListRow(m, text(notified), text(notifier), text(classification), text(category), text(description), line)
            }
            if (parsed.isEmpty()) throw SpreadsheetValidationException("file", "A lista de notificações não tem linhas com o mês preenchido.")
            return NotificationList(sheet, year(fileName, sheet), parsed, invalid, notifier != null, description != null)
        }
        throw NotANotificationListException()
    }

    /** "JAN", "Janeiro", "março" ou o número do mês (o leitor devolve "3.0"). */
    fun month(value: String?): Int? {
        if (value == null) return null
        value.replace(',', '.').toDoubleOrNull()?.let { number -> return number.toInt().takeIf { it.toDouble() == number && it in 1..12 } }
        val key = SectorNames.aliasKey(value)
        return monthNames.indexOf(key.take(3)).takeIf { it >= 0 && key.length >= 3 }?.plus(1)
    }

    /** Ano no nome do arquivo ou da aba ("NOTIFICAÇÃO 2025.xlsx"); sem ano, ou com dois anos diferentes, a pessoa diz. */
    fun year(fileName: String, sheet: String): Int? =
        Regex("(?<!\\d)(20\\d{2})(?!\\d)").findAll("$fileName $sheet").map { it.value.toInt() }.distinct().toList().singleOrNull()

    /**
     * Unidade do cadastro para o nome da planilha: nome igual (com os apelidos da planilha mensal), ou a única unidade que
     * começa igual ("4 A" → "4A ONCOHEMATO"). Quando mais de uma começa igual ("2 A": 2A - GASTRO e 2A ONCOHEMATO), não
     * escolhe: devolve as candidatas e, como dica, a regra do sistema antigo ("ENFERMARIA 2 A" era a 2A - HEMATO).
     */
    fun matchUnit(name: String, catalog: List<CatalogOption>, aliases: Map<String, String>): UnitMatch {
        val byKey = catalog.groupBy { SectorNames.catalogKey(it.name) }
        fun exact(text: String) = byKey[SectorNames.catalogKey(SectorNames.canonical(text, aliases))]?.singleOrNull()
            ?: catalog.filter { SameName.key(it.name) == SameName.key(text) }.singleOrNull()
        exact(name)?.let { return UnitMatch(it, listOf(it), null) }
        val prefix = SectorNames.catalogKey(name)
        val candidates = if (prefix.length < 2) emptyList() else catalog.filter { SectorNames.catalogKey(it.name).startsWith(prefix) }
        if (candidates.size == 1) return UnitMatch(candidates.single(), candidates, null)
        return UnitMatch(null, candidates, exact("ENFERMARIA $name"))
    }

    /** Classificação ou categoria do cadastro com o mesmo nome; senão, sugestões parecidas para a pessoa escolher. */
    fun matchName(name: String, catalog: List<CatalogOption>): NameMatch {
        val key = SameName.key(name)
        catalog.filter { SectorNames.catalogKey(it.name) == SectorNames.catalogKey(name) }.singleOrNull()?.let { return NameMatch(it, emptyList()) }
        catalog.filter { SameName.key(it.name) == key }.singleOrNull()?.let { return NameMatch(it, emptyList()) }
        val suggestions = catalog.filter { option ->
            val other = SameName.key(option.name)
            other.startsWith("$key ") || key.startsWith("$other ") || distance(key, other) <= 2
        }
        return NameMatch(null, suggestions)
    }

    private fun distance(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1); current[0] = i
            for (j in 1..b.length) current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            previous = current
        }
        return previous[b.length]
    }
}
