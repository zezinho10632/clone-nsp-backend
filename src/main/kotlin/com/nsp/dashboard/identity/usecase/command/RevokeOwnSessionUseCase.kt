package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * A pessoa encerra uma sessão **dela** (`DELETE /users/me/sessions/{id}`), normalmente a de outro aparelho.
 * Sessão de outra pessoa responde como inexistente: esta rota não revela nem alcança sessões alheias.
 */
@Component
class RevokeOwnSessionUseCase(
    private val sessions: UserSessionRepositoryPort,
    private val closer: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(sessionId: UUID) {
        val actor = currentUser.require()
        val session = sessions.findById(sessionId)?.takeIf { it.userId == actor.id } ?: throw IdentityErrors.sessionNotFound(sessionId)
        if (session.id == actor.sessionId) {
            closer.close(session, actor.id, SessionRevokeReason.SIGN_OUT)
            return
        }
        if (session.revokedAt != null) return
        closer.close(session, actor.id, SessionRevokeReason.REVOKED_BY_USER)
        audit.execute(RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", "Encerrou a própria sessão em outro aparelho: ${session.deviceLabel}"))
    }
}
