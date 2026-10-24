package com.nsp.dashboard.indicators.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "sectorName", "year", "month", "sum")
data class RiskSumIssueResponse(val id: UUID, val periodId: UUID, val sectorId: UUID, val sectorName: String, val year: Int, val month: Int, val sum: Double)
