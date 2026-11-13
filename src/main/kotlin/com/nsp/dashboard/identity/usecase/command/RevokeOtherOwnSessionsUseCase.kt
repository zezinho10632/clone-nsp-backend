package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** "Sair dos outros aparelhos" (`DELETE /users/me/sessions`): encerra as sessões da pessoa, menos a do aparelho que pediu. */
@Component
class RevokeOtherOwnSessionsUseCase(
    private val closer: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(): Int {
        val actor = currentUser.require()
        val closed = closer.closeAllOfUser(actor.id, actor.id, SessionRevokeReason.REVOKED_BY_USER, exceptSessionId = actor.sessionId)
        if (closed.isNotEmpty()) {
            audit.execute(RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", "Encerrou as próprias sessões nos outros aparelhos (${closed.size})"))
        }
        return closed.size
    }
}
