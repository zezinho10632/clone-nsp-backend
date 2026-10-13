package com.nsp.dashboard.identity.adapter.rest.request

data class RefreshTokenRequest(
    val refreshToken: String,
) {
    override fun toString(): String = "RefreshTokenRequest(refreshToken=***)"
}
