package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.RefreshToken
import com.nsp.dashboard.identity.domain.SessionLifetime
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.domain.UserSession
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.UUID

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
)

/**
 * Emite o par access + refresh de uma sessão e registra o refresh, para que possa ser rotacionado e revogado.
 * A sessão fica parada até a validade do refresh em vigor e nunca passa do teto ([SessionLifetime]).
 */
@Component
class SessionTokenIssuer(
    private val tokenProvider: TokenProviderPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val sessions: UserSessionRepositoryPort,
    private val lifetime: SessionLifetime,
    private val clock: Clock,
) {
    /** Login: abre a sessão do aparelho [client]. */
    fun open(user: User, client: ClientDevice): TokenPair {
        val now = clock.instant()
        val sessionId = UUID.randomUUID()
        val ceiling = lifetime.absoluteExpiry(now)
        val issued = issue(user, sessionId, ceiling)
        sessions.save(UserSession.open(sessionId, user.id, client, now, issued.refreshExpiresAt, ceiling))
        return register(user, sessionId, issued, now)
    }

    /** Renovação: a sessão é a mesma; o refresh novo não passa do teto dela. */
    fun renew(user: User, session: UserSession, client: ClientDevice): TokenPair {
        val now = clock.instant()
        val issued = issue(user, session.id, session.absoluteExpiresAt)
        session.renew(now, client, issued.refreshExpiresAt)
        sessions.save(session)
        return register(user, session.id, issued, now)
    }

    private fun issue(user: User, sessionId: UUID, ceiling: Instant): Issued {
        val access = tokenProvider.issue(user.email, TokenType.ACCESS, sessionId, ceiling)
        val refresh = tokenProvider.issue(user.email, TokenType.REFRESH, sessionId, ceiling)
        return Issued(TokenPair(access.value, refresh.value), refresh.jti, refresh.expiresAt)
    }

    private fun register(user: User, sessionId: UUID, issued: Issued, now: Instant): TokenPair {
        refreshTokens.save(
            RefreshToken(
                jti = issued.refreshJti,
                userId = user.id,
                expiresAt = issued.refreshExpiresAt,
                createdAt = now,
                sessionId = sessionId,
            ),
        )
        return issued.pair
    }

    private class Issued(val pair: TokenPair, val refreshJti: UUID, val refreshExpiresAt: Instant)
}
