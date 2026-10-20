package com.nsp.dashboard.reporting.domain.analysis

data class ReportNarrative(val summary: String, val attention: List<String>, val highlights: List<String>, val recommendations: List<String>) {
    init {
        require(summary.isNotBlank() && summary.length <= 1200)
        require(attention.size <= 8 && highlights.size <= 8 && recommendations.size in 1..8)
        require((attention + highlights + recommendations).all { it.isNotBlank() && it.length <= 400 })
    }
    fun texts(): List<String> = listOf(summary) + attention + highlights + recommendations
}
enum class AnalysisUnavailableReason { DISABLED, RATE_LIMITED, USER_LIMIT, FAILED, REJECTED }
