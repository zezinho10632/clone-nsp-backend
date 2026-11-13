package com.nsp.dashboard.identity.usecase.port

import java.time.Instant
import java.util.UUID

enum class TokenType(val claim: String) {
    ACCESS("access"),
    REFRESH("refresh"),
}

/** Token emitido: o valor assinado e os dados que o use case precisa guardar. */
data class IssuedToken(
    val value: String,
    val jti: UUID,
    val expiresAt: Instant,
)

/** Conteúdo de um token cuja assinatura e validade já foram conferidas. */
data class TokenClaims(
    val subject: String,
    val type: TokenType,
    val jti: UUID,
    /** Sessão a que o token pertence. Nulo só em token emitido antes de existir sessão (recusado como access). */
    val sessionId: UUID? = null,
)

interface TokenProviderPort {
    /**
     * Emite um token da sessão [sessionId] com a validade padrão do tipo, limitada a [notAfter] quando informado
     * (o teto da sessão): nenhum token sobrevive à sessão a que pertence.
     */
    fun issue(subject: String, type: TokenType, sessionId: UUID, notAfter: Instant? = null): IssuedToken

    /** Devolve `null` se o token for malformado, adulterado, expirado ou não for do [expected] tipo. */
    fun parse(token: String, expected: TokenType): TokenClaims?
}
