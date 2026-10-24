package com.nsp.dashboard.audit.adapter.rest

import com.nsp.dashboard.audit.adapter.rest.response.AuditLogResponse
import com.nsp.dashboard.audit.usecase.port.AuditLogFilters
import com.nsp.dashboard.audit.usecase.query.ListAuditLogsQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.*
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/audit-logs")
class AuditLogController(private val listAuditLogs: ListAuditLogsQuery, private val lastEdit: com.nsp.dashboard.audit.usecase.query.GetLastEditQuery) {
    @GetMapping
    @RequiresPermission("AUDIT_LOG_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "auditLogList")
    fun list(
        @RequestParam(required = false) page: Int?,
        @RequestParam(required = false) size: Int?,
        @RequestParam(required = false) action: String?,
        @RequestParam(required = false) resource: String?,
        @RequestParam(required = false) userEmail: String?,
        @RequestParam(required = false) sectorName: String?,
        @RequestParam(required = false) month: Int?,
        @RequestParam(required = false) year: Int?,
    ): ApiResponse<PageResponse<AuditLogResponse>> = ApiResponse.ok(PageResponse.from(
        listAuditLogs.execute(AuditLogFilters(action, resource, userEmail, sectorName, month, year), PageParams.of(page, size)),
        AuditLogMapper::toResponse,
    ))

    /** Sem permissão própria: quem lança vê quem editou por último a mesma tela. */
    @GetMapping("/last-edit")
    @io.swagger.v3.oas.annotations.Operation(operationId = "auditLastEdit")
    fun lastEdit(@RequestParam area: String, @RequestParam sectorId: java.util.UUID, @RequestParam year: Int, @RequestParam(required = false) month: Int?):
        ApiResponse<com.nsp.dashboard.audit.adapter.rest.response.LastEditResponse?> =
        ApiResponse.ok(lastEdit.execute(area, sectorId, year, month)?.let { com.nsp.dashboard.audit.adapter.rest.response.LastEditResponse(it.userName, it.createdAt, it.periodMonth, it.resource) })
}
