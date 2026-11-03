package com.nsp.dashboard.surgery.adapter.rest.response

data class SurgeryImportResponse(val months: List<SurgeryImportMonthResponse>, val issues: List<SurgeryImportIssueResponse>)
data class SurgeryImportMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class SurgeryImportIssueResponse(val row: Int, val message: String)
