package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.UserSession
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

interface UserSessionJpaRepository : JpaRepository<UserSession, UUID> {

    @Query(
        "select s from UserSession s where s.revokedAt is null and s.idleExpiresAt > :now and s.absoluteExpiresAt > :now " +
            "order by s.lastSeenAt desc, s.id",
    )
    fun findActive(@Param("now") now: Instant): List<UserSession>

    @Query(
        "select s from UserSession s where s.userId = :userId and s.revokedAt is null and s.idleExpiresAt > :now " +
            "and s.absoluteExpiresAt > :now order by s.lastSeenAt desc, s.id",
    )
    fun findActiveOfUser(@Param("userId") userId: UUID, @Param("now") now: Instant): List<UserSession>
}

@Component
class UserSessionPersistenceAdapter(
    private val repository: UserSessionJpaRepository,
) : UserSessionRepositoryPort {

    override fun findById(id: UUID): UserSession? = repository.findByIdOrNull(id)

    // O refresh emitido em seguida referencia a sessão: ela precisa estar gravada antes dele.
    override fun save(session: UserSession): UserSession = repository.saveAndFlush(session)

    override fun findActive(now: Instant): List<UserSession> = repository.findActive(now)

    override fun findActiveOfUser(userId: UUID, now: Instant): List<UserSession> = repository.findActiveOfUser(userId, now)
}
