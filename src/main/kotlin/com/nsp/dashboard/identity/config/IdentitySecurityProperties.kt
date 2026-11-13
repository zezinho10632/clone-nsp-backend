package com.nsp.dashboard.identity.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("nsp.security")
data class IdentitySecurityProperties(
    /** Segredo do HS512: no mínimo 64 bytes. Em produção vem de `NSP_JWT_SECRET`. */
    val jwtSecret: String,
    val accessTokenTtlMinutes: Long = 30,
    /** Sem uso por este tempo, a sessão cai. Cada renovação conta de novo. */
    val refreshTokenTtlDays: Long = 7,
    /** Teto da sessão: mesmo em uso, depois deste tempo o aparelho pede login de novo. */
    val sessionMaxDays: Long = 30,

    /** Um refresh já trocado que reaparece depois deste tempo encerra a sessão (reuso). Antes disso, só é recusado. */
    val refreshReuseGraceSeconds: Long = 30,
    /** Origens autorizadas a chamar a API pelo navegador (CORS). Vazio = nenhuma. */
    val allowedOrigins: List<String> = emptyList(),
    /** Contas garantidas na subida — o primeiro ADMIN em produção, os usuários de teste em `dev`. */
    val bootstrapUsers: List<BootstrapUser> = emptyList(),
) {
    data class BootstrapUser(
        val name: String,
        val email: String,
        val password: String,
        val role: String,
    )
}
