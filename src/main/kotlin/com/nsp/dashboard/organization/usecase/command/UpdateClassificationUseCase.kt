package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ClassificationRepositoryPort
import com.nsp.dashboard.shared.domain.NotFoundException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class UpdateClassificationInput(val id: UUID, val name: String? = null, val active: Boolean? = null)

@Component
class UpdateClassificationUseCase(
    private val repository: ClassificationRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: UpdateClassificationInput): Classification {
        val value = repository.findById(input.id) ?: throw NotFoundException("Classification", input.id)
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
        audit.execute(RegisterAuditEntryInput(AuditAction.UPDATE, "Classification", "Atualizou classificação '${oldName}' → '${saved.name}', ativo: ${oldActive} → ${saved.active}"))
        return saved
    }
}
