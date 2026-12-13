package com.nsp.dashboard.files.usecase.query

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.SectorAliasesPort
import com.nsp.dashboard.files.usecase.port.ExistingSpreadsheetRecordsPort
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.domain.RiskLevels
import com.nsp.dashboard.indicators.usecase.command.IndicatorInput
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.organization.usecase.port.SectorReference
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** `blocks`: abas que entram na carga (nula ou vazia = todas as que têm dado no arquivo); ver `ParsedSpreadsheet.selection`. */
data class SpreadsheetImportInput(val month: Int, val year: Int, val spreadsheet: ParsedSpreadsheet, val fileName: String = "planilha.xlsx",
    val blocks: Set<SpreadsheetBlock>? = null)
data class ImportPending(val block: SpreadsheetBlock, val sector: String, val field: String, val message: String)
/** Aviso da conferência: não impede a carga, só diz o que parece errado antes de gravar (`code`: RISK_SUM, NOTIFICATIONS_VS_DESCRIPTIONS, MONTH_MISMATCH). */
data class ImportWarning(val code: String, val sector: String?, val message: String)
data class ImportSector(val sectorId: UUID?, val sectorName: String, val spellings: List<String>, val periodId: UUID?,
    val density: Int, val blocks: Map<SpreadsheetBlock, Map<String, Double?>>, val missing: Map<SpreadsheetBlock, List<String>>,
    val existing: Map<SpreadsheetBlock, Int>,
    /** Valor gravado hoje e origem na planilha de cada campo, para a revisão mostrar "da planilha → para o site". */
    val current: Map<SpreadsheetBlock, Map<String, Double?>> = emptyMap(), val sources: Map<SpreadsheetBlock, Map<String, String>> = emptyMap())
data class ImportSummary(val units: Int, val resolvedUnits: Int, val notificationRows: Int, val notificationTotal: Int,
    val adverseCases: Int, val adverseNotifications: Int, val goalAverages: Map<String, Double?>, val goalAverage: Double?, val existingRecords: Int)
data class SpreadsheetPreview(val month: Int, val year: Int, val sectors: List<ImportSector>, val unrecognized: List<String>,
    val pending: List<ImportPending>, val summary: ImportSummary,
    val indicators: Map<IndicatorKind, List<IndicatorInput>>, val notifications: Map<NotificationKind, List<NotificationInput>>,
    val warnings: List<ImportWarning> = emptyList(),
    /** Blocos com dado no arquivo e os que efetivamente entram (escolhidos e com dado), na ordem do enum; `problems`: os de todo o arquivo. */
    val available: List<SpreadsheetBlock> = emptyList(), val selected: List<SpreadsheetBlock> = emptyList(),
    val problems: List<SpreadsheetBlockProblem> = emptyList())

