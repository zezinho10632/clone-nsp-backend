package com.nsp.dashboard.organization.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.util.UUID

@JsonPropertyOrder("mode", "periods", "years", "sectors", "page", "size", "totalElements", "totalPages", "first", "last")
data class PeriodsResponse(
    val mode: String,
    val periods: List<PeriodResponse>,
    val years: List<PeriodYearResponse>,
    val sectors: List<PeriodSectorResponse>,
    val page: Int, val size: Int, val totalElements: Long, val totalPages: Int, val first: Boolean, val last: Boolean,
)
@JsonPropertyOrder("sectorId", "sectorName", "years")
data class PeriodSectorResponse(val sectorId: UUID, val sectorName: String, val years: List<PeriodYearResponse>)
@JsonPropertyOrder("year", "periods")
data class PeriodYearResponse(val year: Int, val periods: List<PeriodResponse>)
