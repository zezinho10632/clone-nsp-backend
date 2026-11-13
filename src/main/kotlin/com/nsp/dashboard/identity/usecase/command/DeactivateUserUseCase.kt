package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/**
 * `DELETE /users/{id}` é **soft**: marca `active=false`. O usuário continua na
 * listagem e deixa de autenticar; as sessões abertas dele são encerradas.
 */
@Component
class DeactivateUserUseCase(
    private val users: UserRepositoryPort,
    private val sessionCloser: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(id: UUID) {
        val user = users.findById(id) ?: throw IdentityErrors.userNotFound(id)
        user.deactivate(clock.instant())
        users.save(user)
        sessionCloser.closeAllOfUser(user.id, currentUser.find()?.id, SessionRevokeReason.ACCOUNT_DEACTIVATED)
        audit.execute(RegisterAuditEntryInput(AuditAction.DELETE, "User", "Removeu usuário: ${user.name} ([email])"))
    }
}
