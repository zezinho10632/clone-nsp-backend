package com.nsp.dashboard.xray.adapter.rest

import com.nsp.dashboard.xray.adapter.rest.request.*
import com.nsp.dashboard.xray.adapter.rest.response.*
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.command.*

object XrayMapper {
    fun input(r: CreateXrayRunRequest) = CreateXrayRunInput(r.year,r.from,r.to,r.sectorId)
    fun input(r: TreatXrayFindingRequest) = TreatXrayFindingInput(r.status,r.note)
    fun input(r: RegisterXrayReportRequest) = RegisterXrayReportInput(r.filename,r.pages)
    private fun scope(s: XrayScope) = XrayScopeResponse(s.year,s.from,s.to,s.sector)
    fun event(e: XrayEvent) = XrayEventResponse(e.id,e.ts,e.kind,e.runId,e.findingId,e.fp,e.userEmail,e.userName,e.statusFrom,e.statusTo,e.note,e.detail)
    private fun evidence(e: XrayEvidence?) = e?.let { XrayEvidenceResponse(it.cols,it.rows,it.mark) }
    fun finding(t: XrayTrackedFinding): XrayFindingResponse {
        val o=t.occurrence; val f=o.finding; val track=t.track
        return XrayFindingResponse(o.id,o.runId,f.fp,f.dimension,f.severity,f.code,f.sectorId,f.sector,f.indicator,f.period,f.title,f.detail,evidence(f.evidence),o.reopened,track?.status ?: "aberto",track?.note,track?.updatedBy,track?.updatedAt,track?.firstSeen,t.isNew,track?.seen ?: 1,t.recurrent)
    }
    fun summary(r: XrayRun): XrayRunSummaryResponse {
        val m=r.analysis.metrics
        return XrayRunSummaryResponse(r.id,r.createdAt,r.userName,scope(r.analysis.scope),r.scopeLabel,XraySummaryMetricsResponse(m.byDim,m.criticos,m.completude,m.naMeta,m.conciliacao),r.durationMs,r.narrativeSource,r.number)
    }
    fun full(full: XrayFullRun): XrayRunResponse {
        val r=full.run; val a=r.analysis; val u=a.units; val m=a.metrics; val n=r.narrative
        val events=full.events.map(::event)
        return XrayRunResponse(r.id,r.createdAt,r.userEmail,r.userName,scope(a.scope),r.scopeKey,r.scopeLabel,a.months,a.notLoaded,
            XrayUnitsResponse(u.active,u.silent,u.unmonitored,u.names),XrayMetricsResponse(m.completude,m.conciliacao,m.naMeta,m.cells,m.inTarget,m.criticos,m.hospMean,m.byDim),
            a.panorama.map { p -> XrayPanoramaResponse(p.sectorId,p.sector,p.cells.mapValues { (_, c) -> XrayCellResponse(c.v,c.m,c.avg,c.status,c.delta) },p.below,p.known,p.lastM) },
            a.priorities.map { p -> XrayPriorityResponse(p.sectorId,p.sector,p.key,p.indicator,p.value,p.month,p.target,p.score,p.reasons) },full.findings.map(::finding),
            full.gone.map { o -> val f=o.finding; XrayGoneResponse(o.id,f.fp,f.dimension,f.severity,f.sector,f.indicator,f.period,f.title) },
            full.previous?.let { XrayPreviousResponse(it.id,it.createdAt,it.number) },events.filter { it.kind=="relatorio" },events,
            XrayReadingResponse(n.resumo,n.leituras.map { XrayReadingSectionResponse(it.tema,it.mostra,it.hipoteses,it.faltam) },n.prioridades),r.narrativeSource,r.narrativeModel,r.narrativeAt,r.narrativeBy,r.durationMs,r.number)
    }
    fun history(h: XrayFindingHistory): XrayFindingHistoryResponse {
        val o=h.occurrence; val f=o.finding; val t=h.track
        return XrayFindingHistoryResponse(o.id,o.runId,f.fp,f.dimension,f.severity,f.code,f.sectorId,f.sector,f.indicator,f.period,f.title,f.detail,evidence(f.evidence),o.reopened,t?.status ?: "aberto",t?.note,t?.updatedBy,t?.updatedAt,t?.firstSeen,h.occurrences.map { (o, ts) -> XrayOccurrenceResponse(o.runId,ts,o.finding.title,o.finding.severity) },h.events.map(::event))
    }
    fun action(t: XrayTrack) = XrayActionResponse(true,t.status,t.note,t.updatedAt,t.updatedBy)
}
