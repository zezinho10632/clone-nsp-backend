package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Tira uma conta de todos os aparelhos de uma vez (`DELETE /users/{id}/sessions`, exige `USER_UPDATE`), sem trocar a
 * senha. Mesma regra de [RevokeSessionUseCase]. Na própria conta, o aparelho que pediu também cai.
 */
@Component
class RevokeUserSessionsUseCase(
    private val users: UserRepositoryPort,
    private val closer: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(userId: UUID): Int {
        val actor = currentUser.require()
        val owner = users.findById(userId) ?: throw IdentityErrors.userNotFound(userId)
        if (owner.id != actor.id && !UserManagementPolicy.canManage(actor.role, owner.role)) throw AccessDeniedException()

        val reason = if (owner.id == actor.id) SessionRevokeReason.REVOKED_BY_USER else SessionRevokeReason.REVOKED_BY_ADMIN
        val closed = closer.closeAllOfUser(owner.id, actor.id, reason)
        audit.execute(RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", "Encerrou todas as sessões de ${owner.name} (${closed.size})"))
        return closed.size
    }
}
