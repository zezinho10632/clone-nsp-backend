package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

/**
 * Registro de um refresh token emitido, identificado pelo `jti`. O refresh é
 * de uso único: a cada `POST /auth/refresh` o atual é revogado e outro emitido,
 * na mesma [UserSession].
 */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken(
    @Id
    val jti: UUID,

    @Column(name = "user_id", nullable = false)
    val userId: UUID,

    @Column(name = "expires_at", nullable = false)
    val expiresAt: Instant,

    @Column(nullable = false)
    var revoked: Boolean = false,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    /** Nulo só nos registros anteriores à V33 que já não valiam quando ela rodou. */
    @Column(name = "session_id")
    val sessionId: UUID? = null,
) {
    fun isUsableAt(now: Instant): Boolean = !revoked && now.isBefore(expiresAt)

    fun revoke() {
        revoked = true
    }
}
