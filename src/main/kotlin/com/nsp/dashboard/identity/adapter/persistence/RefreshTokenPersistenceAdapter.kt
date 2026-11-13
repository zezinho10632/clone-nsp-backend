package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.domain.RefreshToken
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.findByIdOrNull
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Component
import java.util.UUID

interface RefreshTokenJpaRepository : JpaRepository<RefreshToken, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revoked = true where t.userId = :userId and t.revoked = false")
    fun revokeAllOfUser(@Param("userId") userId: UUID): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "update RefreshToken t set t.revoked = true where t.userId = :userId and t.revoked = false " +
            "and (t.sessionId is null or t.sessionId <> :sessionId)",
    )
    fun revokeAllOfUserExcept(@Param("userId") userId: UUID, @Param("sessionId") sessionId: UUID): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revoked = true where t.sessionId = :sessionId and t.revoked = false")
    fun revokeAllOfSession(@Param("sessionId") sessionId: UUID): Int
}

@Component
class RefreshTokenPersistenceAdapter(
    private val repository: RefreshTokenJpaRepository,
) : RefreshTokenRepositoryPort {

    override fun findByJti(jti: UUID): RefreshToken? = repository.findByIdOrNull(jti)

    override fun save(token: RefreshToken): RefreshToken = repository.save(token)

    override fun revokeAllOfSession(sessionId: UUID) {
        repository.revokeAllOfSession(sessionId)
    }

    override fun revokeAllOfUser(userId: UUID, exceptSessionId: UUID?) {
        if (exceptSessionId == null) repository.revokeAllOfUser(userId) else repository.revokeAllOfUserExcept(userId, exceptSessionId)
    }
}
