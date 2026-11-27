package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

@Component
class DeleteMonitoringEntryUseCase(
    private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy,
    private val audit: RegisterAuditEntryUseCase, private val clock: Clock,
) {
    @Transactional
    fun execute(id: UUID, reason: String?): MonitoringEntry {
        access.require("ENTRY_DELETE")
        val found = repository.entry(id) ?: throw NotFoundException("MonitoringEntry", id)
        val unit = access.unit(found.data.competence, found.data.sectorId, lock = true)
        repository.lockEntry(id)
        val old = repository.entry(id) ?: throw NotFoundException("MonitoringEntry", id)
        access.requireKind(unit, old.data.kind)
        access.requireAuthor(old)
        if (old.deleted) return old
        val author = access.user(); val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        MonitoringCorrections.requireReason(MonitoringCorrections.needsReason(author.id, unit.sent != null, old), reason)
        val saved = old.copy(deleted = true, updatedBy = author, updatedAt = now)
        repository.saveEntry(saved)
        val period = access.period(unit.competence, unit.sectorId)
        repository.appendFix(MonitoringFix(UUID.randomUUID(), old.id, unit.sectorId, period.sector.name, unit.competence, old.data.label(), "deleted", "Lançamento excluído", "existia", "excluído", reason, unit.sent != null, author.id, author.name, author.email, now), unit.periodId)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "MonitoringEntry", "Excluiu logicamente lançamento de monitoramento $id", period.month, period.year, period.sector.name))
        // Corrigir o que já foi aprovado devolve a unidade para aprovação; o Dashboard fica com o aprovado até lá.
        if (unit.approved != null) repository.saveDistribution(unit.copy(approved = null))
        return saved
    }
}
