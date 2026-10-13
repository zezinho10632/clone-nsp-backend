package com.nsp.dashboard.identity.adapter.rest.request

/**
 * Sem validação de formato: e-mail malformado ou senha curta são apenas
 * credenciais que não conferem (`INVALID_CREDENTIALS`), como qualquer outra.
 */
data class LoginRequest(
    val email: String,
    val password: String,
) {
    // A senha não pode ir parar em log por um toString() acidental.
    override fun toString(): String = "LoginRequest(email=$email, password=***)"
}
