package com.nsp.dashboard.xray.adapter.rest.request

import java.util.UUID

data class CreateXrayRunRequest(val year: Int? = null, val from: Int? = null, val to: Int? = null, val sectorId: UUID? = null)
data class WriteXrayReadingRequest(val source: String? = null)
data class TreatXrayFindingRequest(val status: String? = null, val note: String? = null)
data class UnifyXrayFindingRequest(val name: String? = null)
data class RegisterXrayReportRequest(val filename: String? = null, val pages: Int? = null)
