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

data class UpdateSectorInput(val id: UUID, val name: String? = null, val active: Boolean? = null)

@Component
class UpdateSectorUseCase(
    private val repository: SectorRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: UpdateSectorInput): Sector {
        val value = repository.findById(input.id) ?: throw NotFoundException("Sector", input.id)
        val oldName = value.name
        val oldActive = value.active
        input.name?.let { name ->
            val existing = repository.findByName(name)
            if (existing != null && existing.id != value.id) throw OrganizationErrors.sectorAlreadyExists(name)
            value.rename(name, clock.instant())
        }
        input.active?.let { value.changeActive(it, clock.instant()) }
        val saved = repository.save(value)
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "Sector", "Atualizou setor '${oldName}' → '${saved.name}', ativo: ${oldActive} → ${saved.active}"))
        return saved
    }
}
