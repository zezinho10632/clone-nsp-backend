package com.nsp.dashboard.reporting.adapter.rest

import com.nsp.dashboard.reporting.usecase.query.*
import com.nsp.dashboard.reporting.usecase.command.WriteReportAnalysisUseCase
import com.nsp.dashboard.reporting.adapter.rest.request.ReportAnalysisRequest
import jakarta.validation.Valid
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/reports")
class ReportingController(private val dashboard: GetDashboardReportQuery, private val monthly: GetMonthlyReportQuery,
    private val audit: GetNotificationConsistencyAuditQuery,
    private val analysis: WriteReportAnalysisUseCase, private val export: com.nsp.dashboard.reporting.usecase.command.ExportLaunchMonthUseCase) {
    @PostMapping("/analysis", consumes = ["application/json"], produces = ["application/json"])
    @RequiresPermission("REPORT_VIEW", screenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingAnalysis")
    fun analysis(@Valid @RequestBody request: ReportAnalysisRequest) =
        ApiResponse.ok(ReportingMapper.toResponse(analysis.execute(ReportingMapper.toInput(request))))

    @GetMapping("/dashboard")
    @RequiresPermission("REPORT_VIEW", screenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingDashboard")
    fun dashboard(@RequestParam years: List<Int>, @RequestParam(required = false) sectorId: UUID?) =
        ApiResponse.ok(dashboard.execute(years, sectorId).map(ReportingMapper::toResponse))

    @GetMapping("/historical-series")
    @RequiresPermission("REPORT_VIEW", screenPermission = "HISTORICAL_SERIES_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingHistoricalSeries")
    fun historicalSeries(@RequestParam years: List<Int>, @RequestParam(required = false) sectorId: UUID?) =
        ApiResponse.ok(dashboard.execute(years, sectorId).map(ReportingMapper::toResponse))

    @GetMapping("/notifications/consistency-audit")
    @RequiresPermission("AUDIT_LOG_VIEW", screenPermission = "XRAY_MANAGE")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingAudit")
    fun audit(@RequestParam year: Int) = ApiResponse.ok(ReportingMapper.toResponse(audit.execute(year)))

    @GetMapping("/notifications/total")
    @RequiresPermission("REPORT_VIEW", screenPermission = "NOTIFICATION_TOTAL_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingTotal")
    fun total(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.TOTAL, sectorId, year)
    @GetMapping("/notifications/classification")
    @RequiresPermission("REPORT_VIEW", screenPermission = "NOTIFICATION_BY_CLASSIFICATION_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingClassification")
    fun classification(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.CLASSIFICATION, sectorId, year)
    @GetMapping("/notifications/description")
    @RequiresPermission("REPORT_VIEW", screenPermission = "NOTIFICATION_BY_DESCRIPTION_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingDescription")
    fun description(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.DESCRIPTION, sectorId, year)
    @GetMapping("/notifications/professional-category")
    @RequiresPermission("REPORT_VIEW", screenPermission = "NOTIFICATION_BY_PROFESSIONAL_CATEGORY_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingCategory")
    fun category(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.PROFESSIONAL_CATEGORY, sectorId, year)
    @GetMapping("/self-notifications")
    @RequiresPermission("REPORT_VIEW", screenPermission = "SELF_NOTIFICATION_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingSelf")
    fun self(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.SELF, sectorId, year)
    @GetMapping("/indicators/compliance")
    @RequiresPermission("REPORT_VIEW", screenPermission = "COMPLIANCE_INDICATOR_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingCompliance")
    fun compliance(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.COMPLIANCE, sectorId, year)
    @GetMapping("/indicators/fall-risk")
    @RequiresPermission("REPORT_VIEW", screenPermission = "FALL_RISK_INDICATOR_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingFall")
    fun fall(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.FALL_RISK, sectorId, year)
    @GetMapping("/indicators/pressure-injury")
    @RequiresPermission("REPORT_VIEW", screenPermission = "PRESSURE_INJURY_INDICATOR_VIEW", orScreenPermission = "DASHBOARD_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingPressure")
    fun pressure(@RequestParam sectorId: UUID, @RequestParam year: Int) = report(MonthlyReportKind.PRESSURE_INJURY, sectorId, year)
    private fun report(kind: MonthlyReportKind, sectorId: UUID, year: Int) = ApiResponse.ok(ReportingMapper.toResponse(monthly.execute(kind, sectorId, year)))

    @GetMapping("/month-export")
    @RequiresPermission("REPORT_VIEW")
    @io.swagger.v3.oas.annotations.Operation(operationId = "reportingMonthExport")
    fun monthExport(@RequestParam competence: String): org.springframework.http.ResponseEntity<ByteArray> = org.springframework.http.ResponseEntity.ok()
        .contentType(org.springframework.http.MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"lancamentos-$competence.xlsx\"")
        .body(export.execute(competence))
}
