package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.domain.UserSession
import com.nsp.dashboard.identity.domain.policy.UserManagementPolicy
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

/** Uma sessão ativa com a conta a que pertence. [current] marca a do aparelho que está perguntando. */
data class ConnectedSession(
    val session: UserSession,
    val user: User,
    val current: Boolean,
)

/**
 * Dispositivos conectados (`GET /sessions`, exige `USER_UPDATE`): as sessões ativas de todas as contas, ou só de
 * [userId]. Quem não pode gerir uma conta ([UserManagementPolicy.canManage]) também não vê as sessões dela — o gestor
 * não enxerga os aparelhos de um ADMIN. A lista não é paginada: só entram sessões ativas, limitadas pelo teto de duração.
 */
@Component
class ListSessionsQuery(
    private val sessions: UserSessionRepositoryPort,
    private val users: UserRepositoryPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun execute(userId: UUID? = null): List<ConnectedSession> {
        val actor = currentUser.require()
        val now = clock.instant()
        val active = if (userId == null) sessions.findActive(now) else sessions.findActiveOfUser(userId, now)
        val owners = active.map { it.userId }.distinct().mapNotNull(users::findById).associateBy { it.id }
        return active.mapNotNull { session ->
            owners[session.userId]
                ?.takeIf { it.id == actor.id || UserManagementPolicy.canManage(actor.role, it.role) }
                ?.let { ConnectedSession(session, it, current = session.id == actor.sessionId) }
        }
    }
}
