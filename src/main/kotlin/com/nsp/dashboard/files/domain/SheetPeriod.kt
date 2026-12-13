package com.nsp.dashboard.files.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Mês e ano que a própria planilha mensal diz ser: o mês em que cai a maioria das datas da aba de notificações
 * (coluna "DATA DA NOTIFICAÇÃO") ou, sem datas, o título "MÊS (ANO)" da aba EVENTOS ADVERSOS. Nulo se a planilha não diz.
 * Qualquer uma das duas abas pode faltar (carga modular): passe nulo.
 */
object SheetPeriod {
    private val months = listOf("JANEIRO", "FEVEREIRO", "MARCO", "ABRIL", "MAIO", "JUNHO", "JULHO", "AGOSTO", "SETEMBRO", "OUTUBRO", "NOVEMBRO", "DEZEMBRO")

    fun detect(notifications: List<List<String>>?, adverse: List<List<String>>?): Pair<Int, Int>? =
        notifications?.let(::fromDates) ?: adverse?.let(::fromTitle)

    fun fromDates(sheet: List<List<String>>): Pair<Int, Int>? {
        val header = sheet.firstOrNull()?.map(SectorNames::aliasKey) ?: return null
        val column = header.indexOfFirst { it.startsWith("DATA") && it.contains("NOTIFICA") }.takeIf { it >= 0 } ?: return null
        val dates = sheet.drop(1).mapNotNull { row -> date(row.getOrNull(column).orEmpty()) }
        if (dates.isEmpty()) return null
        val top = dates.groupingBy { it.year * 100 + it.monthValue }.eachCount().maxByOrNull { it.value } ?: return null
        // Só vale quando a maioria clara das datas está num mês (evita acusar mês errado por causa de uma data solta).
        if (top.value * 2 <= dates.size) return null
        return (top.key % 100) to (top.key / 100)
    }

    fun fromTitle(sheet: List<List<String>>): Pair<Int, Int>? {
        val title = sheet.firstOrNull()?.firstOrNull()?.let(SectorNames::aliasKey) ?: return null
        val month = months.indexOfFirst { title.startsWith(it) }.takeIf { it >= 0 } ?: return null
        val year = Regex("20\\d{2}").find(title)?.value?.toInt() ?: return null
        return (month + 1) to year
    }

    /** Número de série do Excel ("45901.0"), "dd/MM/aaaa" ou "aaaa-MM-dd". */
    fun date(value: String): LocalDate? {
        val text = value.trim()
        if (text.isEmpty()) return null
        text.toDoubleOrNull()?.let { serial -> return if (serial in 20000.0..80000.0) LocalDate.of(1899, 12, 30).plusDays(serial.toLong()) else null }
        return runCatching { LocalDate.parse(text.take(10), DateTimeFormatter.ofPattern("dd/MM/uuuu")) }.getOrNull()
            ?: runCatching { LocalDate.parse(text.take(10)) }.getOrNull()
    }
}
