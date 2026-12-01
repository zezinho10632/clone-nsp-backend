package com.nsp.dashboard.files.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("block", "sector", "field", "message")
data class SpreadsheetPendingResponse(val block: String, val sector: String, val field: String, val message: String)
@JsonPropertyOrder("sectorId", "sectorName", "spellings", "periodId", "density", "blocks", "missing", "existing", "current", "sources")
data class SpreadsheetSectorResponse(val sectorId: UUID?, val sectorName: String, val spellings: List<String>, val periodId: UUID?,
    val density: Int, val blocks: Map<String, Map<String, Double?>>, val missing: Map<String, List<String>>, val existing: Map<String, Int>,
    val current: Map<String, Map<String, Double?>> = emptyMap(), val sources: Map<String, Map<String, String>> = emptyMap())
@JsonPropertyOrder("units", "resolvedUnits", "notificationRows", "notificationTotal", "adverseCases", "adverseNotifications", "goalAverages", "goalAverage", "existingRecords")
data class SpreadsheetSummaryResponse(val units: Int, val resolvedUnits: Int, val notificationRows: Int, val notificationTotal: Int,
    val adverseCases: Int, val adverseNotifications: Int, val goalAverages: Map<String, Double?>, val goalAverage: Double?, val existingRecords: Int)
@JsonPropertyOrder("code", "sector", "message")
data class SpreadsheetWarningResponse(val code: String, val sector: String?, val message: String)
@JsonPropertyOrder("month", "year", "sectors", "unrecognized", "pending", "summary", "warnings")
data class SpreadsheetPreviewResponse(val month: Int, val year: Int, val sectors: List<SpreadsheetSectorResponse>, val unrecognized: List<String>,
    val pending: List<SpreadsheetPendingResponse>, val summary: SpreadsheetSummaryResponse, val warnings: List<SpreadsheetWarningResponse> = emptyList())
@JsonPropertyOrder("block", "created", "updated", "pending")
data class SpreadsheetBlockResultResponse(val block: String, val created: Int, val updated: Int, val pending: Int)
@JsonPropertyOrder("month", "year", "blocks", "pending", "batchId")
data class SpreadsheetImportResponse(val month: Int, val year: Int, val blocks: List<SpreadsheetBlockResultResponse>, val pending: List<SpreadsheetPendingResponse>, val batchId: UUID? = null)
