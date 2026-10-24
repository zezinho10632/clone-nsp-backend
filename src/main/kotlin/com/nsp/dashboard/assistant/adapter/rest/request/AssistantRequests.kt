package com.nsp.dashboard.assistant.adapter.rest.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AssistantTurnRequest(@field:NotBlank val role: String, @field:Size(max = 8000) val text: String)
data class AskAssistantRequest(
    @field:NotBlank @field:Size(max = 1500) val question: String,
    @field:Valid @field:Size(max = 20) val history: List<AssistantTurnRequest> = emptyList(),
    @field:Size(max = 200) val screen: String? = null,
)
