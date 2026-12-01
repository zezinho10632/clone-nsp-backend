package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.response.*
import com.nsp.dashboard.files.domain.DataImportBatch
import com.nsp.dashboard.files.domain.DataUndoPlan
import com.nsp.dashboard.files.usecase.command.UndoDataImportBatchUseCase
import com.nsp.dashboard.files.usecase.query.ListDataImportBatchesQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.*
import java.util.UUID

/** Cargas feitas da planilha do mês e da lista do ano, e o desfazer (V40). Mesma permissão da carga. */
@Tag(name = "files")
@RestController
@RequestMapping("/files/import-batches")
class DataImportController(private val batches: ListDataImportBatchesQuery, private val undo: UndoDataImportBatchUseCase) {
    @GetMapping
    @RequiresPermission("SPREADSHEET_IMPORT")
    @Operation(operationId = "dataImportBatches", summary = "Cargas gravadas (planilha do mês e lista do ano), da mais recente para a mais antiga")
    fun list(): ApiResponse<List<DataImportBatchResponse>> = ApiResponse.ok(batches.execute().map(::batch))

    @PostMapping("/{id}/undo/check")
    @RequiresPermission("SPREADSHEET_IMPORT")
    @Operation(operationId = "dataImportUndoCheck", summary = "Ensaio de desfazer uma carga (não grava)")
    fun check(@PathVariable id: UUID): ApiResponse<DataImportUndoResponse> = ApiResponse.ok(undoResponse(undo.execute(id, dry = true)))

    @PostMapping("/{id}/undo")
    @RequiresPermission("SPREADSHEET_IMPORT")
    @Operation(operationId = "dataImportUndo", summary = "Desfazer uma carga",
        description = "O que a carga criou é apagado; o que alterou ou apagou volta ao que era. O que mudou depois da carga, em mês fechado ou já lançado de novo fica como está. Carga já desfeita: 409 IMPORT_ALREADY_UNDONE.")
    fun undo(@PathVariable id: UUID): ApiResponse<DataImportUndoResponse> = ApiResponse.ok(undoResponse(undo.execute(id, dry = false)), "Carga desfeita")

    private fun batch(b: DataImportBatch) = DataImportBatchResponse(b.id, b.kind.name, b.fileName, b.year, b.months.map { DataImportBatchMonthResponse(it.month, it.created, it.updated, it.deleted) },
        b.created, b.updated, b.deleted, b.loadedById, b.loadedByName, b.loadedAt, b.undone, b.undoneAt, b.undoneById, b.undoneByName)
    private fun undoResponse(p: DataUndoPlan) = DataImportUndoResponse(batch(p.batch), p.executed, p.deleted, p.restored, p.reinserted, p.kept, p.keptChangedLater,
        p.keptClosedMonth, p.gone, p.months.map { DataImportUndoMonthResponse(it.month, it.deleted, it.restored, it.reinserted, it.kept, it.gone) })
}
