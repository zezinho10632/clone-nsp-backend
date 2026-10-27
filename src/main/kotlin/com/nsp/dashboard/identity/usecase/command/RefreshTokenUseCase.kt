package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * Troca um refresh token válido por um novo par. O refresh é **rotacionado**:
 * o apresentado deixa de valer, e reapresentá-lo devolve `TOKEN_INVALID`.
 */
@Component
class RefreshTokenUseCase(
    private val tokenProvider: TokenProviderPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val users: UserRepositoryPort,
    private val sessionTokenIssuer: SessionTokenIssuer,
    private val clock: Clock,
) {
    @Transactional
    fun execute(refreshToken: String): TokenPair {
        val claims = tokenProvider.parse(refreshToken, TokenType.REFRESH) ?: throw IdentityErrors.invalidRefreshToken()
        val stored = refreshTokens.findByJti(claims.jti)?.takeIf { it.isUsableAt(clock.instant()) }
            ?: throw IdentityErrors.invalidRefreshToken()
        val user = users.findById(stored.userId)?.takeIf { it.active } ?: throw IdentityErrors.invalidRefreshToken()

        stored.revoke()
        refreshTokens.save(stored)
        user.lastAccessAt = clock.instant()
        return sessionTokenIssuer.issueFor(users.save(user))
    }
}
