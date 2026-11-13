package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.domain.UserSession
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import java.time.Clock
import java.util.UUID

/**
 * Encerra sessões: marca a sessão (o access dela deixa de valer na requisição seguinte) e invalida os refresh
 * (o aparelho não consegue renovar). Usado pelos casos de uso que encerram; não decide quem pode encerrar.
 */
@Component
class SessionCloser(
    private val sessions: UserSessionRepositoryPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val clock: Clock,
) {
    fun close(session: UserSession, by: UUID?, reason: SessionRevokeReason) {
        if (session.revoke(clock.instant(), by, reason)) sessions.save(session)
        refreshTokens.revokeAllOfSession(session.id)
    }

    /** Encerra as sessões ativas do usuário, menos [exceptSessionId] quando informada. Devolve as que encerrou. */
    fun closeAllOfUser(userId: UUID, by: UUID?, reason: SessionRevokeReason, exceptSessionId: UUID? = null): List<UserSession> {
        val now = clock.instant()
        val closed = sessions.findActiveOfUser(userId, now).filter { it.id != exceptSessionId }
        closed.forEach { if (it.revoke(now, by, reason)) sessions.save(it) }
        // Depois de salvar as sessões: a atualização em lote limpa o contexto de persistência.
        refreshTokens.revokeAllOfUser(userId, exceptSessionId)
        return closed
    }
}
