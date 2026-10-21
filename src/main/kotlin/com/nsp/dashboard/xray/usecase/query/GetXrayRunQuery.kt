package com.nsp.dashboard.xray.usecase.query

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class GetXrayRunQuery(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy) {
    @Transactional(readOnly = true)
    fun execute(id: UUID): XrayFullRun {
        access.requireAccess()
        val run = repository.run(id) ?: throw XrayMissing("Execução não encontrada")
        val fs = repository.findings(id); val tracks = repository.tracks(fs.map { it.finding.fp })
        val prev = repository.previous(run); val prevFs = prev?.let { repository.findings(it.id) }.orEmpty()
        val fps = fs.map { it.finding.fp }.toSet(); val prevFps = prevFs.map { it.finding.fp }.toSet()
        return XrayFullRun(run.copy(analysis = run.analysis.copy(findings = fs.map { it.finding })), fs.map { f ->
            val track = tracks[f.finding.fp]; XrayTrackedFinding(f, track, track?.firstRun == id, f.finding.fp in prevFps)
        }, prevFs.filter { it.finding.fp !in fps && it.finding.severity != "positivo" }, prev, repository.events(runId = id))
    }
}
