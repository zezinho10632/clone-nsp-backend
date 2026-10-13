package com.nsp.dashboard.identity.adapter.rest.request

import com.nsp.dashboard.identity.domain.Role
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class CreateUserRequest(
    @field:Size(min = 1, max = UserValidation.NAME_MAX, message = UserValidation.NAME_MESSAGE)
    @field:Pattern(regexp = UserValidation.NOT_BLANK_PATTERN, message = UserValidation.NAME_MESSAGE)
    val name: String,

    @field:Email(message = UserValidation.EMAIL_MESSAGE)
    @field:Size(max = UserValidation.EMAIL_MAX, message = UserValidation.EMAIL_MESSAGE)
    @field:Pattern(regexp = UserValidation.EMAIL_PATTERN, message = UserValidation.EMAIL_MESSAGE)
    val email: String,

    @field:Size(
        min = UserValidation.PASSWORD_MIN,
        max = UserValidation.PASSWORD_MAX,
        message = UserValidation.PASSWORD_MESSAGE,
    )
    val password: String,

    val role: Role,
) {
    override fun toString(): String = "CreateUserRequest(name=$name, email=$email, password=***, role=$role)"
}
