package com.nsp.dashboard.identity.adapter.rest.response

import com.nsp.dashboard.identity.domain.Role
import java.time.Instant
import java.util.UUID

/** Uma sessão ativa: um login de uma conta num aparelho. */
data class SessionResponse(
    val id: UUID,
    val userId: UUID,
    val userName: String,
    val userEmail: String,
    val userRole: Role,
    /** Nome legível do aparelho, lido do User-Agent (ex.: "Chrome · Windows"). */
    val device: String,
    /** Id aleatório do navegador: sessões com o mesmo valor são do mesmo aparelho. Nulo se o aparelho não informou. */
    val deviceId: String?,
    val userAgent: String?,
    val ip: String?,
    /** Quando a conta entrou neste aparelho. */
    val createdAt: Instant,
    /** Login ou última renovação da sessão. */
    val lastSeenAt: Instant,
    /** Sem novo uso, a sessão cai neste instante (nunca depois do teto de duração). */
    val expiresAt: Instant,
    /** É a sessão do aparelho que fez esta consulta. */
    val current: Boolean,
)
