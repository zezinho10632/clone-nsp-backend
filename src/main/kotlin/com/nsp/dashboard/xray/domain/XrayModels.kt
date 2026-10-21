package com.nsp.dashboard.xray.domain

import com.nsp.dashboard.shared.domain.DomainException
import java.time.Instant
import java.util.UUID

class XrayBadRequest(message: String) : DomainException("BAD_REQUEST", message)
class XrayMissing(message: String) : DomainException("NOT_FOUND", message)
class XrayAiUnavailable(message: String) : DomainException("XRAY_AI_UNAVAILABLE", message)
class XrayAiInvalid : DomainException("XRAY_AI_INVALID", "A IA devolveu uma leitura em formato inválido. Tente novamente.")

data class XrayScope(val year: Int, val from: Int = 1, val to: Int = 12, val sector: String? = null) {
    fun validate() {
        if (year !in 2000..2100) throw XrayBadRequest("Ano inválido")
        if (from !in 1..12 || to !in from..12) throw XrayBadRequest("Meses inválidos")
    }
    fun key() = "$year|$from|$to|${sector ?: "all"}"
    fun label(sectorName: String?, months: List<Int> = emptyList()): String {
        val first = months.firstOrNull() ?: from; val last = months.lastOrNull() ?: to
        return "${if (sector != null) sectorName else "Todas as unidades"} · ${XrayNumbers.longMonths[first - 1]}${if (first == last) "" else " a ${XrayNumbers.longMonths[last - 1]}"} de $year"
    }
}
data class XraySector(val id: String, val name: String)
data class XrayRow(val sectorId: String, val year: Int, val month: Int, val values: Map<String, Double?>)
data class XrayItem(val sectorId: String, val year: Int, val month: Int, val kind: String, val refId: String, val qty: Double)
data class XrayName(val id: String, val name: String)
data class XrayMonitoring(val comp: String, val sectorId: String, val compliance: Map<String, Double?>)
data class XrayData(
    val sectors: List<XraySector>, val compliance: List<XrayRow> = emptyList(),
    val fallRisk: List<XrayRow> = emptyList(), val lpRisk: List<XrayRow> = emptyList(),
    val notifTotal: List<XrayRow> = emptyList(), val notifAuto: List<XrayRow> = emptyList(),
    val adverseEvents: List<XrayRow> = emptyList(), val notifItems: List<XrayItem> = emptyList(),
    val names: Map<String, List<XrayName>> = emptyMap(), val monitorSent: List<XrayMonitoring> = emptyList(),
)
data class XrayEvidence(val cols: List<String>, val rows: List<List<String>>, val mark: List<Boolean>? = null)
data class XrayFinding(
    val dimension: String, val code: String, val severity: String, val fp: String,
    val title: String, val detail: String, val sectorId: String? = null, val sector: String? = null,
    val indicator: String? = null, val period: String? = null, val evidence: XrayEvidence? = null,
)
data class XrayUnits(val active: Int, val silent: Int, val unmonitored: Int, val names: List<String>)
data class XrayMetrics(
    val completude: Double? = null, val conciliacao: Double? = null, val naMeta: Double? = null,
    val cells: Int = 0, val inTarget: Int = 0, val criticos: Int = 0,
    val hospMean: Map<String, Double?> = emptyMap(),
    val byDim: Map<String, Map<String, Int>> = XrayNumbers.dimensions.keys.associateWith { linkedMapOf("total" to 0, "positivo" to 0) },
)
data class XrayCell(val v: Double, val m: Int, val avg: Double?, val status: String, val delta: Double?)
data class XrayPanorama(val sectorId: String, val sector: String, val cells: Map<String, XrayCell>, val below: Int, val known: Int, val lastM: Int?)
data class XrayPriority(val sectorId: String, val sector: String, val key: String, val indicator: String, val value: Double, val month: Int, val target: Int, val score: Int, val reasons: List<String>)
data class XrayAnalysis(val scope: XrayScope, val months: List<Int>, val notLoaded: List<Int>, val units: XrayUnits,
    val metrics: XrayMetrics = XrayMetrics(), val panorama: List<XrayPanorama> = emptyList(),
    val priorities: List<XrayPriority> = emptyList(), val findings: List<XrayFinding> = emptyList())
// Os arrays da leitura aceitam quaisquer valores, exatamente como validReading no motor.
data class XrayReadingSection(val tema: String, val mostra: String, val hipoteses: List<Any?>, val faltam: List<Any?>)
data class XrayReading(val resumo: String, val leituras: List<XrayReadingSection>, val prioridades: List<Any?>)

data class XrayRun(val id: UUID, val createdAt: Instant, val userEmail: String, val userName: String,
    val scopeKey: String, val scopeLabel: String, val analysis: XrayAnalysis, val narrative: XrayReading,
    val narrativeSource: String, val narrativeAt: Instant, val narrativeBy: String, val narrativeModel: String? = null,
    val durationMs: Long, val number: Long = 0)
data class XrayOccurrence(val id: UUID, val runId: UUID, val finding: XrayFinding, val reopened: Boolean = false, val ordinal: Int = 0)
data class XrayTrack(val fp: String, val firstSeen: Instant, val firstRun: UUID, val lastRun: UUID, val seen: Int = 1,
    val status: String = "aberto", val updatedAt: Instant? = null, val updatedBy: String? = null, val note: String? = null)
data class XrayEvent(val id: UUID = UUID.randomUUID(), val ts: Instant, val kind: String, val runId: UUID? = null,
    val findingId: UUID? = null, val fp: String? = null, val userEmail: String, val userName: String,
    val statusFrom: String? = null, val statusTo: String? = null, val note: String? = null, val detail: String? = null)
data class XrayTrackedFinding(val occurrence: XrayOccurrence, val track: XrayTrack?, val isNew: Boolean, val recurrent: Boolean)
data class XrayFullRun(val run: XrayRun, val findings: List<XrayTrackedFinding>, val gone: List<XrayOccurrence>, val previous: XrayRun?, val events: List<XrayEvent>)
data class XrayFindingHistory(val occurrence: XrayOccurrence, val track: XrayTrack?, val occurrences: List<Pair<XrayOccurrence, Instant>>, val events: List<XrayEvent>)
