package com.nsp.dashboard.notifications.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("sectorId", "sectorName", "year", "data")
data class AdverseEventReportResponse(val sectorId: UUID, val sectorName: String, val year: Int, val data: Map<String, AdverseEventMonthResponse>)
@JsonPropertyOrder("month", "adverseEvent")
data class AdverseEventMonthResponse(val month: Int, val adverseEvent: Any?)
