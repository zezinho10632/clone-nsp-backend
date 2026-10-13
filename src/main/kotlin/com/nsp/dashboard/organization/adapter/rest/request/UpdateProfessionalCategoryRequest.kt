package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

// não observado: PATCH parcial permite nome e active, como os outros cadastros.
data class UpdateProfessionalCategoryRequest(
    @field:Size(min = 1, max = 120, message = "nome deve ter entre 1 e 120 caracteres")
    @field:Pattern(regexp = "(?s).*\\S.*", message = "nome deve ter entre 1 e 120 caracteres")
    val name: String? = null,
    val active: Boolean? = null,
)
