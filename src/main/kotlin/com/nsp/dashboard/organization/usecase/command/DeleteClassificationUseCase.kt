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

@Component
class DeleteClassificationUseCase(
    private val repository: ClassificationRepositoryPort,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(id: UUID) {
        val value = repository.findById(id) ?: throw NotFoundException("Classification", id)
        // não observado: exclusão lógica preserva as referências de lançamentos futuros.
        value.changeActive(false, clock.instant())
        repository.save(value)
        // não observado: desativação segue o padrão de categoria profissional.
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "Classification", "Desativou classificação: ${value.name}"))
    }
}
