package com.nsp.dashboard.indicators.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "periodId", "sectorId", "completeWristband", "patientCommunication", "medicationIdentified", "handHygieneAdherence", "fallRiskAssessment", "pressureInjuryRiskAssessment", "fallRiskAssessmentAdmission", "pressureInjuryRiskAssessmentAdmission", "createdBy", "createdAt", "updatedAt")
data class ComplianceIndicatorResponse(
    val id: UUID,
    val periodId: UUID,
    val sectorId: UUID,
    val completeWristband: Double?,
    val patientCommunication: Double?,
    val medicationIdentified: Double?,
    val handHygieneAdherence: Double?,
    val fallRiskAssessment: Double?,
    val pressureInjuryRiskAssessment: Double?,
    val fallRiskAssessmentAdmission: Double? = null,
    val pressureInjuryRiskAssessmentAdmission: Double? = null,
    val createdBy: UUID?,
    val createdAt: Instant?,
    val updatedAt: Instant?,
)
