package com.nsp.dashboard.organization.adapter.rest.request

import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class CreateProfessionalCategoryRequest(
    @field:Size(min = 1, max = 120, message = "nome deve ter entre 1 e 120 caracteres")
    @field:Pattern(regexp = "(?s).*\\S.*", message = "nome deve ter entre 1 e 120 caracteres")
    val name: String,
)
