package com.nsp.dashboard.files.usecase.command

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.query.*
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.command.UpsertIndicatorBatchUseCase
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.UpsertNotificationBatchUseCase
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.shared.domain.AccessDeniedException
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

data class ImportBlockResult(val block: SpreadsheetBlock, val created: Int, val updated: Int, val pending: Int)
/** `blocks` traz os cinco blocos (os não escolhidos com zero); `available`/`selected` dizem quais tinham dado e quais entraram. */
data class SpreadsheetImportResult(val month: Int, val year: Int, val blocks: List<ImportBlockResult>, val pending: List<ImportPending>, val batchId: java.util.UUID? = null,
    val available: List<SpreadsheetBlock> = emptyList(), val selected: List<SpreadsheetBlock> = emptyList(),
    val problems: List<SpreadsheetBlockProblem> = emptyList())

@Component
class ImportSpreadsheetUseCase(private val preview: PreviewSpreadsheetImportQuery, private val user: CurrentUserProvider,
    private val indicators: UpsertIndicatorBatchUseCase, private val notifications: UpsertNotificationBatchUseCase,
    private val audit: RegisterAuditEntryUseCase, private val organization: OrganizationLookupPort, private val recorder: RecordDataImportBatchUseCase) {
    @Transactional
    fun execute(input: SpreadsheetImportInput): SpreadsheetImportResult {
        // Autoriza antes de consultar cadastros; exige CREATE inclusive ao reimportar (contrato dos /batch).
        // Só as permissões dos blocos escolhidos: bloco que não entra não é gravado.
        val selected = input.spreadsheet.selection(input.blocks)
        val rows = input.spreadsheet.rowsOf(selected)
        val indicatorKinds = rows.mapNotNull { when (it.block) {
            SpreadsheetBlock.COMPLIANCE -> IndicatorKind.COMPLIANCE
            SpreadsheetBlock.FALL_RISK -> IndicatorKind.FALL_RISK
            SpreadsheetBlock.PRESSURE_INJURY -> IndicatorKind.PRESSURE_INJURY
            else -> null
        } }.toSet()
        val permissions = indicatorKinds.map { when (it) {
            IndicatorKind.COMPLIANCE -> "COMPLIANCE_INDICATOR_CREATE"
            IndicatorKind.FALL_RISK -> "FALL_RISK_INDICATOR_CREATE"
            IndicatorKind.PRESSURE_INJURY -> "PRESSURE_INJURY_INDICATOR_CREATE"
        } }.toMutableSet()
        if (rows.any { it.block == SpreadsheetBlock.ADVERSE_EVENTS }) permissions.add("ADVERSE_EVENT_CREATE")
        val notificationRows = rows.filter { it.block == SpreadsheetBlock.NOTIFICATIONS }
        if (notificationRows.isNotEmpty()) permissions.addAll(listOf("NOTIFICATION_TOTAL_CREATE", "SELF_NOTIFICATION_CREATE"))
        if (notificationRows.any { !it.classification.isNullOrBlank() }) permissions.add("NOTIFICATION_BY_CLASSIFICATION_CREATE")
        if (notificationRows.any { !it.category.isNullOrBlank() }) permissions.add("NOTIFICATION_BY_PROFESSIONAL_CATEGORY_CREATE")
        if (notificationRows.any { !it.description.isNullOrBlank() }) permissions.add("NOTIFICATION_BY_DESCRIPTION_CREATE")
        val author = user.require()
        permissions.forEach { if (!author.has(it)) throw AccessDeniedException(it) }
        val plan = preview.execute(input)
        val periodIds = plan.indicators.values.flatten().map { it.periodId } + plan.notifications.values.flatten().mapNotNull { it.periodId }
        organization.lockForLaunch(periodIds)
        // Foto antes e depois: o que a carga criou e alterou fica num lote para poder desfazer (V40).
        val recorded = recorder.around(DataImportKind.MONTHLY, input.fileName, input.year, periodIds) { write(input, plan) }
        val (counts, pending) = recorded.result
        audit.execute(RegisterAuditEntryInput(AuditAction.UPSERT_BATCH, "SpreadsheetImport",
            "Importou planilha: ${counts.values.sumOf { it[0] }} criações, ${counts.values.sumOf { it[1] }} sobrescritas e ${pending.size} pendências" +
                (recorded.batchId?.let { " (carga $it)" } ?: ""), input.month, input.year))
        return SpreadsheetImportResult(input.month, input.year, SpreadsheetBlock.entries.map { block ->
            ImportBlockResult(block, counts.getValue(block)[0], counts.getValue(block)[1], pending.count { it.block == block }) }, pending, recorded.batchId,
            input.spreadsheet.available, selected, input.spreadsheet.problems)
    }

    private fun write(input: SpreadsheetImportInput, plan: SpreadsheetPreview): Pair<Map<SpreadsheetBlock, IntArray>, MutableList<ImportPending>> {
        val pending = plan.pending.toMutableList()
        val counts = SpreadsheetBlock.entries.associateWith { intArrayOf(0, 0) }
        // Locks em todos os lotes na mesma ordem dos contextos donos; falha em qualquer um reverte tudo.
        plan.indicators.forEach { (kind, items) ->
            val result = indicators.execute(kind, items)
            val block = when (kind) { IndicatorKind.COMPLIANCE -> SpreadsheetBlock.COMPLIANCE; IndicatorKind.FALL_RISK -> SpreadsheetBlock.FALL_RISK; else -> SpreadsheetBlock.PRESSURE_INJURY }
            counts.getValue(block)[0] += result.created; counts.getValue(block)[1] += result.updated
            result.items.filter { it.status == com.nsp.dashboard.indicators.usecase.command.IndicatorItemStatus.MONITORING_PRESERVED }.forEach { item ->
                val period = organization.resolvePeriod(items[item.index].periodId)
                pending.add(ImportPending(block, period.sector.name, "source", "Dados preservados: a competência usa os lançamentos do monitoramento enviado"))
            }
        }
        plan.notifications.forEach { (kind, items) ->
            val result = notifications.execute(kind, items)
            val block = if (kind == NotificationKind.ADVERSE) SpreadsheetBlock.ADVERSE_EVENTS else SpreadsheetBlock.NOTIFICATIONS
            counts.getValue(block)[0] += result.created; counts.getValue(block)[1] += result.updated
        }
        return counts to pending
    }
}
