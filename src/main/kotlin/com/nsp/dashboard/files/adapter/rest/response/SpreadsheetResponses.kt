package com.nsp.dashboard.files.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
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
/** Problema de conteúdo de uma aba (mesmos field/message/kind do 400 que ela daria se entrasse na carga). */
@JsonPropertyOrder("block", "field", "message", "kind")
data class SpreadsheetBlockProblemResponse(
    @field:Schema(allowableValues = ["NOTIFICATIONS", "COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"]) val block: String,
    @field:Schema(description = "Onde está o problema, como no erro (ex.: \"METAS, linha 5, coluna C\" ou \"file\")") val field: String,
    val message: String,
    @field:Schema(description = "BAD_NUMBER, MISSING_COLUMN...") val kind: String?)
@JsonPropertyOrder("month", "year", "sectors", "unrecognized", "pending", "summary", "warnings", "availableBlocks", "selectedBlocks", "blockProblems")
data class SpreadsheetPreviewResponse(val month: Int, val year: Int, val sectors: List<SpreadsheetSectorResponse>, val unrecognized: List<String>,
    val pending: List<SpreadsheetPendingResponse>, val summary: SpreadsheetSummaryResponse, val warnings: List<SpreadsheetWarningResponse> = emptyList(),
    @field:ArraySchema(arraySchema = Schema(description = "Abas com dado no arquivo, na ordem NOTIFICATIONS, COMPLIANCE, FALL_RISK, PRESSURE_INJURY, ADVERSE_EVENTS"),
        schema = Schema(allowableValues = ["NOTIFICATIONS", "COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"]))
    val availableBlocks: List<String> = emptyList(),
    @field:ArraySchema(arraySchema = Schema(description = "Abas que entram na carga (escolhidas em blocks e com dado; sem escolha, todas as com dado), na mesma ordem"),
        schema = Schema(allowableValues = ["NOTIFICATIONS", "COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"]))
    val selectedBlocks: List<String> = emptyList(),
    @field:ArraySchema(arraySchema = Schema(description = "Problemas de conteúdo das abas do arquivo que ficaram de fora da carga (só aparece aqui quem não foi escolhido; " +
        "escolhido com problema dá 400). Vazia quando não há problema"))
    val blockProblems: List<SpreadsheetBlockProblemResponse> = emptyList())
@JsonPropertyOrder("block", "created", "updated", "pending")
data class SpreadsheetBlockResultResponse(val block: String, val created: Int, val updated: Int, val pending: Int)
@JsonPropertyOrder("month", "year", "blocks", "pending", "batchId", "availableBlocks", "selectedBlocks", "blockProblems")
data class SpreadsheetImportResponse(val month: Int, val year: Int,
    @field:ArraySchema(arraySchema = Schema(description = "Os cinco blocos; os que não entraram na carga (fora de selectedBlocks) aparecem com zero"))
    val blocks: List<SpreadsheetBlockResultResponse>, val pending: List<SpreadsheetPendingResponse>, val batchId: UUID? = null,
    @field:ArraySchema(arraySchema = Schema(description = "Abas com dado no arquivo, na ordem NOTIFICATIONS, COMPLIANCE, FALL_RISK, PRESSURE_INJURY, ADVERSE_EVENTS"),
        schema = Schema(allowableValues = ["NOTIFICATIONS", "COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"]))
    val availableBlocks: List<String> = emptyList(),
    @field:ArraySchema(arraySchema = Schema(description = "Abas que entraram na carga; as outras não foram gravadas"),
        schema = Schema(allowableValues = ["NOTIFICATIONS", "COMPLIANCE", "FALL_RISK", "PRESSURE_INJURY", "ADVERSE_EVENTS"]))
    val selectedBlocks: List<String> = emptyList(),
    @field:ArraySchema(arraySchema = Schema(description = "Problemas de conteúdo das abas que ficaram de fora da carga; vazia quando não há problema"))
    val blockProblems: List<SpreadsheetBlockProblemResponse> = emptyList())
