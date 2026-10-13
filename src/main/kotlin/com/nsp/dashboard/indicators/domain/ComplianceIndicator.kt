package com.nsp.dashboard.indicators.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ComplianceIndicator(
    override val id: UUID,
    override val periodId: UUID,
    override val sectorId: UUID,
    val completeWristband: Double?,
    val patientCommunication: Double?,
    val medicationIdentified: Double?,
    val handHygieneAdherence: Double?,
    val fallRiskAssessment: Double?,
    val pressureInjuryRiskAssessment: Double?,
    val fallRiskAssessmentAdmission: Double? = null,
    val pressureInjuryRiskAssessmentAdmission: Double? = null,
    override val createdBy: UUID?,
    override val createdAt: Instant?,
    override val updatedAt: Instant?,
) : IndicatorRecord {
    init { IndicatorPercentages.validate(values()) }
    override fun values(): Map<String, Double?> = linkedMapOf("completeWristband" to completeWristband, "patientCommunication" to patientCommunication, "medicationIdentified" to medicationIdentified, "handHygieneAdherence" to handHygieneAdherence, "fallRiskAssessment" to fallRiskAssessment, "pressureInjuryRiskAssessment" to pressureInjuryRiskAssessment, "fallRiskAssessmentAdmission" to fallRiskAssessmentAdmission, "pressureInjuryRiskAssessmentAdmission" to pressureInjuryRiskAssessmentAdmission)
    override fun overwrite(values: Map<String, Double?>, now: Instant) = copy(
        completeWristband = values["completeWristband"],
        patientCommunication = values["patientCommunication"],
        medicationIdentified = values["medicationIdentified"],
        handHygieneAdherence = values["handHygieneAdherence"],
        fallRiskAssessment = values["fallRiskAssessment"],
        pressureInjuryRiskAssessment = values["pressureInjuryRiskAssessment"],
        fallRiskAssessmentAdmission = values["fallRiskAssessmentAdmission"],
        pressureInjuryRiskAssessmentAdmission = values["pressureInjuryRiskAssessmentAdmission"],
        updatedAt = now.truncatedTo(ChronoUnit.MICROS),
    )
}
