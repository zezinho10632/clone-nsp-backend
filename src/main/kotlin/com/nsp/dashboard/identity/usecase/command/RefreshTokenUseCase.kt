package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.ClientDevice
import com.nsp.dashboard.identity.domain.IdentityErrors
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserRepositoryPort
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

data class RefreshSessionInput(
    val refreshToken: String,
    /** O aparelho que está renovando: atualiza o que a lista de dispositivos mostra. */
    val client: ClientDevice = ClientDevice.UNKNOWN,
)

/**
 * Troca um refresh token válido por um novo par, na mesma sessão. O refresh é **rotacionado**:
 * o apresentado deixa de valer, e reapresentá-lo devolve `TOKEN_INVALID`. Sessão encerrada
 * ou vencida também devolve `TOKEN_INVALID`. Reapresentar um refresh já trocado, passada a
 * tolerância, ainda encerra a sessão ([RefreshReuseDetector]).
 */
@Component
class RefreshTokenUseCase(
    private val tokenProvider: TokenProviderPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val users: UserRepositoryPort,
    private val sessions: UserSessionRepositoryPort,
    private val sessionTokenIssuer: SessionTokenIssuer,
    private val reuseDetector: RefreshReuseDetector,
    private val clock: Clock,
) {
    @Transactional
    fun execute(input: RefreshSessionInput): TokenPair {
        val now = clock.instant()
        val claims = tokenProvider.parse(input.refreshToken, TokenType.REFRESH) ?: throw IdentityErrors.invalidRefreshToken()
        val stored = refreshTokens.findByJti(claims.jti) ?: throw IdentityErrors.invalidRefreshToken()
        if (!stored.isUsableAt(now)) {
            reuseDetector.inspect(stored, input.client)
            throw IdentityErrors.invalidRefreshToken()
        }
        val user = users.findById(stored.userId)?.takeIf { it.active } ?: throw IdentityErrors.invalidRefreshToken()
        val session = stored.sessionId?.let(sessions::findById)?.takeIf { it.isActiveAt(now) }
            ?: throw IdentityErrors.invalidRefreshToken()

        stored.rotate(now)
        refreshTokens.save(stored)
        user.lastAccessAt = now
        return sessionTokenIssuer.renew(users.save(user), session, input.client)
    }
}
