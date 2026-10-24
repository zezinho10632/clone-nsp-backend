package com.nsp.dashboard.xray.adapter.rest

import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.xray.adapter.rest.request.*
import com.nsp.dashboard.xray.adapter.rest.response.XrayReportResponse
import com.nsp.dashboard.xray.usecase.command.*
import com.nsp.dashboard.xray.usecase.query.*
import io.swagger.v3.oas.annotations.Operation
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/xray")
class XrayController(private val create: CreateXrayRunUseCase, private val list: ListXrayRunsQuery, private val get: GetXrayRunQuery,
    private val reading: WriteXrayReadingUseCase, private val report: RegisterXrayReportUseCase, private val finding: GetXrayFindingQuery,
    private val action: TreatXrayFindingUseCase, private val history: ListXrayHistoryQuery, private val unify: UnifyXrayFindingUseCase) {
    @PostMapping("/runs") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayCreateRun")
    fun create(@RequestBody request: CreateXrayRunRequest) = ApiResponse.ok(XrayMapper.full(create.execute(XrayMapper.input(request))))
    @GetMapping("/runs") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayListRuns")
    fun list() = ApiResponse.ok(list.execute().map(XrayMapper::summary))
    @GetMapping("/runs/{id}") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayGetRun")
    fun get(@PathVariable id: UUID) = ApiResponse.ok(XrayMapper.full(get.execute(id)))
    @PostMapping("/runs/{id}/reading") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayWriteReading")
    fun reading(@PathVariable id: UUID, @RequestBody request: WriteXrayReadingRequest) = ApiResponse.ok(XrayMapper.full(reading.execute(id,request.source)))
    @PostMapping("/runs/{id}/reports") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayRegisterReport")
    fun report(@PathVariable id: UUID, @RequestBody request: RegisterXrayReportRequest): ApiResponse<XrayReportResponse> {
        report.execute(id,XrayMapper.input(request)); return ApiResponse.ok(XrayReportResponse())
    }
    @GetMapping("/findings/{id}") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayGetFinding")
    fun finding(@PathVariable id: UUID) = ApiResponse.ok(XrayMapper.history(finding.execute(id)))
    @PostMapping("/findings/{id}/action") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayTreatFinding")
    fun action(@PathVariable id: UUID, @RequestBody request: TreatXrayFindingRequest) = ApiResponse.ok(XrayMapper.action(action.execute(id,XrayMapper.input(request))))
    @PostMapping("/findings/{id}/unify") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayUnifyFinding")
    fun unify(@PathVariable id: UUID, @RequestBody request: UnifyXrayFindingRequest) = ApiResponse.ok(XrayMapper.action(unify.execute(id, request.name)))
    @GetMapping("/history") @RequiresPermission("XRAY_MANAGE") @Operation(operationId="xrayHistory")
    fun history(@RequestParam(required=false) kind: String?) = ApiResponse.ok(history.execute(kind).map(XrayMapper::event))
}
