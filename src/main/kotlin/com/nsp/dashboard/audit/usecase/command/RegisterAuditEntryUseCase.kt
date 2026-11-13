package com.nsp.dashboard.audit.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/** API pública: nunca recebe senha/token ou entidades de outros contextos. */
data class RegisterAuditEntryInput(
    val action: AuditAction,
    val resource: String,
    val details: String,
    val periodMonth: Int? = null,
    val periodYear: Int? = null,
    val sectorName: String? = null,
    /**
     * Em nome de quem fica a entrada quando ninguém está autenticado: um evento que o próprio sistema detecta
     * (ex.: reuso de refresh) é registrado na conta afetada. Nulo = o usuário autenticado, que é a regra.
     */
    val onBehalfOf: AuditSubject? = null,
)

data class AuditSubject(val id: UUID, val email: String, val name: String)

@Component
class RegisterAuditEntryUseCase(
    private val entries: AuditLogRepositoryPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
) {
    /** Falha se o caller não abriu transação: escrita e auditoria devem ser atômicas. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun execute(input: RegisterAuditEntryInput): AuditLog {
        val author = input.onBehalfOf ?: currentUser.require().let { AuditSubject(it.id, it.email, it.name) }
        return entries.append(AuditLog(
            UUID.randomUUID(), author.id, author.email, author.name,
            input.periodMonth, input.periodYear, input.sectorName, input.action, input.resource,
            AuditLog.redactUserDetails(input.resource, input.details), clock.instant().truncatedTo(ChronoUnit.MICROS),
        ))
    }
}
