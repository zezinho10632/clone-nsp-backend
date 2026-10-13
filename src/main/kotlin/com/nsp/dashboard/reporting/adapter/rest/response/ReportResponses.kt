package com.nsp.dashboard.reporting.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("year", "sectorId", "periods")
data class DashboardReportResponse(val year: Int, val sectorId: UUID?, val periods: List<Map<String, Any?>>)
@JsonPropertyOrder("sectorId", "sectorName", "year", "data")
data class MonthlyReportResponse(val sectorId: UUID, val sectorName: String, val year: Int, val data: Map<String, Map<String, Any?>>)
@JsonPropertyOrder("year", "summary", "rows")
data class ConsistencyAuditResponse(val year: Int, val summary: Map<String, Any>, val rows: List<Map<String, Any?>>)
