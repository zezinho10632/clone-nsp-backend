package com.nsp.dashboard.identity.adapter.rest.request

import com.nsp.dashboard.identity.domain.Role
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

/** `PATCH /users/{id}` — só os campos enviados são alterados. O e-mail não é editável. */
data class UpdateUserRequest(
    @field:Size(min = 1, max = UserValidation.NAME_MAX, message = UserValidation.NAME_MESSAGE)
    @field:Pattern(regexp = UserValidation.NOT_BLANK_PATTERN, message = UserValidation.NAME_MESSAGE)
    val name: String? = null,

    val role: Role? = null,

    val active: Boolean? = null,
)
