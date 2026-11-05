package com.nsp.dashboard.monitoring.adapter.rest.response

import java.util.UUID

data class MonitoringImportIssueResponse(val sheet: String?, val row: Int?, val unit: String?, val patient: String?, val message: String, val blocking: Boolean)
data class MonitoringImportUnitResponse(val source: String, val sectorId: UUID?, val sure: Boolean, val patients: Int, val hygiene: Int, val responsibleName: String?, val sent: Boolean)
data class MonitoringImportPreviewResponse(val fileName: String, val person: String?, val competence: String?, val patients: Int, val hygiene: Int,
    val units: List<MonitoringImportUnitResponse>, val issues: List<MonitoringImportIssueResponse>)
data class MonitoringImportUnitCountResponse(val source: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val filled: Int)
data class MonitoringImportResultResponse(val created: Int, val updated: Int, val unchanged: Int, val skipped: Int, val issues: List<MonitoringImportIssueResponse>,
    val units: List<MonitoringImportUnitCountResponse>, val filled: Int)
