package com.nsp.dashboard.xray

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import java.util.UUID

class FakeXrayRepository : XrayRepositoryPort {
    val runs = linkedMapOf<UUID, XrayRun>()
    val findings = linkedMapOf<UUID, XrayOccurrence>()
    val tracks = linkedMapOf<String, XrayTrack>()
    val events = mutableListOf<XrayEvent>()
    override fun lockWrites() = Unit
    override fun insertRun(run: XrayRun) { runs[run.id] = run.copy(number = runs.size + 1L) }
    override fun updateReading(run: XrayRun) { runs[run.id] = run }
    override fun run(id: UUID) = runs[id]
    override fun listRuns() = runs.values.reversed().take(60)
    override fun previous(run: XrayRun) = runs.values.takeWhile { it.id != run.id }.lastOrNull { it.scopeKey == run.scopeKey }
    override fun insertFinding(occurrence: XrayOccurrence) { findings[occurrence.id] = occurrence }
    override fun finding(id: UUID) = findings[id]
    override fun findings(runId: UUID) = findings.values.filter { it.runId == runId }.sortedBy { it.ordinal }
    override fun occurrences(fp: String) = findings.values.filter { it.finding.fp == fp }.reversed()
    override fun tracks(fps: List<String>) = tracks.filterKeys { it in fps }
    override fun saveTrack(track: XrayTrack) { tracks[track.fp] = track }
    override fun appendEvent(event: XrayEvent) { events += event }
    override fun events(runId: UUID?, fp: String?, kind: String?, limit: Int?) = events.reversed().filter { (runId == null || it.runId == runId) && (fp == null || it.fp == fp) && (kind == null || it.kind == kind) }.take(limit ?: Int.MAX_VALUE)
}
