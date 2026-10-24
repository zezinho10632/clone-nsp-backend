package com.nsp.dashboard.audit.adapter.rest.response

import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

@JsonPropertyOrder("id", "userId", "userEmail", "userName", "periodMonth", "periodYear", "sectorName", "action", "resource", "details", "createdAt")
data class AuditLogResponse(
    val id: UUID,
    val userId: UUID,
    val userEmail: String,
    val userName: String,
    val periodMonth: Int?,
    val periodYear: Int?,
    val sectorName: String?,
    val action: String,
    val resource: String,
    val details: String,
    val createdAt: Instant,
)

data class LastEditResponse(val userName: String, val at: java.time.Instant, val month: Int?, val resource: String)
