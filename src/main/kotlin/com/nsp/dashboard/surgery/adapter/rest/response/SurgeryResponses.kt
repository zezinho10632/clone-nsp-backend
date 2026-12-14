package com.nsp.dashboard.surgery.adapter.rest.response

import java.time.Instant
import java.util.UUID

data class SurgeryConditionResponse(val key: String, val value: String)
data class SurgeryQuestionResponse(val key: String, val column: String, val label: String, val kind: String, val `when`: SurgeryConditionResponse?)
data class SurgeryMomentResponse(val id: String, val acronym: String, val title: String, val short: String, val questions: List<SurgeryQuestionResponse>)
data class SurgerySectorResponse(val code: String, val name: String)
data class SurgeryCatalogResponse(val meta: Int, val sectors: List<SurgerySectorResponse>, val units: List<String>, val answers: List<String>, val moments: List<SurgeryMomentResponse>)
data class ChecklistSummaryResponse(val id: String, val competence: String, val origin: String, val sector: String?, val unit: String?,
    val procedureDate: String?, val admissionDate: String?, val collectionDate: String?, val initials: String?, val record: String?,
    val userId: UUID?, val userName: String?, val createdAt: Instant?, val updatedAt: Instant?, val updatedBy: String?,
    val invalidDates: Any?, val sheet: String?, val row: Int?, val moments: Map<String,String>, val complete: Boolean, val compliance: Double?, val failures: Int)
data class ChecklistDetailResponse(val id: String, val competence: String, val origin: String, val sector: String?, val unit: String?,
    val procedureDate: String?, val admissionDate: String?, val collectionDate: String?, val initials: String?, val record: String?,
    val userId: UUID?, val userName: String?, val createdAt: Instant?, val updatedAt: Instant?, val updatedBy: String?,
    val invalidDates: Any?, val sheet: String?, val row: Int?, val moments: Map<String,String>, val complete: Boolean, val compliance: Double?, val failures: Int, val answers: Map<String,String>)
data class SurgeryScoreResponse(val yes: Int, val base: Int, val pct: Double?)
data class SurgeryCountResponse(val yes: Int, val no: Int, val na: Int, val empty: Int, val unfilled: Int, val base: Int, val pct: Double?)
data class SurgeryComplianceResponse(val overall: SurgeryScoreResponse, val hh: SurgeryScoreResponse, val cc: SurgeryScoreResponse)
data class SurgeryMonthResponse(val competence: String, val total: Int, val hh: Int, val cc: Int, val compliance: Double?)
data class SurgeryPerfectResponse(val n: Int, val pct: Double?, val hh: Double?, val cc: Double?)
data class SurgeryMomentStatsResponse(val id: String, val acronym: String, val title: String, val overall: SurgeryScoreResponse, val hh: SurgeryScoreResponse, val cc: SurgeryScoreResponse, val monthly: List<Double?>)
data class SurgeryQuestionStatsResponse(val key: String, val column: String, val label: String, val kind: String, val moment: String, val `when`: SurgeryConditionResponse?, val overall: SurgeryCountResponse, val hh: SurgeryCountResponse, val cc: SurgeryCountResponse, val monthly: List<Double?>)
data class SurgeryUnitResponse(val name: String, val n: Int, val compliance: Double?)
data class SurgeryWorstResponse(val key: String, val label: String, val moment: String, val pct: Double?, val no: Int, val base: Int)
data class SurgeryQualityResponse(val invalidDates: Int, val withoutSector: Int, val withoutUnit: Int)
data class SurgeryStatsResponse(val competences: List<String>, val total: Int, val hh: Int, val cc: Int, val withoutSector: Int,
    val byMonth: List<SurgeryMonthResponse>, val compliance: SurgeryComplianceResponse, val complete: Int, val inProgress: Int, val perfect: SurgeryPerfectResponse,
    val moments: List<SurgeryMomentStatsResponse>, val questions: List<SurgeryQuestionStatsResponse>, val units: List<SurgeryUnitResponse>, val worst: List<SurgeryWorstResponse>, val quality: SurgeryQualityResponse, val last: Instant?)
