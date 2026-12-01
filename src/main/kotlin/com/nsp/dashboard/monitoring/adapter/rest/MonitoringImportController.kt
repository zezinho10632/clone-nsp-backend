package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.adapter.rest.response.*
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.shared.spreadsheet.IGNORE_COLUMN
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.shared.web.ImportChangesMapper
import org.springframework.http.HttpStatus
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/** Carregar no sistema a planilha que os colaboradores preenchem no tablet: primeiro a prévia, depois a gravação. */
@Tag(name = "monitoring")
@RestController
@RequestMapping("/monitoring/import")
class MonitoringImportController(
    private val preview: PreviewMonitoringImportQuery, private val importer: ImportMonitoringWorkbookUseCase, private val mapper: ObjectMapper,
    private val batches: ListMonitoringImportBatchesQuery, private val undo: UndoMonitoringImportBatchUseCase,
    private val aliases: ListMonitoringColumnAliasesQuery, private val forget: ForgetMonitoringColumnAliasUseCase,
) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportPreview", summary = "Ler a planilha do tablet sem gravar")
    fun preview(@RequestPart("file") file: MultipartFile, @RequestParam("columns", required = false) columns: String?): ApiResponse<MonitoringImportPreviewResponse> {
        val result = preview.execute(bytes(file), file.originalFilename.orEmpty(), choices(columns))
        return ApiResponse.ok(MonitoringImportPreviewResponse(result.fileName, result.person, result.competence, result.patients, result.hygiene,
            result.units.map { MonitoringImportUnitResponse(it.source, it.sectorId, it.sure, it.patients, it.hygiene, it.responsibleName, it.sent) }, result.issues.map(::issue),
            columns(result.columns, result.columnLabels)))
    }

    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportCheck", summary = "Ensaiar o carregamento da planilha do tablet",
        description = "Mesmos campos da gravação. Conta, por unidade, o que é novo, o que muda e o que já está igual no sistema, sem gravar nada.")
    fun check(
        @RequestPart("file") file: MultipartFile, @RequestParam competence: String, @RequestParam authorId: UUID,
        @RequestParam units: String, @RequestParam(required = false) collaboratorId: UUID?, @RequestParam("columns", required = false) columns: String?,
    ): ApiResponse<MonitoringImportResultResponse> = ApiResponse.ok(response(run(file, competence, authorId, units, collaboratorId, choices(columns), dryRun = true)))

    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImport", summary = "Gravar os lançamentos da planilha do tablet",
        description = "`units` é um JSON { \"nome na planilha\": \"id da unidade\" }. Carregar o mesmo arquivo de novo atualiza em vez de duplicar.")
    fun import(
        @RequestPart("file") file: MultipartFile, @RequestParam competence: String, @RequestParam authorId: UUID,
        @RequestParam units: String, @RequestParam(required = false) collaboratorId: UUID?, @RequestParam("columns", required = false) columns: String?,
    ): ApiResponse<MonitoringImportResultResponse> =
        ApiResponse.ok(response(run(file, competence, authorId, units, collaboratorId, choices(columns), dryRun = false)), "Planilha carregada")

    @GetMapping("/batches")
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportBatches", summary = "Cargas gravadas, da mais recente para a mais antiga")
    fun batches(): ApiResponse<List<MonitoringImportBatchResponse>> = ApiResponse.ok(batches.execute().map(::batch))
    @PostMapping("/batches/{id}/undo/check")
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportUndoCheck", summary = "Ensaio de desfazer uma carga (não grava)")
    fun undoCheck(@PathVariable id: UUID): ApiResponse<MonitoringImportUndoResponse> = ApiResponse.ok(undoResponse(undo.execute(id, dry = true)))
    @PostMapping("/batches/{id}/undo")
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportUndo", summary = "Desfazer uma carga")
    fun undo(@PathVariable id: UUID): ApiResponse<MonitoringImportUndoResponse> = ApiResponse.ok(undoResponse(undo.execute(id, dry = false)), "Carga desfeita")
    @GetMapping("/columns")
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportColumns", summary = "Colunas ensinadas")
    fun columns(): ApiResponse<List<MonitoringColumnAliasResponse>> = ApiResponse.ok(aliases.execute().map {
        MonitoringColumnAliasResponse(it.alias.key, it.alias.title, it.alias.target, it.label, it.alias.target == IGNORE_COLUMN, it.alias.taughtById, it.alias.taughtByName, it.alias.taughtAt) })
    @DeleteMapping("/columns/{key}") @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportColumnForget", summary = "Esquecer uma coluna ensinada")
    fun forget(@PathVariable key: String) = forget.execute(key)

    private fun choices(raw: String?): Map<String, String> = if (raw.isNullOrBlank()) emptyMap() else
        runCatching { mapper.readValue(raw, Map::class.java).entries.associate { it.key as String to it.value as String } }
            .getOrElse { throw ValidationException("columns", "Escolha de colunas inválida: envie { \"título\": \"pergunta\" ou \"ignore\" }") }

    private fun run(file: MultipartFile, competence: String, authorId: UUID, units: String, collaboratorId: UUID?, columns: Map<String, String>, dryRun: Boolean): ImportMonitoringWorkbookResult {
        val map = runCatching { mapper.readValue(units, Map::class.java).entries.associate { it.key as String to UUID.fromString(it.value as String) } }
            .getOrElse { throw ValidationException("units", "Unidades inválidas") }
        return importer.execute(ImportMonitoringWorkbookInput(bytes(file), file.originalFilename.orEmpty(), competence, authorId, map, collaboratorId, dryRun, columns))
    }
    private fun response(result: ImportMonitoringWorkbookResult) = MonitoringImportResultResponse(result.created, result.updated, result.unchanged, result.skipped,
        result.issues.map(::issue), result.units.map { MonitoringImportUnitCountResponse(it.source, it.created, it.updated, it.unchanged, it.skipped, it.filled) }, result.filled,
        columns(result.columns, result.columnLabels), result.batchId)
    private fun columns(c: ImportColumnsReading, labels: Map<String, String>) = MonitoringImportColumnsResponse(c.canTeach,
        c.unknown.map { MonitoringUnknownColumnResponse(it.letter, it.title, it.key, it.examples, it.otherValues, it.filled) },
        c.taught.map { MonitoringTaughtColumnResponse(it.letter, it.title, it.key, it.target, labels[it.target], it.target == IGNORE_COLUMN, it.explicit, it.taughtAt, it.taughtByName) },
        c.pending.map { MonitoringPendingQuestionResponse(it.key, it.label, it.number, it.column, it.expected) })
    private fun batch(b: MonitoringImportBatch) = MonitoringImportBatchResponse(b.id, b.fileName, b.months.map { MonitoringImportBatchMonthResponse(it.competence, it.created, it.updated, it.unchanged, it.skipped) },
        b.created, b.updated, b.unchanged, b.skipped, b.loadedById, b.loadedByName, b.loadedAt, b.undone, b.undoneAt, b.undoneById, b.undoneByName)
    private fun undoResponse(p: MonitoringUndoPlan) = MonitoringImportUndoResponse(batch(p.batch), p.executed, p.deleted, p.restored, p.kept, p.keptChangedLater, p.keptClosedMonth,
        p.keptApproved, p.gone, p.months.map { MonitoringImportUndoMonthResponse(it.competence, it.deleted, it.restored, it.kept, it.gone) },
        ImportChangesMapper.changes(p.restoredChanges), ImportChangesMapper.refs(p.deletedItems))

    private fun bytes(file: MultipartFile): ByteArray {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx", ignoreCase = true) != true) throw ValidationException("file", "Envie a planilha .xlsx")
        return file.bytes
    }
    private fun issue(it: ImportIssue) = MonitoringImportIssueResponse(it.sheet, it.row, it.unit, it.patient, it.message, it.blocking)
}
