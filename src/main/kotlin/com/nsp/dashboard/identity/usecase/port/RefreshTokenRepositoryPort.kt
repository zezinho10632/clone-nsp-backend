package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.RefreshToken
import java.util.UUID

interface RefreshTokenRepositoryPort {
    fun findByJti(jti: UUID): RefreshToken?

    fun save(token: RefreshToken): RefreshToken

    /** Invalida os refresh de uma sessão encerrada. */
    fun revokeAllOfSession(sessionId: UUID)

    /** Invalida todos os refresh do usuário, menos os da sessão [exceptSessionId] quando informada. */
    fun revokeAllOfUser(userId: UUID, exceptSessionId: UUID? = null)
}
