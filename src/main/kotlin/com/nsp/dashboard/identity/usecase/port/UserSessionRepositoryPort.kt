package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.UserSession
import java.time.Instant
import java.util.UUID

interface UserSessionRepositoryPort {
    fun findById(id: UUID): UserSession?

    fun save(session: UserSession): UserSession

    /** Sessões que ainda valem em [now] (não encerradas, dentro do prazo), da mais recente em uso para a mais antiga. */
    fun findActive(now: Instant): List<UserSession>

    fun findActiveOfUser(userId: UUID, now: Instant): List<UserSession>
}
