package com.nsp.dashboard.monitoring.adapter.rest.response

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class MonitoringUserResponse(val id: UUID, val name: String, val email: String)
data class MonitoringOfflineUsagePersonResponse(val userId: UUID, val name: String, val total: Int, val offline: Int)
data class MonitoringOfflineUsageUnitResponse(val sectorId: UUID, val sectorName: String, val total: Int, val offline: Int, val people: List<MonitoringOfflineUsagePersonResponse>)
data class MonitoringOfflineUsageResponse(val competence: String, val total: Int, val offline: Int, val units: List<MonitoringOfflineUsageUnitResponse>)
data class MonitoringSectorResponse(val id: UUID, val name: String)
data class MonitoringSentResponse(val at: Instant, val by: UUID, val byName: String, val done: Int, val quota: Int)
data class MonitoringApprovalResponse(val at: Instant, val by: UUID, val byName: String)
data class MonitoringMetaProgressResponse(val done: Int, val quota: Int)
data class MonitoringProgressResponse(val metas: Map<String, MonitoringMetaProgressResponse>, val done: Int, val quota: Int)
data class MonitoringDistributionResponse(val competence: String, val sectorId: UUID, val responsible: MonitoringUserResponse, val quotas: Map<String, Int>, val extra: Set<UUID>, val sent: MonitoringSentResponse?, val approved: MonitoringApprovalResponse?, val hygieneResponsible: MonitoringUserResponse?)
data class MonitoringIndicatorChoiceResponse(val questionKey: String, val by: UUID, val byName: String, val at: Instant)
data class MonitoringIndicatorChoiceResultResponse(val indicatorChoices: Map<String, MonitoringIndicatorChoiceResponse>, val result: MonitoringResultResponse)
data class MonitoringUnitResponse(val sector: MonitoringSectorResponse, val competence: String, val quotas: Map<String, Int>, val responsible: MonitoringUserResponse, val sent: MonitoringSentResponse?, val approved: MonitoringApprovalResponse?, val closed: Boolean, val progress: MonitoringProgressResponse, val changes: Int, val result: MonitoringResultResponse, val indicatorChoices: Map<String, MonitoringIndicatorChoiceResponse>,
    /** Regras da unidade na competência, já resolvidas pelo servidor: perfil de perguntas (`standard` ou `neonatal`) e se é UTI. */
    val profile: String, val intensiveCare: Boolean, val hygieneResponsible: MonitoringUserResponse?, val hygieneOnly: Boolean)
data class MonitoringEntryResponse(
    val id: UUID, val kind: String, val competence: String, val sectorId: UUID,
    val name: String?, val record: String?, val bed: String?, val admissionDate: LocalDate?, val monitoringDate: LocalDate?,
    val answers: Map<String, Map<String, String>>, val notApplicable: Map<String, Boolean>,
    val professional: String?, val shift: String?, val adornment: String?, val moments: Map<String, String>, val technique: String?,
    val createdBy: MonitoringUserResponse, val createdAt: Instant, val updatedBy: MonitoringUserResponse, val updatedAt: Instant, val deleted: Boolean, val fieldsVersion: Long,
)
data class MonitoringFixResponse(val id: UUID, val entryId: UUID, val sectorId: UUID, val sector: String, val competence: String, val patient: String, val field: String, val question: String, val before: String?, val after: String?, val reason: String?, val afterSend: Boolean, val userId: UUID, val userName: String, val userEmail: String, val at: Instant)
data class MonitoringEntriesResponse(val sector: MonitoringSectorResponse, val quotas: Map<String, Int>, val sent: MonitoringSentResponse?, val approved: MonitoringApprovalResponse?, val closed: Boolean, val responsible: MonitoringUserResponse, val users: Map<UUID, String>, val entries: List<MonitoringEntryResponse>, val fixes: List<MonitoringFixResponse>, val progress: MonitoringProgressResponse,
    /** Regras da unidade na competência, como em MonitoringUnitResponse. */
    val profile: String, val intensiveCare: Boolean, val hygieneResponsible: MonitoringUserResponse?, val hygieneOnly: Boolean)
