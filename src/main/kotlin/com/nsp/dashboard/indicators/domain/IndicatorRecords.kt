package com.nsp.dashboard.indicators.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

object IndicatorRecords {
    fun create(kind: IndicatorKind, periodId: UUID, sectorId: UUID, values: Map<String, Double?>, author: UUID?, now: Instant, requireAll: Boolean = true): IndicatorRecord {
        IndicatorPercentages.validateLaunch(kind, values, requireAll)
        return restore(kind, UUID.randomUUID(), periodId, sectorId, values, author, now.truncatedTo(ChronoUnit.MICROS), now.truncatedTo(ChronoUnit.MICROS))
    }

    fun restore(kind: IndicatorKind, id: UUID, periodId: UUID, sectorId: UUID, values: Map<String, Double?>, author: UUID?, created: Instant?, updated: Instant?): IndicatorRecord = when (kind) {
        IndicatorKind.COMPLIANCE -> ComplianceIndicator(id, periodId, sectorId, values["completeWristband"], values["patientCommunication"], values["medicationIdentified"], values["handHygieneAdherence"], values["fallRiskAssessment"], values["pressureInjuryRiskAssessment"], values["fallRiskAssessmentAdmission"], values["pressureInjuryRiskAssessmentAdmission"], author, created, updated)
        IndicatorKind.FALL_RISK -> FallRiskAssessment(id, periodId, sectorId, values["assessedOnAdmission"], values["highRisk"], values["mediumRisk"], values["lowRisk"], author, created, updated)
        IndicatorKind.PRESSURE_INJURY -> PressureInjuryRiskAssessment(id, periodId, sectorId, values["assessedOnAdmission"], values["veryHigh"], values["highRisk"], values["mediumRisk"], values["lowRisk"], values["moderateRisk"], values["notAssessed"], author, created, updated)
    }
}
