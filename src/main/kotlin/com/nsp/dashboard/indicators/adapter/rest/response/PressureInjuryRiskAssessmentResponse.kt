package com.nsp.dashboard.indicators.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "lowRisk", "moderateRisk", "notAssessed", "createdBy", "createdAt", "updatedAt")
data class PressureInjuryRiskAssessmentResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val assessedOnAdmission: Double?,
    val veryHigh: Double?,
    val highRisk: Double?,
    val mediumRisk: Double?,
    val lowRisk: Double?,
    val moderateRisk: Double?,
    val notAssessed: Double?,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
