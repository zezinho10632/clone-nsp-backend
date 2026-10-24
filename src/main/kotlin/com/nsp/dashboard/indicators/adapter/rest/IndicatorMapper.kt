package com.nsp.dashboard.indicators.adapter.rest

import com.nsp.dashboard.indicators.adapter.rest.request.*
import com.nsp.dashboard.indicators.adapter.rest.response.*
import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.command.*
import com.nsp.dashboard.indicators.usecase.query.RiskSumIssue

object IndicatorMapper {
    fun toInput(r: CreateComplianceIndicatorRequest) = IndicatorInput(r.periodId, r.sectorId, linkedMapOf("completeWristband" to r.completeWristband, "patientCommunication" to r.patientCommunication, "medicationIdentified" to r.medicationIdentified, "handHygieneAdherence" to r.handHygieneAdherence, "fallRiskAssessment" to r.fallRiskAssessment, "pressureInjuryRiskAssessment" to r.pressureInjuryRiskAssessment, "fallRiskAssessmentAdmission" to r.fallRiskAssessmentAdmission, "pressureInjuryRiskAssessmentAdmission" to r.pressureInjuryRiskAssessmentAdmission))
    fun toInput(r: CreateFallRiskAssessmentRequest) = IndicatorInput(r.periodId, r.sectorId, linkedMapOf("assessedOnAdmission" to r.assessedOnAdmission, "highRisk" to r.highRisk, "mediumRisk" to r.mediumRisk, "lowRisk" to r.lowRisk))
    fun toInput(r: CreatePressureInjuryRiskAssessmentRequest) = IndicatorInput(r.periodId, r.sectorId, linkedMapOf("assessedOnAdmission" to r.assessedOnAdmission, "veryHigh" to r.veryHigh, "highRisk" to r.highRisk, "mediumRisk" to r.mediumRisk, "lowRisk" to r.lowRisk, "moderateRisk" to r.moderateRisk, "notAssessed" to r.notAssessed))
    fun toInput(r: UpdateComplianceIndicatorRequest): Map<String, Double?> = linkedMapOf("completeWristband" to r.completeWristband, "patientCommunication" to r.patientCommunication, "medicationIdentified" to r.medicationIdentified, "handHygieneAdherence" to r.handHygieneAdherence, "fallRiskAssessment" to r.fallRiskAssessment, "pressureInjuryRiskAssessment" to r.pressureInjuryRiskAssessment, "fallRiskAssessmentAdmission" to r.fallRiskAssessmentAdmission, "pressureInjuryRiskAssessmentAdmission" to r.pressureInjuryRiskAssessmentAdmission).filter { (key, value) -> value != null || key in r.suppliedAdmissions }
    fun toInput(r: UpdateFallRiskAssessmentRequest): Map<String, Double?> = linkedMapOf("assessedOnAdmission" to r.assessedOnAdmission, "highRisk" to r.highRisk, "mediumRisk" to r.mediumRisk, "lowRisk" to r.lowRisk).filterValues { it != null }
    fun toInput(r: UpdatePressureInjuryRiskAssessmentRequest): Map<String, Double?> = linkedMapOf("assessedOnAdmission" to r.assessedOnAdmission, "veryHigh" to r.veryHigh, "highRisk" to r.highRisk, "mediumRisk" to r.mediumRisk, "lowRisk" to r.lowRisk, "moderateRisk" to r.moderateRisk, "notAssessed" to r.notAssessed).filterValues { it != null }
    fun toResponse(r: IndicatorRecord): Any = when (r) {
        is ComplianceIndicator -> ComplianceIndicatorResponse(r.id, r.periodId, r.sectorId, r.completeWristband, r.patientCommunication, r.medicationIdentified, r.handHygieneAdherence, r.fallRiskAssessment, r.pressureInjuryRiskAssessment, r.fallRiskAssessmentAdmission, r.pressureInjuryRiskAssessmentAdmission, r.createdBy, r.createdAt, r.updatedAt)
        is FallRiskAssessment -> FallRiskAssessmentResponse(r.id, r.periodId, r.sectorId, r.assessedOnAdmission, r.highRisk, r.mediumRisk, r.lowRisk, r.createdBy, r.createdAt, r.updatedAt)
        is PressureInjuryRiskAssessment -> PressureInjuryRiskAssessmentResponse(r.id, r.periodId, r.sectorId, r.assessedOnAdmission, r.veryHigh, r.highRisk, r.mediumRisk, r.lowRisk, r.moderateRisk, r.notAssessed, r.createdBy, r.createdAt, r.updatedAt)
        else -> error("Tipo de indicador desconhecido")
    }
    fun toResponse(r: IndicatorBatchResult) = IndicatorBatchResponse(r.total, r.created, r.updated, r.duplicates, r.items.map { IndicatorBatchItemResponse(it.index, it.status) })
    fun toRiskSumIssueResponse(r: RiskSumIssue) = RiskSumIssueResponse(r.recordId, r.periodId, r.sectorId, r.sectorName, r.year, r.month, r.sum)
    // Tipos explícitos preservam o JSON e permitem schemas concretos no OpenAPI.
    fun toComplianceIndicatorResponse(record: IndicatorRecord): ComplianceIndicatorResponse = toResponse(record) as ComplianceIndicatorResponse
    fun toFallRiskAssessmentResponse(record: IndicatorRecord): FallRiskAssessmentResponse = toResponse(record) as FallRiskAssessmentResponse
    fun toPressureInjuryRiskAssessmentResponse(record: IndicatorRecord): PressureInjuryRiskAssessmentResponse = toResponse(record) as PressureInjuryRiskAssessmentResponse

}
