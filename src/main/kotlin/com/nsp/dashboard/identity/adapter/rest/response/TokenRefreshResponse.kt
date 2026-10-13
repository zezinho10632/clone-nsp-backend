package com.nsp.dashboard.identity.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder

/** `POST /auth/refresh` devolve só estes 3 campos — não repete os dados do usuário. */
@JsonPropertyOrder("token", "refreshToken", "type")
data class TokenRefreshResponse(
    val token: String,
    val refreshToken: String,
    val type: String,
)
