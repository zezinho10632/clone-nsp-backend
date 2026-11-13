package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.audit.domain.AuditAction
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryInput
import com.nsp.dashboard.audit.usecase.command.RegisterAuditEntryUseCase
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Quem gere usuários encerra a sessão de um aparelho (`DELETE /sessions/{id}`, exige `USER_UPDATE`).
 * Vale a regra da troca de senha ([UserManagementPolicy.canManage]): a sessão de um ADMIN só é encerrada por um ADMIN.
 */
@Component
class RevokeSessionUseCase(
    private val sessions: UserSessionRepositoryPort,
    private val users: UserRepositoryPort,
    private val closer: SessionCloser,
    private val currentUser: CurrentUserProvider,
    private val audit: RegisterAuditEntryUseCase,
) {
    @Transactional
    fun execute(sessionId: UUID) {
        val actor = currentUser.require()
        val session = sessions.findById(sessionId) ?: throw IdentityErrors.sessionNotFound(sessionId)
        val owner = users.findById(session.userId) ?: throw IdentityErrors.sessionNotFound(sessionId)
        if (owner.id != actor.id && !UserManagementPolicy.canManage(actor.role, owner.role)) throw AccessDeniedException()
        if (session.revokedAt != null) return

        closer.close(session, actor.id, if (owner.id == actor.id) SessionRevokeReason.REVOKED_BY_USER else SessionRevokeReason.REVOKED_BY_ADMIN)
        audit.execute(RegisterAuditEntryInput(AuditAction.SESSION_REVOKE, "Session", "Encerrou sessão de ${owner.name}: ${session.deviceLabel}"))
    }
}
