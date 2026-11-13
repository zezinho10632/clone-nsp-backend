package com.nsp.dashboard.identity.adapter.rest.request

data class RefreshTokenRequest(
    val refreshToken: String,
    /** Mesmo id do login; identifica o aparelho de uma sessão aberta antes de ele existir. Opcional. */
    val deviceId: String? = null,
) {
    override fun toString(): String = "RefreshTokenRequest(refreshToken=***)"
}
