package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ProfessionalCategoryRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Component
class DeleteProfessionalCategoryUseCase(
    private val repository: ProfessionalCategoryRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(id: UUID) {
        val value = repository.findById(id) ?: throw NotFoundException("ProfessionalCategory", id)
        // não observado: exclusão lógica preserva as referências de lançamentos futuros.
        value.changeActive(false, clock.instant())
        repository.save(value)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "ProfessionalCategory", "Desativou categoria: ${value.name}"))
    }
}
