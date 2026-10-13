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

data class UpdateProfessionalCategoryInput(val id: UUID, val name: String? = null, val active: Boolean? = null)

@Component
class UpdateProfessionalCategoryUseCase(
    private val repository: ProfessionalCategoryRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: UpdateProfessionalCategoryInput): ProfessionalCategory {
        val value = repository.findById(input.id) ?: throw NotFoundException("ProfessionalCategory", input.id)
        val oldName = value.name
        val oldActive = value.active
        input.name?.let { name ->
            val existing = repository.findByName(name)
            if (existing != null && existing.id != value.id) throw OrganizationErrors.catalogAlreadyExists(name)
            value.rename(name, clock.instant())
        }
        input.active?.let { value.changeActive(it, clock.instant()) }
        val saved = repository.save(value)
        // não observado em pt-BR: redação segue o padrão de atualização de setor.
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "ProfessionalCategory", "Atualizou categoria profissional '${oldName}' → '${saved.name}', ativo: ${oldActive} → ${saved.active}"))
        return saved
    }
}
