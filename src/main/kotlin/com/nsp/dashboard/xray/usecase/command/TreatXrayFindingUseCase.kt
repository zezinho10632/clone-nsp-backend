package com.nsp.dashboard.xray.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.authorization.XrayAccessPolicy
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

data class TreatXrayFindingInput(val status: String?, val note: String?)
@Component
class TreatXrayFindingUseCase(private val repository: XrayRepositoryPort, private val access: XrayAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(id: UUID, input: TreatXrayFindingInput): XrayTrack {
        val user = access.requireAccess(); repository.lockWrites()
        val occurrence = repository.finding(id) ?: throw XrayMissing("Achado não encontrado")
        val f = occurrence.finding
        val status = input.status?.takeIf { it in XrayNumbers.statuses } ?: throw XrayBadRequest("Situação inválida")
        val note = input.note.orEmpty().trim()
        if (note.length < 5) throw XrayBadRequest("Escreva o que foi feito ou verificado (mínimo de 5 caracteres)")
        if (note.length > 1000) throw XrayBadRequest("Anotação muito longa")
        val track = repository.tracks(listOf(f.fp)).getValue(f.fp); val ts = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val updated = track.copy(status = status, note = note, updatedAt = ts, updatedBy = user.name)
        repository.saveTrack(updated)
        repository.appendEvent(XrayEvent(ts = ts, kind = "tratamento", runId = occurrence.runId, findingId = id, fp = f.fp, userEmail = user.email, userName = user.name, statusFrom = track.status, statusTo = status, note = note, detail = "${f.sector?.let { "$it · " } ?: ""}${f.title}"))
        val year = repository.run(occurrence.runId)!!.analysis.scope.year
        val month = XrayNumbers.months.indexOf(f.period?.substringBefore('/')).takeIf { it >= 0 }?.plus(1)
        audit.execute(RegisterAuditEntryInput(AuditAction.XRAY_FINDING, "Raio-X", "${f.title}: ${XrayNumbers.statuses[track.status]} → ${XrayNumbers.statuses[status]}. $note", periodMonth = month, periodYear = year, sectorName = f.sector))
        return updated
    }
}
