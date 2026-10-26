package com.nsp.dashboard.files.usecase.query

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.ExistingSpreadsheetRecordsPort
import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import com.nsp.dashboard.organization.domain.PeriodStatus
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.SameName
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

/** Escolhas da pessoa: nome na planilha → id do cadastro ou "skip" (não carregar / não entra). */
data class NotificationListChoices(val year: Int? = null, val units: Map<String, String> = emptyMap(), val categories: Map<String, String> = emptyMap(),
    val classifications: Map<String, String> = emptyMap(), val descriptions: Boolean? = null)
data class NotificationListInput(val list: NotificationList, val fileName: String, val choices: NotificationListChoices = NotificationListChoices())
data class ListUnit(val source: String, val rows: Int, val sector: CatalogOption?, val chosen: Boolean, val skip: Boolean,
    val candidates: List<CatalogOption>, val hint: CatalogOption?, val months: Map<Int, Int>, val self: Int, val currentTotal: Int?, val currentMonths: Int)
data class ListName(val source: String, val rows: Int, val target: CatalogOption?, val chosen: Boolean, val skip: Boolean, val suggestions: List<CatalogOption>)
data class NotificationListPreview(
    val fileName: String, val sheet: String, val year: Int?, val detectedYear: Int?, val months: List<Int>, val rows: Int,
    val units: List<ListUnit>, val categories: List<ListName>, val classifications: List<ListName>,
    val descriptions: Int, val descriptionExamples: List<String>, val loadDescriptions: Boolean?, val selfNotifications: Boolean,
    /** Notificações das unidades escolhidas e linhas de detalhamento que a carga substitui nesses meses. */
    val toLoad: Int, val replacedRows: Int, val problems: List<String>, val warnings: List<String>,
    val sectors: List<CatalogOption>, val categoryCatalog: List<CatalogOption>, val classificationCatalog: List<CatalogOption>,
    val inputs: Map<NotificationKind, List<NotificationInput>> = emptyMap(), val periodIds: List<UUID> = emptyList(),
)

/**
 * Prévia da lista de notificações (uma linha por notificação): agrupa por unidade notificada e mês e monta os mesmos
 * lançamentos da planilha mensal (total, auto-notificação, classificação, categoria e, se a pessoa quiser, descrição).
 * Nada é escolhido no chute: unidade, classificação ou categoria sem par certo vira pendência até a pessoa decidir.
 */
