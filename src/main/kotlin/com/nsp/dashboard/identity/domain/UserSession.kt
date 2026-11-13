package com.nsp.dashboard.identity.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Duration
import java.time.Instant
import java.util.UUID

enum class SessionRevokeReason {
    /** A própria pessoa saiu neste aparelho. */
    SIGN_OUT,

    /** A própria pessoa encerrou a sessão a partir de outro aparelho. */
    REVOKED_BY_USER,

    /** Outra pessoa, com permissão para gerir a conta, encerrou. */
    REVOKED_BY_ADMIN,
    PASSWORD_CHANGE,
    ACCOUNT_DEACTIVATED,

    /** O sistema encerrou: um refresh já trocado desta sessão foi reapresentado ([RefreshReusePolicy]). */
    TOKEN_REUSE,
}

/**
 * Uma sessão é um login num aparelho. Ela atravessa as renovações: o refresh troca a cada uso, a sessão é a mesma até
 * ser encerrada, ficar parada além da validade do refresh ([idleExpiresAt]) ou chegar ao teto ([absoluteExpiresAt]).
 */
@Entity
@Table(name = "user_sessions")
class UserSession(
    @Id
    val id: UUID,

    @Column(name = "user_id", nullable = false)
    val userId: UUID,

    @Column(name = "device_id", length = 64)
    var deviceId: String? = null,

    @Column(name = "user_agent", length = ClientDevice.USER_AGENT_MAX)
    var userAgent: String? = null,

    @Column(length = ClientDevice.IP_MAX)
    var ip: String? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,

    @Column(name = "last_seen_at", nullable = false)
    var lastSeenAt: Instant,

    @Column(name = "idle_expires_at", nullable = false)
    var idleExpiresAt: Instant,

    @Column(name = "absolute_expires_at", nullable = false)
    val absoluteExpiresAt: Instant,

    @Column(name = "revoked_at")
    var revokedAt: Instant? = null,

    @Column(name = "revoked_by")
    var revokedBy: UUID? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "revoke_reason", length = 30)
    var revokeReason: SessionRevokeReason? = null,
) {
    val deviceLabel: String get() = DeviceLabel.of(userAgent)

    /** O que vier primeiro: parada demais ou teto. */
    val expiresAt: Instant get() = minOf(idleExpiresAt, absoluteExpiresAt)

    fun isActiveAt(now: Instant): Boolean = revokedAt == null && now.isBefore(expiresAt)

    /**
     * Renovação: registra o uso e o que o aparelho informou agora. Um dado ausente não apaga o que já se sabia
     * (a sessão criada antes desta versão só ganha aparelho na primeira renovação).
     */
    fun renew(now: Instant, client: ClientDevice, newIdleExpiresAt: Instant) {
        lastSeenAt = now
        idleExpiresAt = newIdleExpiresAt
        client.deviceId?.let { deviceId = it }
        client.userAgent?.let { userAgent = it }
        client.ip?.let { ip = it }
    }

    /** Encerrar duas vezes não troca quem encerrou primeiro. Devolve se esta chamada foi a que encerrou. */
    fun revoke(now: Instant, by: UUID?, reason: SessionRevokeReason): Boolean {
        if (revokedAt != null) return false
        revokedAt = now
        revokedBy = by
        revokeReason = reason
        return true
    }

    companion object {
        fun open(id: UUID, userId: UUID, client: ClientDevice, now: Instant, idleExpiresAt: Instant, absoluteExpiresAt: Instant) =
            UserSession(
                id = id,
                userId = userId,
                deviceId = client.deviceId,
                userAgent = client.userAgent,
                ip = client.ip,
                createdAt = now,
                lastSeenAt = now,
                idleExpiresAt = idleExpiresAt,
                absoluteExpiresAt = absoluteExpiresAt,
            )
    }
}

/** Teto da sessão: mesmo em uso contínuo, depois deste tempo o aparelho pede login de novo. */
data class SessionLifetime(val max: Duration) {
    init {
        require(!max.isNegative && !max.isZero) { "A duração máxima da sessão precisa ser positiva" }
    }

    fun absoluteExpiry(openedAt: Instant): Instant = openedAt.plus(max)
}
