package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.SectorRepositoryPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class CreateSectorInput(val name: String)

@Component
class CreateSectorUseCase(
    private val repository: SectorRepositoryPort,
    private val clock: Clock,
    private val currentUser: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: CreateSectorInput): Sector {
        if (repository.findByName(input.name) != null) throw OrganizationErrors.sectorAlreadyExists(input.name)
        val saved = repository.insert(Sector.create(input.name, clock.instant(), currentUser.require().id))
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "Sector", "Criou setor: ${saved.name}"))
        return saved
    }
}
