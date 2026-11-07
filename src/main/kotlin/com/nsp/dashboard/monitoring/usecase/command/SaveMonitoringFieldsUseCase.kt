package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.shared.domain.ConflictException
import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.*
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit

@Component
class SaveMonitoringFieldsUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val audit: RegisterAuditEntryUseCase, private val clock: Clock) {
    @Transactional
    fun execute(version: Long, metas: Map<String, List<MonitoringQuestion>>, profile: String = MonitoringProfiles.standard): MonitoringFieldsRevision {
        access.require("FIELDS_MANAGE")
        val old = repository.fields(lock = true)
        if (version != old.version) throw ConflictException("Configuração mudou; atualize antes de salvar")
        val revision = old.revise(metas, access.user(), clock.instant().truncatedTo(ChronoUnit.MICROS), profile)
        repository.saveFields(revision.fields)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "MonitoringFields", revision.changes.joinToString("; ").ifEmpty { "Configuração salva sem mudanças" }))
        return revision
    }
}
