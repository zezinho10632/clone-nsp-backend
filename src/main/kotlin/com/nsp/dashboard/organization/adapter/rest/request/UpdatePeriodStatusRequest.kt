package com.nsp.dashboard.organization.adapter.rest.request

import com.fasterxml.jackson.annotation.JsonAnySetter
import jakarta.validation.constraints.Pattern

data class UpdatePeriodStatusRequest(
    @field:Pattern(regexp = "OPEN|CLOSED", message = "Status deve ser OPEN ou CLOSED") val status: String,
) {
    @JsonAnySetter
    fun rejectUnknown(name: String, value: Any?) {
        throw IllegalArgumentException("Campo não permitido: $name")
    }
}
