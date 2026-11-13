package com.nsp.dashboard.identity.adapter.rest.request

data class LogoutRequest(
    /** O refresh em vigor do aparelho que está saindo. */
    val refreshToken: String,
) {
    override fun toString(): String = "LogoutRequest(refreshToken=***)"
}
