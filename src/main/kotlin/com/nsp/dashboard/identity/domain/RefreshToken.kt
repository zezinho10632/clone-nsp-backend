package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Duration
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

    /** Quando foi trocado por outro numa renovação. Nulo se ainda vale ou se foi invalidado com a sessão, sem troca. */
    @Column(name = "rotated_at")
    var rotatedAt: Instant? = null,
) {
    fun isUsableAt(now: Instant): Boolean = !revoked && now.isBefore(expiresAt)

    /** Uso único: a renovação consome este refresh e emite outro na mesma sessão. */
    fun rotate(now: Instant) {
        revoked = true
        rotatedAt = now
    }
}

/**
 * Reuso de refresh: um refresh já trocado que reaparece é sinal de cópia (quem o copiou ou a pessoa de verdade, um dos
 * dois ficou com o antigo). A [grace] cobre as repetições inocentes, que chegam logo depois da troca: duas abas renovando
 * juntas ou a rede repetindo o pedido. Passada a tolerância, a sessão é encerrada.
 */
data class RefreshReusePolicy(val grace: Duration) {
    init {
        require(!grace.isNegative) { "A tolerância de reuso não pode ser negativa" }
    }

    fun isReuse(token: RefreshToken, now: Instant): Boolean =
        token.rotatedAt?.let { Duration.between(it, now) > grace } ?: false
}
