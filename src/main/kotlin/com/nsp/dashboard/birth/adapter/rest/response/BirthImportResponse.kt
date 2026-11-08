package com.nsp.dashboard.birth.adapter.rest.response

data class BirthImportResponse(val months: List<BirthImportMonthResponse>, val issues: List<BirthImportIssueResponse>)
data class BirthImportMonthResponse(val competence: String, val created: Int, val updated: Int, val unchanged: Int, val skipped: Int)
data class BirthImportIssueResponse(val row: Int, val message: String)
