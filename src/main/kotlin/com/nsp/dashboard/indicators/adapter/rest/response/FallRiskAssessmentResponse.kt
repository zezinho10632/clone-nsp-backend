package com.nsp.dashboard.indicators.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "assessedOnAdmission", "highRisk", "mediumRisk", "lowRisk", "createdBy", "createdAt", "updatedAt")
data class FallRiskAssessmentResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val assessedOnAdmission: Double?,
    val highRisk: Double?,
    val mediumRisk: Double?,
    val lowRisk: Double?,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
