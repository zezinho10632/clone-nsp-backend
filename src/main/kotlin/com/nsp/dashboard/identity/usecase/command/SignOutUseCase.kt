package com.nsp.dashboard.identity.usecase.command

import com.nsp.dashboard.identity.domain.SessionRevokeReason
import com.nsp.dashboard.identity.usecase.port.RefreshTokenRepositoryPort
import com.nsp.dashboard.identity.usecase.port.TokenProviderPort
import com.nsp.dashboard.identity.usecase.port.TokenType
import com.nsp.dashboard.identity.usecase.port.UserSessionRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

/**
 * "Sair" (`POST /auth/logout`): encerra no servidor a sessão do aparelho. A prova é o refresh em vigor do próprio
 * aparelho — quem o tem já controla a sessão —, então funciona mesmo com o access vencido (aba aberta há horas).
 * Refresh inválido, já trocado ou de sessão encerrada não é erro: não há mais o que encerrar. Não entra na auditoria.
 */
@Component
class SignOutUseCase(
    private val tokenProvider: TokenProviderPort,
    private val refreshTokens: RefreshTokenRepositoryPort,
    private val sessions: UserSessionRepositoryPort,
    private val closer: SessionCloser,
    private val clock: Clock,
) {
    @Transactional
    fun execute(refreshToken: String) {
        val claims = tokenProvider.parse(refreshToken, TokenType.REFRESH) ?: return
        val stored = refreshTokens.findByJti(claims.jti)?.takeIf { it.isUsableAt(clock.instant()) } ?: return
        val session = stored.sessionId?.let(sessions::findById) ?: return
        closer.close(session, session.userId, SessionRevokeReason.SIGN_OUT)
    }
}
