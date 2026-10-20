package com.nsp.dashboard.reporting.usecase.port

data class NarrationRequest(val systemPrompt: String, val userPrompt: String)
sealed interface NarrationOutcome {
    data class Written(val json: String, val provider: String, val model: String) : NarrationOutcome
    data object RateLimited : NarrationOutcome
    data class Failed(val message: String) : NarrationOutcome
    data object Disabled : NarrationOutcome
}
fun interface ReportNarratorPort {
    fun narrate(request: NarrationRequest): NarrationOutcome
}
