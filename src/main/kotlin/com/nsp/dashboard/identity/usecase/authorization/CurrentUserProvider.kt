package com.nsp.dashboard.identity.usecase.authorization

import com.nsp.dashboard.identity.domain.Role
import java.util.UUID

/** Usuário autenticado na requisição corrente, com as permissões do seu papel. */
data class AuthenticatedUser(
    val id: UUID,
    val email: String,
    val name: String,
    val role: Role,
    val permissions: Set<String>,
    val screens: Set<String> = emptySet(),
    /** Sessão (login num aparelho) que autenticou a requisição. Nulo só fora de uma requisição HTTP autenticada. */
    val sessionId: UUID? = null,
) {
    fun has(permission: String): Boolean = permission in permissions
}

/**
 * Porta pública do contexto: é por aqui que os demais contextos descobrem
 * quem está executando a ação (autor de lançamento, de auditoria…).
 */
interface CurrentUserProvider {
    /** Lança `UNAUTHORIZED` quando não há usuário autenticado. */
    fun require(): AuthenticatedUser

    fun find(): AuthenticatedUser?
}
