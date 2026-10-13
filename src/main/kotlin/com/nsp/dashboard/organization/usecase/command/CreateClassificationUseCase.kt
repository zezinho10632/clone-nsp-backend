package com.nsp.dashboard.organization.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.organization.domain.*
import com.nsp.dashboard.organization.usecase.port.ClassificationRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class CreateClassificationInput(val name: String)

@Component
class CreateClassificationUseCase(
    private val repository: ClassificationRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(input: CreateClassificationInput): Classification {
        if (repository.findByName(input.name) != null) throw OrganizationErrors.catalogAlreadyExists(input.name)
        val saved = repository.save(Classification.create(input.name, clock.instant()))
        // não observado: classificação segue o padrão de criação dos demais cadastros.
        audit.execute(RegisterAuditEntryInput(AuditAction.INSERT, "Classification", "Criou classificação: ${saved.name}"))
        return saved
    }
}
