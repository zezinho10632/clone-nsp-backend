package com.nsp.dashboard.identity.usecase.port

import com.nsp.dashboard.identity.domain.RefreshToken
import java.util.UUID

interface RefreshTokenRepositoryPort {
    fun findByJti(jti: UUID): RefreshToken?

    fun save(token: RefreshToken): RefreshToken

    /** Encerra todas as sessões do usuário (desativação, troca de senha). */
    fun revokeAllOfUser(userId: UUID)
}