data class MonitoringQuestionResponse(val key: String, val text: String, val type: String, val percentage: Boolean, val options: List<String>, val active: Boolean, val optional: Boolean, val group: String?, val `when`: List<String>?, val locked: Boolean)
data class MonitoringFieldsResponse(val version: Long, val metas: Map<String, List<MonitoringQuestionResponse>>, val updatedBy: MonitoringUserResponse?, val updatedAt: Instant?, val changes: List<String>, val neonatal: Map<String, List<MonitoringQuestionResponse>>)
data class MonitoringQuestionResultResponse(val key: String, val text: String, val type: String, val percentage: Boolean, val group: String?, val yes: Int, val no: Int, val notApplicable: Int, val valid: Int, val percent: Double?)
data class MonitoringMetaResultResponse(val percent: Double?, val questions: List<MonitoringQuestionResultResponse>)
data class MonitoringOpportunityResponse(val observed: Int, val cleaned: Int, val percent: Double?)
data class MonitoringHygieneResponse(val total: MonitoringOpportunityResponse, val byProfessional: Map<String, MonitoringOpportunityResponse>, val byMoment: Map<String, MonitoringOpportunityResponse>, val correctTechnique: Double?, val adornmentCount: Int, val adornmentPercent: Double?)
data class MonitoringRiskResponse(val responses: Int, val assessed: Int, val assessedOnAdmission: Double?, val levels: Map<String, Double?>, val levelCounts: Map<String, Int>)
data class MonitoringComplianceResponse(val completeWristband: Double?, val patientCommunication: Double?, val medicationIdentified: Double?, val handHygieneAdherence: Double?, val fallRiskAssessmentAdmission: Double?, val fallRiskAssessment: Double?, val pressureInjuryRiskAssessmentAdmission: Double?, val pressureInjuryRiskAssessment: Double?)
data class MonitoringFallRiskResponse(val assessedOnAdmission: Double?, val highRisk: Double?, val mediumRisk: Double?, val lowRisk: Double?)
data class MonitoringPressureInjuryRiskResponse(val assessedOnAdmission: Double?, val veryHigh: Double?, val highRisk: Double?, val moderateRisk: Double?, val lowRisk: Double?, val notAssessed: Double?, val mediumRisk: Double?)
data class MonitoringResultResponse(val complianceIndicator: MonitoringComplianceResponse, val fallRisk: MonitoringFallRiskResponse, val pressureInjuryRisk: MonitoringPressureInjuryRiskResponse)
data class MonitoringRecordResponse(
    val id: UUID, val kind: String, val sector: MonitoringSectorResponse, val responsible: MonitoringUserResponse,
    val name: String?, val record: String?, val bed: String?, val admissionDate: LocalDate?, val monitoringDate: LocalDate?,
    val professional: String?, val shift: String?, val metas: Map<String, String>, val done: Boolean?,
    val author: MonitoringUserResponse, val createdAt: Instant, val updatedBy: MonitoringUserResponse, val updatedAt: Instant, val changed: Boolean, val fixes: Int,
)
data class MonitoringPanelResponse(val metas: Map<String, MonitoringMetaResultResponse>, val result: MonitoringResultResponse, val hygiene: MonitoringHygieneResponse, val fallRisk: MonitoringRiskResponse, val pressureInjuryRisk: MonitoringRiskResponse, val units: List<MonitoringUnitResponse>, val records: List<MonitoringRecordResponse>, val fixes: List<MonitoringFixResponse>,
    /** Meta 7.1 (só unidades neonatais): contagens por pergunta, sem % geral; nulo quando nenhuma unidade da visão é neonatal. */
    val specificCare: MonitoringMetaResultResponse? = null)
data class MonitoringSendResponse(val sent: MonitoringSentResponse, val progress: MonitoringProgressResponse, val result: MonitoringResultResponse)
data class MonitoringApproveResponse(val approved: MonitoringApprovalResponse, val result: MonitoringResultResponse)

data class MonitoringSectorRuleEntryResponse(val value: String, val validFrom: String?, val changedBy: String, val changedAt: java.time.Instant)
/** `defined` falso = ninguém definiu: vale o padrão (perguntas) ou a sugestão pelo nome (tipo da unidade). */
data class MonitoringSectorRuleStateResponse(val value: String, val validFrom: String?, val defined: Boolean, val history: List<MonitoringSectorRuleEntryResponse>)
data class MonitoringSectorRuleRowResponse(val sector: MonitoringSectorResponse, val rules: Map<String, MonitoringSectorRuleStateResponse>)
data class MonitoringSectorRuleAffectedMonthResponse(val competence: String, val entries: Int, val sent: Boolean, val approved: Boolean)
data class MonitoringSectorRuleChangeResponse(val affected: List<MonitoringSectorRuleAffectedMonthResponse>, val blocked: Boolean)
