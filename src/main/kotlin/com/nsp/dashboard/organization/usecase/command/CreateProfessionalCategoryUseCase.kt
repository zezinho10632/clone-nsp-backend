package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ProfessionalCategoryRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class CreateProfessionalCategoryInput(val name: String)

@Component
class CreateProfessionalCategoryUseCase(
    private val repository: ProfessionalCategoryRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: CreateProfessionalCategoryInput): ProfessionalCategory {
        if (repository.findByName(input.name) != null) throw OrganizationErrors.catalogAlreadyExists(input.name)
        val saved = repository.save(ProfessionalCategory.create(input.name, clock.instant()))
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "ProfessionalCategory", "Criou categoria profissional: ${saved.name}"))
        return saved
    }
}