@Component
class PreviewNotificationListQuery(private val organization: OrganizationLookupPort, private val aliases: SectorAliasesPort,
    private val existing: ExistingSpreadsheetRecordsPort) {
    @Transactional(readOnly = true)
    fun execute(input: NotificationListInput): NotificationListPreview {
        val list = input.list; val choices = input.choices
        val problems = mutableListOf<String>(); val warnings = mutableListOf<String>()
        val sectors = organization.listSectors().filter { it.active }.map { CatalogOption(it.id, it.name) }.sortedBy { it.name }
        val categoryCatalog = organization.listProfessionalCategories().filter { it.active }.map { CatalogOption(it.id, it.name) }.sortedBy { it.name }
        val classificationCatalog = organization.listClassifications().filter { it.active }.map { CatalogOption(it.id, it.name) }.sortedBy { it.name }
        val year = choices.year ?: list.year
        if (year == null || year !in 2000..2100) problems += "Falta o ano das notificações: a planilha não diz."

        fun <T> choice(map: Map<String, String>, source: String, catalog: List<CatalogOption>, auto: () -> T?, wrap: (CatalogOption?, Boolean, Boolean) -> T): T? {
            val said = map.entries.firstOrNull { SameName.key(it.key) == SameName.key(source) }?.value ?: return auto()
            if (said == "skip") return wrap(null, true, true)
            val option = catalog.firstOrNull { it.id.toString() == said }
            if (option == null) { problems += "Escolha inválida para \"$source\"."; return auto() }
            return wrap(option, true, false)
        }

        // Unidades: grafias do mesmo nome ("UTI ONCOHEMATO" e "UTI Oncohemato") viram uma linha, com a grafia mais usada.
        val withUnit = list.rows.filter { it.notified != null }
        val withoutUnit = list.rows.size - withUnit.size
        if (withoutUnit > 0) warnings += "$withoutUnit ${if (withoutUnit == 1) "linha sem setor notificado não entra" else "linhas sem setor notificado não entram"}."
        if (list.invalidMonthLines.isNotEmpty()) warnings += "${list.invalidMonthLines.size} linha(s) com mês que não reconheci não entram (linhas ${list.invalidMonthLines.take(10).joinToString()})."
        fun spelling(values: List<String>) = values.groupingBy { it }.eachCount().entries.sortedWith(compareBy({ -it.value }, { it.key })).first().key
        val byUnit = withUnit.groupBy { SameName.key(it.notified!!) }
        val aliasMap = aliases.aliases()
        data class Resolved(val source: String, val rows: List<NotificationListRow>, val sector: CatalogOption?, val chosen: Boolean, val skip: Boolean, val match: UnitMatch)
        val units = byUnit.values.map { rows ->
            val source = spelling(rows.map { it.notified!! })
            val match = NotificationListPolicy.matchUnit(source, sectors, aliasMap)
            choice(choices.units, source, sectors, { Resolved(source, rows, match.sector, false, false, match) }) { option, chosen, skip -> Resolved(source, rows, option, chosen, skip, match) }!!
        }.sortedWith(compareBy({ -it.rows.size }, { it.source }))
        units.filter { it.sector == null && !it.skip }.forEach { unit ->
            val options = unit.match.candidates.joinToString(" ou ") { it.name }
            problems += buildString {
                append("Falta escolher a unidade do sistema para \"${unit.source}\" (${unit.rows.size} notificações).")
                if (unit.match.hint != null) append(" Pela regra do sistema antigo, \"ENFERMARIA ${unit.source}\" é a ${unit.match.hint.name}")
                if (unit.match.hint != null && unit.match.candidates.size > 1) append("; o sistema tem também ${unit.match.candidates.filter { it != unit.match.hint }.joinToString(" e ") { it.name }}")
                if (unit.match.hint != null) append(".") else if (options.isNotEmpty()) append(" Pode ser $options.")
            }
        }
        // O mesmo setor que notificou e recebeu é auto-notificação, como na planilha mensal do sistema antigo.
        val unitSector = units.associate { SameName.key(it.source) to it.sector?.takeUnless { _ -> it.skip } }
        val notifierCache = mutableMapOf<String, UUID?>()
        fun notifierSector(name: String) = notifierCache.getOrPut(SameName.key(name)) {
            if (SameName.key(name) in unitSector) unitSector[SameName.key(name)]?.id else NotificationListPolicy.matchUnit(name, sectors, aliasMap).sector?.id
        }

        fun names(read: (NotificationListRow) -> String?, catalog: List<CatalogOption>, chosen: Map<String, String>, label: String): List<ListName> {
            val loaded = units.filter { it.sector != null && !it.skip }.flatMap { it.rows }
            val absent = loaded.count { read(it) == null }
            if (absent > 0) warnings += "$absent ${if (absent == 1) "notificação sem $label entra" else "notificações sem $label entram"} no total, mas não no gráfico de ${label}s."
            return loaded.filter { read(it) != null }.groupBy { SameName.key(read(it)!!) }.values.map { rows ->
                val source = spelling(rows.map { read(it)!!.trim() })
                val match = NotificationListPolicy.matchName(source, catalog)
                choice(chosen, source, catalog, { ListName(source, rows.size, match.target, false, false, match.suggestions) }) { option, isChosen, skip ->
                    ListName(source, rows.size, option, isChosen, skip, match.suggestions) }!!
            }.sortedWith(compareBy({ -it.rows }, { it.source }))
        }
        val categories = names({ it.category }, categoryCatalog, choices.categories, "categoria")
        val classifications = names({ it.classification }, classificationCatalog, choices.classifications, "classificação")
        for ((items, label) in listOf(categories to "categoria", classifications to "classificação")) items.filter { it.target == null && !it.skip }.forEach {
            problems += "A $label \"${it.source}\" (${it.rows} notificações) não está no cadastro: escolha uma${if (it.suggestions.isEmpty()) "" else " (parecida: ${it.suggestions.joinToString(" ou ") { s -> s.name }})"} ou deixe de fora."
        }

        val loaded = units.filter { it.sector != null && !it.skip }
        val descriptionGroups = loaded.flatMap { it.rows }.mapNotNull { it.description?.trim()?.takeIf(String::isNotEmpty) }.groupBy(SameName::key)
        val loadDescriptions = if (descriptionGroups.isEmpty()) false else choices.descriptions
        if (loadDescriptions == null) problems += "Falta dizer se as descrições entram: são ${descriptionGroups.size} descrições diferentes (ex.: ${descriptionGroups.values.sortedByDescending { it.size }.take(2).joinToString(" e ") { "\"${spelling(it)}\"" }})."
        if (units.isNotEmpty() && loaded.isEmpty()) problems += "Nenhuma unidade escolhida para carregar."

        val inputs = linkedMapOf<NotificationKind, MutableList<NotificationInput>>()
        val periodIds = mutableListOf<UUID>()
        val currentTotals = mutableMapOf<UUID, Pair<Int, Int>>()
        if (year != null && year in 2000..2100) {
            val periods = organization.listPeriods(listOf(year)).associateBy { it.sector.id to it.month }
            val categoryOf = categories.associate { SameName.key(it.source) to it.target?.takeUnless { _ -> it.skip } }
            val classificationOf = classifications.associate { SameName.key(it.source) to it.target?.takeUnless { _ -> it.skip } }
            // Duas grafias da planilha podem apontar para a mesma unidade: os lançamentos somam.
            for ((sector, rows) in loaded.groupBy { it.sector!! }.mapValues { (_, list) -> list.flatMap { it.rows } }) {
                val unitPeriods = mutableListOf<UUID>()
                for (month in list.months) {
                    val period = periods[sector.id to month]
                    if (period == null) { problems += "A unidade ${sector.name} não tem o período ${"%02d".format(month)}/$year cadastrado."; continue }
                    if (period.status == PeriodStatus.CLOSED) { problems += "O período ${"%02d".format(month)}/$year da unidade ${sector.name} está fechado."; continue }
                    unitPeriods += period.id
                    val monthRows = rows.filter { it.month == month }
                    fun add(kind: NotificationKind, values: Map<String, Any>) = inputs.getOrPut(kind) { mutableListOf() }.add(NotificationInput(sector.id, period.id, values = values))
                    // Mês da lista sem nenhuma linha da unidade: a lista é completa, então são zero notificações.
                    add(NotificationKind.TOTAL, mapOf("totalQuantity" to monthRows.size))
                    if (list.hasNotifier) {
                        val self = monthRows.count { row -> row.notifier?.let(::notifierSector) == sector.id }
                        val percentage = if (monthRows.isEmpty()) 0.0 else BigDecimal.valueOf(self * 100.0 / monthRows.size).setScale(1, RoundingMode.HALF_UP).toDouble()
                        add(NotificationKind.SELF, mapOf("notificationQuantity" to self, "notificationPercentage" to percentage))
                    }
                    monthRows.mapNotNull { row -> row.classification?.let { classificationOf[SameName.key(it)] } }.groupingBy { it }.eachCount()
                        .forEach { (option, count) -> add(NotificationKind.CLASSIFICATION, mapOf("classificationId" to option.id, "quantity" to count)) }
                    monthRows.mapNotNull { row -> row.category?.let { categoryOf[SameName.key(it)] } }.groupingBy { it }.eachCount()
                        .forEach { (option, count) -> add(NotificationKind.PROFESSIONAL_CATEGORY, mapOf("professionalCategoryId" to option.id, "quantity" to count)) }
                    if (loadDescriptions == true) monthRows.mapNotNull { it.description?.trim()?.takeIf(String::isNotEmpty) }.groupBy(SameName::key)
                        .forEach { (_, spellings) -> add(NotificationKind.DESCRIPTION, mapOf("description" to spelling(spellings), "descriptionQuantity" to spellings.size)) }
                }
                val totals = existing.notificationTotals(unitPeriods)
                currentTotals[sector.id] = totals.values.sum() to totals.size
                periodIds += unitPeriods
            }
        }
        return NotificationListPreview(input.fileName, list.sheet, year, list.year, list.months, list.rows.size,
            units.map { unit ->
                val current = unit.sector?.let { currentTotals[it.id] }
                ListUnit(unit.source, unit.rows.size, unit.sector, unit.chosen, unit.skip, unit.match.candidates, unit.match.hint,
                    unit.rows.groupingBy { it.month }.eachCount().toSortedMap(),
                    if (list.hasNotifier && unit.sector != null) unit.rows.count { row -> row.notifier?.let(::notifierSector) == unit.sector.id } else 0,
                    current?.first?.takeIf { current.second > 0 }, current?.second ?: 0)
            },
            categories, classifications, descriptionGroups.size, descriptionGroups.values.sortedByDescending { it.size }.take(5).map(::spelling),
            loadDescriptions, list.hasNotifier, loaded.sumOf { it.rows.size }, existing.breakdownRows(periodIds, loadDescriptions == true),
            problems.distinct(), warnings.distinct(), sectors, categoryCatalog, classificationCatalog, inputs, periodIds.distinct())
    }
}