@Component
class PreviewSpreadsheetImportQuery(private val organization: OrganizationLookupPort, private val aliases: SectorAliasesPort,
    private val existingRecords: ExistingSpreadsheetRecordsPort) {
    @Transactional(readOnly = true)
    fun execute(input: SpreadsheetImportInput): SpreadsheetPreview {
        if (input.month !in 1..12) throw SpreadsheetValidationException("month", "deve estar entre 1 e 12")
        if (input.year !in 2000..2100) throw SpreadsheetValidationException("year", "deve estar entre 2000 e 2100")
        // Carga modular: tudo daqui para baixo (setores, pendências, avisos, resumo e o que será gravado) usa só os blocos escolhidos.
        val selected = input.spreadsheet.selection(input.blocks)
        val selectedRows = input.spreadsheet.rowsOf(selected)
        val catalog = organization.listSectors().filter { it.active }
        val index = catalog.groupBy { SectorNames.catalogKey(it.name) }
        val pending = mutableListOf<ImportPending>()
        val unknown = linkedSetOf<String>()
        fun resolve(name: String): SectorReference? {
            val canonical = SectorNames.canonical(name, aliases.aliases())
            // não observado: casamento ambíguo gera pendência, nunca escolhe um setor arbitrário.
            return index[SectorNames.catalogKey(canonical)]?.singleOrNull().also { if (it == null) unknown.add(name) }
        }
        val periods = organization.listPeriods(listOf(input.year)).filter { it.month == input.month }.associateBy { it.sector.id }
        val classifications = organization.listClassifications().filter { it.active }.groupBy { SectorNames.catalogKey(it.name) }
        val categories = organization.listProfessionalCategories().filter { it.active }.groupBy { SectorNames.catalogKey(it.name) }
        val indicatorInputs = mutableMapOf<IndicatorKind, MutableList<IndicatorInput>>()
        val notificationInputs = mutableMapOf<NotificationKind, MutableList<NotificationInput>>()
        val sectors = mutableListOf<ImportSector>()
        val warnings = mutableListOf<ImportWarning>()
        val sheetMonth = input.spreadsheet.sheetMonth; val sheetYear = input.spreadsheet.sheetYear
        if (sheetMonth != null && sheetYear != null && (sheetMonth != input.month || sheetYear != input.year))
            warnings.add(ImportWarning("MONTH_MISMATCH", null, "A planilha parece ser de ${MONTHS[sheetMonth - 1]} de $sheetYear, mas você escolheu ${MONTHS[input.month - 1]} de ${input.year}. Confira o mês antes de gravar."))
        val grouped = selectedRows.groupBy { row ->
            val target = if (row.block == SpreadsheetBlock.NOTIFICATIONS) row.notifiedSector ?: row.sector else row.sector
            val resolved = resolve(target)
            resolved?.id?.toString() ?: "unknown:${SectorNames.catalogKey(target)}"
        }
        grouped.values.forEach { rows ->
            val names = rows.map { if (it.block == SpreadsheetBlock.NOTIFICATIONS) it.notifiedSector ?: it.sector else it.sector }.distinct()
            val sector = resolve(names.first())
            val period = sector?.let { periods[it.id] }
            val blocks = linkedMapOf<SpreadsheetBlock, Map<String, Double?>>()
            val sources = linkedMapOf<SpreadsheetBlock, Map<String, String>>()
            val missing = linkedMapOf<SpreadsheetBlock, List<String>>()
            fun pend(block: SpreadsheetBlock, field: String, message: String) { pending.add(ImportPending(block, names.first(), field, message)) }
            rows.forEach { row ->
                if (sector == null) pend(row.block, "sector", "Setor não reconhecido: ${names.first()}")
                else if (period == null) pend(row.block, "period", "Período não encontrado para setor ${sector.name} em ${input.month}/${input.year}")
                else if (period.status == com.nsp.dashboard.organization.domain.PeriodStatus.CLOSED)
                    pend(row.block, "period", "Período fechado não aceita lançamento")
            }
            fun notification(kind: NotificationKind, values: Map<String, Any>) {
                if (sector != null && period != null) notificationInputs.getOrPut(kind) { mutableListOf() }.add(NotificationInput(sector.id, period.id, values = values))
            }
            val notificationRows = rows.filter { it.block == SpreadsheetBlock.NOTIFICATIONS }
            if (notificationRows.isNotEmpty()) {
                val self = notificationRows.count { row -> row.notifiedSector != null && resolve(row.sector)?.id?.let { it == sector?.id } == true }
                val percentage = SpreadsheetPolicy.round(self.toDouble() / notificationRows.size * 100)
                blocks[SpreadsheetBlock.NOTIFICATIONS] = mapOf("totalQuantity" to notificationRows.size.toDouble(), "notificationQuantity" to self.toDouble(), "notificationPercentage" to percentage)
                val sheet = notificationRows.first().sheet ?: "NOTIFICAÇÕES"
                sources[SpreadsheetBlock.NOTIFICATIONS] = mapOf(
                    "totalQuantity" to "$sheet: ${notificationRows.size} linha(s) com este setor notificado",
                    "notificationQuantity" to "$sheet: $self linha(s) em que o próprio setor notificou",
                    "notificationPercentage" to "$self ÷ ${notificationRows.size}")
                val described = notificationRows.count { !it.description.isNullOrBlank() }
                if (described != notificationRows.size) warnings.add(ImportWarning("NOTIFICATIONS_VS_DESCRIPTIONS", sector?.name ?: names.first(),
                    "${sector?.name ?: names.first()}: ${notificationRows.size} notificações, mas só $described têm descrição (a soma das descrições não bate com o total)."))
                notification(NotificationKind.TOTAL, mapOf("totalQuantity" to notificationRows.size))
                notification(NotificationKind.SELF, mapOf("notificationQuantity" to self, "notificationPercentage" to percentage))
                notificationRows.groupBy { it.classification }.forEach { (name, entries) ->
                    val ref = name?.let { classifications[SectorNames.catalogKey(it)]?.singleOrNull() }
                    if (ref == null) pend(SpreadsheetBlock.NOTIFICATIONS, "classification", "Classificação ausente ou não reconhecida: ${name ?: "—"}")
                    else notification(NotificationKind.CLASSIFICATION, mapOf("classificationId" to ref.id, "quantity" to entries.size))
                }
                notificationRows.groupBy { it.category }.forEach { (name, entries) ->
                    val ref = name?.let { categories[SectorNames.catalogKey(it)]?.singleOrNull() }
                    if (ref == null) pend(SpreadsheetBlock.NOTIFICATIONS, "professionalCategory", "Categoria profissional ausente ou não reconhecida: ${name ?: "—"}")
                    else notification(NotificationKind.PROFESSIONAL_CATEGORY, mapOf("professionalCategoryId" to ref.id, "quantity" to entries.size))
                }
                notificationRows.groupBy { it.description?.trim()?.lowercase() }.forEach { (description, entries) ->
                    if (description.isNullOrBlank()) pend(SpreadsheetBlock.NOTIFICATIONS, "description", "Descrição ausente")
                    else notification(NotificationKind.DESCRIPTION, mapOf("description" to entries.first().description!!, "descriptionQuantity" to entries.size))
                }
            } else if (SpreadsheetBlock.NOTIFICATIONS in selected) {
                missing[SpreadsheetBlock.NOTIFICATIONS] = listOf("totalQuantity")
                pend(SpreadsheetBlock.NOTIFICATIONS, "totalQuantity", "Dado ausente na planilha")
            }
            for (block in selected.filter { it != SpreadsheetBlock.NOTIFICATIONS }) {
                val matching = rows.filter { it.block == block }
                val values = matching.singleOrNull()?.values ?: SpreadsheetPolicy.fields(block).associateWith { null }
                blocks[block] = values
                riskKind(block)?.let { kind ->
                    if (values.filterKeys { it in RiskLevels.fields(kind) }.values.any { it != null } && !RiskLevels.closes(kind, values))
                        warnings.add(ImportWarning("RISK_SUM", sector?.name ?: names.first(),
                            "${sector?.name ?: names.first()}: os níveis de ${if (kind == IndicatorKind.FALL_RISK) "risco de queda" else "risco de lesão por pressão"} somam ${SpreadsheetPolicy.round(RiskLevels.sum(kind, values)).toString().removeSuffix(".0")}%, e deveriam somar 100% (com 1 de folga)."))
                }
                matching.singleOrNull()?.sources?.takeIf { it.isNotEmpty() }?.let { sources[block] = it }
                val absent = SpreadsheetPolicy.fields(block).filter { values[it] == null }
                if (absent.isNotEmpty()) { missing[block] = absent; absent.forEach { pend(block, it, "Dado ausente na planilha") } }
                if (matching.size > 1) { pend(block, "rows", "Mais de uma linha para o mesmo setor e bloco"); continue } // não observado
                if (absent.isNotEmpty() || sector == null || period == null) continue
                if (block == SpreadsheetBlock.ADVERSE_EVENTS) notification(NotificationKind.ADVERSE, values.mapValues { it.value!!.toInt() })
                else {
                    val kind = when (block) { SpreadsheetBlock.COMPLIANCE -> IndicatorKind.COMPLIANCE; SpreadsheetBlock.FALL_RISK -> IndicatorKind.FALL_RISK; else -> IndicatorKind.PRESSURE_INJURY }
                    indicatorInputs.getOrPut(kind) { mutableListOf() }.add(IndicatorInput(period.id, sector.id, values))
                }
            }
            sectors.add(ImportSector(sector?.id, sector?.name ?: names.first(), names, period?.id,
                blocks.values.sumOf { values -> values.values.count { it != null } }, blocks, missing,
                if (sector != null && period != null) existingRecords.count(sector.id, period.id).filterKeys { it in selected }
                else selected.associateWith { 0 },
                if (sector != null && period != null) existingRecords.current(sector.id, period.id).filterKeys { it in selected } else emptyMap(), sources))
        }
        // Notificadores desconhecidos também aparecem explicitamente, mesmo quando o setor notificado resolve.
        unknown.forEach { name -> if (pending.none { it.field == "sector" && it.message.endsWith(name) })
            pending.add(ImportPending(SpreadsheetBlock.NOTIFICATIONS, name, "sector", "Setor não reconhecido: $name")) }
        fun sum(block: SpreadsheetBlock, field: String) = sectors.sumOf { it.blocks[block]?.get(field)?.toInt() ?: 0 }
        val averages = SpreadsheetPolicy.complianceFields.associateWith { field ->
            sectors.mapNotNull { it.blocks[SpreadsheetBlock.COMPLIANCE]?.get(field) }.takeIf { it.isNotEmpty() }?.average()?.let(SpreadsheetPolicy::round)
        }
        // não observado: média geral é a média das metas disponíveis, sem imputar zero a dados ausentes.
        val average = averages.values.filterNotNull().takeIf { it.isNotEmpty() }?.average()?.let(SpreadsheetPolicy::round)
        return SpreadsheetPreview(input.month, input.year, sectors.sortedWith(compareByDescending<ImportSector> { it.density }.thenBy { it.sectorName }),
            unknown.toList(), pending.distinct(), ImportSummary(sectors.size, sectors.count { it.sectorId != null },
                selectedRows.count { it.block == SpreadsheetBlock.NOTIFICATIONS }, sum(SpreadsheetBlock.NOTIFICATIONS, "totalQuantity"),
                sum(SpreadsheetBlock.ADVERSE_EVENTS, "quantityCases"), sum(SpreadsheetBlock.ADVERSE_EVENTS, "quantityNotifications"), averages, average, sectors.sumOf { sector -> OVERWRITE_COUNTED_BLOCKS.sumOf { sector.existing[it] ?: 0 } }), indicatorInputs, notificationInputs, warnings.distinct(),
            input.spreadsheet.available, selected, input.spreadsheet.problems)
    }
}

private val MONTHS = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
private fun riskKind(block: SpreadsheetBlock) = when (block) { SpreadsheetBlock.FALL_RISK -> IndicatorKind.FALL_RISK; SpreadsheetBlock.PRESSURE_INJURY -> IndicatorKind.PRESSURE_INJURY; else -> null }

/** O original conta como "já existem" só conformidade, risco de queda e risco de LP (main.dart.js.recuperado:303147-303187). */
val OVERWRITE_COUNTED_BLOCKS = listOf(SpreadsheetBlock.COMPLIANCE, SpreadsheetBlock.FALL_RISK, SpreadsheetBlock.PRESSURE_INJURY)
