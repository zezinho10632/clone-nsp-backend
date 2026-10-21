package com.nsp.dashboard.xray.usecase.port

import com.nsp.dashboard.xray.domain.*
import java.util.UUID

interface XrayRepositoryPort {
    /** Serializa criação e tratamento inclusive para fps ainda inexistentes; mesma transação da auditoria. */
    fun lockWrites()
    fun insertRun(run: XrayRun)
    fun updateReading(run: XrayRun)
    fun run(id: UUID): XrayRun?
    fun listRuns(): List<XrayRun>
    fun previous(run: XrayRun): XrayRun?
    fun insertFinding(occurrence: XrayOccurrence)
    fun finding(id: UUID): XrayOccurrence?
    fun findings(runId: UUID): List<XrayOccurrence>
    fun occurrences(fp: String): List<XrayOccurrence>
    fun tracks(fps: List<String>): Map<String, XrayTrack>
    fun saveTrack(track: XrayTrack)
    fun appendEvent(event: XrayEvent)
    fun events(runId: UUID? = null, fp: String? = null, kind: String? = null, limit: Int? = null): List<XrayEvent>
}
fun interface XrayDataPort { fun load(year: Int): XrayData }
