package com.nsp.dashboard.identity.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("nsp.security")
data class IdentitySecurityProperties(
    /** Segredo do HS512: no mínimo 64 bytes. Em produção vem de `NSP_JWT_SECRET`. */
    val jwtSecret: String,
    val accessTokenTtlMinutes: Long = 30,
    val refreshTokenTtlDays: Long = 7,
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
