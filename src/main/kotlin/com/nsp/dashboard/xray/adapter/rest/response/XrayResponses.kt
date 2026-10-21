package com.nsp.dashboard.xray.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonInclude
import java.time.Instant
import java.util.UUID

data class XrayScopeResponse(val year: Int, val from: Int, val to: Int, val sector: String?)
data class XrayMetricsResponse(val completude: Double?, val conciliacao: Double?, val naMeta: Double?, val cells: Int, val inTarget: Int, val criticos: Int, val hospMean: Map<String, Double?>, val byDim: Map<String, Map<String, Int>>)
data class XraySummaryMetricsResponse(val byDim: Map<String, Map<String, Int>>, val criticos: Int, val completude: Double?, val naMeta: Double?, val conciliacao: Double?)
data class XrayUnitsResponse(val active: Int, val silent: Int, val unmonitored: Int, val names: List<String>)
data class XrayEvidenceResponse(val cols: List<String>, val rows: List<List<String>>, @get:JsonInclude(JsonInclude.Include.NON_NULL) val mark: List<Boolean>?)
data class XrayCellResponse(val v: Double, val m: Int, val avg: Double?, val status: String, val delta: Double?)
data class XrayPanoramaResponse(val sectorId: String, val sector: String, val cells: Map<String, XrayCellResponse>, val below: Int, val known: Int, val lastM: Int?)
data class XrayPriorityResponse(val sectorId: String, val sector: String, val key: String, val indicator: String, val value: Double, val month: Int, val target: Int, val score: Int, val reasons: List<String>)
data class XrayReadingSectionResponse(val tema: String, val mostra: String, val hipoteses: List<Any?>, val faltam: List<Any?>)
data class XrayReadingResponse(val resumo: String, val leituras: List<XrayReadingSectionResponse>, val prioridades: List<Any?>)
data class XrayEventResponse(val id: UUID, val ts: Instant, val kind: String, val runId: UUID?, val findingId: UUID?, val fp: String?, val userEmail: String, val userName: String, val statusFrom: String?, val statusTo: String?, val note: String?, val detail: String?)
data class XrayFindingResponse(val id: UUID, val runId: UUID, val fp: String, val dimension: String, val severity: String, val code: String,
    val sectorId: String?, val sector: String?, val indicator: String?, val period: String?, val title: String, val detail: String, val evidence: XrayEvidenceResponse?,
    val reopened: Boolean, val status: String, val note: String?, val updatedBy: String?, val updatedAt: Instant?, val firstSeen: Instant?,
    @get:JsonProperty("isNew") val isNew: Boolean, val seen: Int, val recurrent: Boolean)
data class XrayGoneResponse(val id: UUID, val fp: String, val dimension: String, val severity: String, val sector: String?, val indicator: String?, val period: String?, val title: String)
data class XrayPreviousResponse(val id: UUID, val createdAt: Instant, val number: Long)
data class XrayRunResponse(val id: UUID, val createdAt: Instant, val userEmail: String, val userName: String, val scope: XrayScopeResponse,
    val scopeKey: String, val scopeLabel: String, val months: List<Int>, val notLoaded: List<Int>, val units: XrayUnitsResponse, val metrics: XrayMetricsResponse,
    val panorama: List<XrayPanoramaResponse>, val priorities: List<XrayPriorityResponse>, val findings: List<XrayFindingResponse>, val gone: List<XrayGoneResponse>,
    val previous: XrayPreviousResponse?, val reports: List<XrayEventResponse>, val events: List<XrayEventResponse>, val narrative: XrayReadingResponse,
    val narrativeSource: String, val narrativeModel: String?, val narrativeAt: Instant, val narrativeBy: String, val durationMs: Long, val number: Long)
data class XrayRunSummaryResponse(val id: UUID, val createdAt: Instant, val userName: String, val scope: XrayScopeResponse, val scopeLabel: String,
    val metrics: XraySummaryMetricsResponse, val durationMs: Long, val narrativeSource: String, val number: Long)
data class XrayOccurrenceResponse(val runId: UUID, val createdAt: Instant, val title: String, val severity: String)
data class XrayFindingHistoryResponse(val id: UUID, val runId: UUID, val fp: String, val dimension: String, val severity: String, val code: String,
    val sectorId: String?, val sector: String?, val indicator: String?, val period: String?, val title: String, val detail: String, val evidence: XrayEvidenceResponse?,
    val reopened: Boolean, val status: String, val note: String?, val updatedBy: String?, val updatedAt: Instant?, val firstSeen: Instant?,
    val occurrences: List<XrayOccurrenceResponse>, val events: List<XrayEventResponse>)
data class XrayActionResponse(val ok: Boolean, val status: String, val note: String?, val updatedAt: Instant?, val updatedBy: String?)
data class XrayReportResponse(val ok: Boolean = true)
