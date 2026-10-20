package com.nsp.dashboard.reporting.adapter.rest.response

import com.nsp.dashboard.reporting.domain.analysis.AnalysisUnavailableReason
import com.nsp.dashboard.reporting.usecase.command.ReportAnalysisStatus

data class ReportAnalysisResponse(
    val status: ReportAnalysisStatus, val reason: AnalysisUnavailableReason?, val provider: String?, val model: String?,
    val cached: Boolean, val summary: String?, val attention: List<String>, val highlights: List<String>, val recommendations: List<String>,
)
