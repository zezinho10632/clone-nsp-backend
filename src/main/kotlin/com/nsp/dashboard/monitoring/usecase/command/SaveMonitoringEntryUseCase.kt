package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import com.nsp.dashboard.shared.domain.RecordVersion
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class SaveMonitoringEntryInput(val id: UUID, val entry: MonitoringEntryData, val reason: String?, val baseUpdatedAt: Instant? = null, val offline: Boolean = false, val deviceAt: Instant? = null)

@Component
class SaveMonitoringEntryUseCase(
    private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional
    fun execute(input: SaveMonitoringEntryInput): MonitoringEntry {
        access.requireRead()
        val unit = access.unit(input.entry.competence, input.entry.sectorId, lock = true)
        repository.lockEntry(input.id)
        val old = repository.entry(input.id)
        val entry = input.entry.copy(name = if (input.entry.kind != "patient" || (old != null && input.entry.name == old.data.name))
            input.entry.name else input.entry.name?.let(com.nsp.dashboard.shared.domain.PatientInitials::of))
        access.require(if (old == null) "ENTRY_CREATE" else "ENTRY_UPDATE")
        if (old != null && (old.periodId != unit.periodId || old.data.kind != entry.kind)) throw ConflictException("Lançamento pertence a outra unidade, competência ou tipo")
        access.requireKind(unit, entry.kind, creating = old == null)
        old?.let(access::requireAuthor)
        val fields = repository.fields()
        val sectorName = access.period(unit.competence, unit.sectorId).sector.name
        // O lançamento é validado e rotulado pela configuração do perfil da unidade (neonatal ou padrão).
        val profileFields = fields.forProfile(repository.sectorRules().of(unit.sectorId, sectorName, unit.competence).profile)
        entry.validate(profileFields, old?.data)
        if (old?.deleted == true) throw ConflictException("Lançamento excluído não pode ser recriado")
        // Repetição de PUT já aplicado é um no-op: conserva autoria, horários e histórico.
        if (old != null && old.data == entry) return old
        // Só depois do no-op: um envio já aplicado repetido continua sem erro mesmo com a base antiga.
        old?.let { RecordVersion.requireBase(input.baseUpdatedAt, it.updatedAt) }
        val author = access.user(); val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        MonitoringCorrections.requireReason(MonitoringCorrections.needsReason(author.id, unit.sent != null, old), input.reason)
        val saved = MonitoringEntry(input.id, unit.periodId, entry, old?.createdBy ?: author, old?.createdAt ?: now, author, now, fieldsVersion = fields.version, offline = input.offline, deviceAt = input.deviceAt)
        repository.saveEntry(saved)
        if (old != null) MonitoringCorrections.diff(old.data, saved.data).forEach { change ->
            repository.appendFix(MonitoringFix(UUID.randomUUID(), saved.id, unit.sectorId, sectorName,
                unit.competence, saved.data.label(), change.field, profileFields.questionLabel(change.field), change.before, change.after,
                input.reason, unit.sent != null, author.id, author.name, author.email, now), unit.periodId)
        }
        val month = MonitoringCompetence.parse(unit.competence)
        audit.execute(RegisterAuditEntryInput(if (old == null) AuditAction.CREATE else AuditAction.UPDATE, "MonitoringEntry", "${if (old == null) "Criou" else "Alterou"} lançamento de monitoramento ${saved.id}${if (input.offline) " (enviado pelo modo offline${input.deviceAt?.let { "; feito no aparelho em $it" }.orEmpty()})" else ""}", month.monthValue, month.year, access.period(unit.competence, unit.sectorId).sector.name))
        // Corrigir o que já foi aprovado devolve a unidade para aprovação; o Dashboard fica com o aprovado até lá.
        if (unit.approved != null) repository.saveDistribution(unit.copy(approved = null))
        return saved
    }
}
