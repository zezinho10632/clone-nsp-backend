package com.nsp.dashboard.birth.adapter.rest.response

import java.util.UUID

data class BirthQuestionResponse(val key: String, val column: String, val label: String, val kind: String, val type: String,
    val options: List<String>?, val detail: String?, val detailLabel: String?)
data class BirthMomentResponse(val id: String, val acronym: String, val title: String, val short: String, val questions: List<BirthQuestionResponse>)
data class BirthCatalogResponse(val meta: Int, val risks: List<String>, val categories: List<String>, val signatures: List<String>,
    val signatureLabels: Map<String,String>, val moments: List<BirthMomentResponse>)
data class BirthSummaryResponse(val id: String, val competence: String, val origin: String, val birthDate: String?, val collectionDate: String?,
    val initials: String?, val record: String?, val row: Int?, val responsible: String?, val userId: UUID?,
    val createdAt: String?, val updatedAt: String?, val updatedBy: String?, val moments: Map<String,String>,
    val fill: Double?, val filled: Int, val compliance: Double?, val failures: Int, val risk: String?)
data class BirthDetailResponse(val id: String, val competence: String, val origin: String, val birthDate: String?, val collectionDate: String?,
    val initials: String?, val record: String?, val row: Int?, val responsible: String?, val userId: UUID?,
    val createdAt: String?, val updatedAt: String?, val updatedBy: String?, val moments: Map<String,String>,
    val fill: Double?, val filled: Int, val compliance: Double?, val failures: Int, val risk: String?,
    val answers: Map<String,String>, val details: Map<String,String>, val multi: Map<String,List<String>>, val bloodLossMl: Double?, val bloodLossIc: Double?)
data class BirthFillResponse(val done: Int, val total: Int, val pct: Double?)
data class BirthScoreResponse(val yes: Int, val base: Int, val pct: Double?)
data class BirthRangeResponse(val label: String, val n: Int)
data class BirthMonthResponse(val competence: String, val total: Int, val fill: Double?, val compliance: Double?, val complete: Int, val blank: Int)
data class BirthMomentStatsResponse(val id: String, val acronym: String, val title: String, val fill: BirthFillResponse, val compliance: BirthScoreResponse,
    val monthlyFill: List<Double?>, val monthlyCompliance: List<Double?>)
data class BirthOptionResponse(val value: String, val n: Int, val pct: Double?)
data class BirthQuestionStatsResponse(val key: String, val column: String, val label: String, val kind: String, val type: String, val moment: String,
    val filled: Int, val fill: Double?, val monthlyFill: List<Double?>, val yes: Int?, val no: Int?, val yesPct: Double?, val compliance: Double?,
    val monthlyCompliance: List<Double?>?, val options: List<BirthOptionResponse>?, val all: Int?)
data class BirthResponsibleResponse(val name: String, val n: Int, val fill: Double?, val compliance: Double?)
data class BirthWorstResponse(val key: String, val label: String, val moment: String, val pct: Double?, val no: Int, val base: Int)
data class BirthLeastFilledResponse(val key: String, val label: String, val moment: String, val pct: Double?, val missing: Int)
data class BirthBloodLossResponse(val n: Int, val mean: Long?, val max: Double?)
data class BirthFilterResponse(val from: String?, val to: String?, val responsible: String?)
data class BirthStatsResponse(val filters: BirthFilterResponse, val competences: List<String>, val total: Int, val items: Int,
    val fill: BirthFillResponse, val compliance: BirthScoreResponse, val complete: Int, val completePct: Double?, val blank: Int, val partial: Int,
    val ranges: List<BirthRangeResponse>, val byMonth: List<BirthMonthResponse>, val moments: List<BirthMomentStatsResponse>, val questions: List<BirthQuestionStatsResponse>,
    val responsibles: List<BirthResponsibleResponse>, val worst: List<BirthWorstResponse>, val leastFilled: List<BirthLeastFilledResponse>, val bloodLoss: BirthBloodLossResponse)
