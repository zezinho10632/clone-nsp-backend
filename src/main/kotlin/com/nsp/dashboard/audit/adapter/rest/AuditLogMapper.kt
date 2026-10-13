package com.nsp.dashboard.audit.adapter.rest

import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.adapter.rest.response.AuditLogResponse

object AuditLogMapper {
    fun toResponse(entry: AuditLog) = AuditLogResponse(
        entry.id, entry.userId, entry.userEmail, entry.userName, entry.periodMonth, entry.periodYear,
        entry.sectorName, entry.action.name, entry.resource, entry.details, entry.createdAt,
    )
}
