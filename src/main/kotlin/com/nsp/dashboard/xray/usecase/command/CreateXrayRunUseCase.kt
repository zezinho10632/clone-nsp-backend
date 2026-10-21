package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.*
import com.nsp.dashboard.xray.usecase.query.GetXrayRunQuery
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class CreateXrayRunInput(val year: Int?, val from: Int? = null, val to: Int? = null, val sectorId: UUID? = null)

@Component
class CreateXrayRunUseCase(private val repository: XrayRepositoryPort, private val data: XrayDataPort,
    private val access: XrayAccessPolicy, private val audit: RegisterAuditEntryUseCase, private val full: GetXrayRunQuery, private val clock: Clock) {
    @Transactional
    fun execute(input: CreateXrayRunInput): XrayFullRun {
        val user = access.requireAccess()
        val scope = XrayScope(input.year ?: throw XrayBadRequest("Ano inválido"), input.from?.takeUnless { it == 0 } ?: 1, input.to?.takeUnless { it == 0 } ?: 12, input.sectorId?.toString()).also { it.validate() }
        val start = System.nanoTime()
        repository.lockWrites()
        val d = data.load(scope.year)
        val sectorName = d.sectors.find { it.id == scope.sector }?.name
        if (scope.sector != null && sectorName == null) throw XrayBadRequest("Unidade inexistente")
        val result = XrayAnalyzer.analyze(d, scope); val label = scope.label(sectorName, result.months)
        val reading = XrayRuleReading.read(result, label)
        val ts = clock.instant().truncatedTo(ChronoUnit.MICROS); val id = UUID.randomUUID()
        repository.insertRun(XrayRun(id, ts, user.email, user.name, scope.key(), label, result, reading, "regras", ts, "Sistema (Raio-X)", durationMs = (System.nanoTime() - start) / 1_000_000))
        val tracks = repository.tracks(result.findings.map { it.fp })
        result.findings.forEachIndexed { ordinal, f ->
            val track = tracks[f.fp]; val reopened = track?.status == "resolvido" && f.severity != "positivo"
            val occurrence = XrayOccurrence(UUID.randomUUID(), id, f, reopened, ordinal); repository.insertFinding(occurrence)
            if (track == null) repository.saveTrack(XrayTrack(f.fp, ts, id, id, status = if (f.severity == "positivo") "resolvido" else "aberto"))
            else {
                repository.saveTrack(if (reopened) track.copy(lastRun = id, seen = track.seen + 1, status = "aberto", updatedAt = ts, updatedBy = "Sistema (Raio-X)", note = "Reaberto: o achado voltou a aparecer na nova execução.") else track.copy(lastRun = id, seen = track.seen + 1))
                if (reopened) repository.appendEvent(XrayEvent(ts = ts, kind = "reabertura", runId = id, findingId = occurrence.id, fp = f.fp, userEmail = "sistema", userName = "Sistema (Raio-X)", statusFrom = "resolvido", statusTo = "aberto", detail = f.title, note = "O achado marcado como resolvido voltou a aparecer."))
            }
        }
        val c = result.metrics.byDim
        val detail = "$label: ${c.getValue("consistencia").getValue("total")} de consistência, ${c.getValue("desempenho").getValue("total")} de desempenho, ${c.getValue("problemas").getValue("total")} problemas"
        repository.appendEvent(XrayEvent(ts = ts, kind = "execucao", runId = id, userEmail = user.email, userName = user.name, detail = detail))
        audit.execute(RegisterAuditEntryInput(AuditAction.XRAY_RUN, "Raio-X", "${scope.from.toString().padStart(2, '0')}-${scope.to.toString().padStart(2, '0')}/${scope.year} · $detail", periodYear = scope.year, sectorName = sectorName))
        return full.execute(id)
    }
}
