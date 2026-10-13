package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.RefreshToken
import com.nsp.dashboard.identity.domain.User
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import org.springframework.stereotype.Component
import java.time.Clock

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
)

/** Emite o par access + refresh e registra o refresh, para que possa ser rotacionado e revogado. */
@Component
class SessionTokenIssuer(
    private val tokenProvider: TokenProviderPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val clock: Clock,
) {
    fun issueFor(user: User): TokenPair {
        val access = tokenProvider.issue(user.email, TokenType.ACCESS)
        val refresh = tokenProvider.issue(user.email, TokenType.REFRESH)
        refreshTokens.save(
            RefreshToken(
                jti = refresh.jti,
                userId = user.id,
                expiresAt = refresh.expiresAt,
                createdAt = clock.instant(),
            ),
        )
        return TokenPair(accessToken = access.value, refreshToken = refresh.value)
    }
}
