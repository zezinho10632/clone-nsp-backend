package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.request.SpreadsheetImportRequest
import com.nsp.dashboard.files.adapter.rest.response.*
import com.nsp.dashboard.files.domain.SpreadsheetBlockProblem
import com.nsp.dashboard.files.usecase.command.SpreadsheetImportResult
import com.nsp.dashboard.files.usecase.query.*

object SpreadsheetMapper {
    fun toInput(request: SpreadsheetImportRequest) = SpreadsheetImportInput(request.month, request.year, request.spreadsheet, request.fileName, request.blocks)
    private fun pending(p: ImportPending) = SpreadsheetPendingResponse(p.block.name, p.sector, p.field, p.message)
    private fun problem(p: SpreadsheetBlockProblem) = SpreadsheetBlockProblemResponse(p.block.name, p.field, p.message, p.kind)
    fun toResponse(p: SpreadsheetPreview): SpreadsheetPreviewResponse {
        val s = p.summary
        return SpreadsheetPreviewResponse(p.month, p.year, p.sectors.map {
            SpreadsheetSectorResponse(it.sectorId, it.sectorName, it.spellings, it.periodId, it.density,
                it.blocks.mapKeys { e -> e.key.name }, it.missing.mapKeys { e -> e.key.name }, it.existing.mapKeys { e -> e.key.name },
                it.current.mapKeys { e -> e.key.name }, it.sources.mapKeys { e -> e.key.name }) }, p.unrecognized, p.pending.map(::pending),
            SpreadsheetSummaryResponse(s.units, s.resolvedUnits, s.notificationRows, s.notificationTotal, s.adverseCases, s.adverseNotifications, s.goalAverages, s.goalAverage, s.existingRecords),
            p.warnings.map { SpreadsheetWarningResponse(it.code, it.sector, it.message) }, p.available.map { it.name }, p.selected.map { it.name },
            p.problems.map(::problem))
    }
    fun toResponse(p: SpreadsheetImportResult) = SpreadsheetImportResponse(p.month, p.year,
        p.blocks.map { SpreadsheetBlockResultResponse(it.block.name, it.created, it.updated, it.pending) }, p.pending.map(::pending), p.batchId,
        p.available.map { it.name }, p.selected.map { it.name }, p.problems.map(::problem))
}
