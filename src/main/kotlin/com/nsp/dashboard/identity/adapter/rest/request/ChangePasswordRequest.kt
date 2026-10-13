package com.nsp.dashboard.identity.adapter.rest.request

import jakarta.validation.constraints.Size

data class ChangePasswordRequest(
    @field:Size(
        min = UserValidation.PASSWORD_MIN,
        max = UserValidation.PASSWORD_MAX,
        message = UserValidation.PASSWORD_MESSAGE,
    )
    val newPassword: String,
) {
    override fun toString(): String = "ChangePasswordRequest(newPassword=***)"
}
