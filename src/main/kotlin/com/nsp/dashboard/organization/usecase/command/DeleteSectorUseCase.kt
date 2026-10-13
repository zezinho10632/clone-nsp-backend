package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.SectorRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Component
class DeleteSectorUseCase(
    private val repository: SectorRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(id: UUID) {
        val value = repository.findById(id) ?: throw NotFoundException("Sector", id)
        repository.delete(value)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "Sector", "Removeu setor: ${value.name} (exclusão em cascata)"))
    }
}
