package com.nsp.dashboard.identity.usecase.query

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/** "Meus dispositivos" (`GET /users/me/sessions`): as sessões ativas da própria pessoa. Qualquer autenticado. */
@Component
class ListMySessionsQuery(
    private val sessions: UserSessionRepositoryPort,
    private val users: UserRepositoryPort,
    private val currentUser: CurrentUserProvider,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun execute(): List<ConnectedSession> {
        val actor = currentUser.require()
        val user = users.findById(actor.id) ?: throw IdentityErrors.userNotFound(actor.id)
        return sessions.findActiveOfUser(actor.id, clock.instant())
            .map { ConnectedSession(it, user, current = it.id == actor.sessionId) }
    }
}
