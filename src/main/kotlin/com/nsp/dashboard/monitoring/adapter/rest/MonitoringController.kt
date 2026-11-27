package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.adapter.rest.request.*
import com.nsp.dashboard.monitoring.adapter.rest.response.*
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.security.RequiresPermission
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.*
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import java.util.UUID

@Tag(name = "monitoring")
@RestController
@RequestMapping("/monitoring")
class MonitoringController(
    private val export: GenerateMonitoringExportUseCase,
    private val me: GetMyMonitoringQuery, private val entries: GetMonitoringEntriesQuery,
    private val panel: GetMonitoringPanelQuery, private val fields: GetMonitoringFieldsQuery,
    private val distribution: GetMonitoringDistributionQuery, private val saveEntry: SaveMonitoringEntryUseCase,
    private val deleteEntry: DeleteMonitoringEntryUseCase, private val send: SendMonitoringUnitUseCase,
    private val saveFields: SaveMonitoringFieldsUseCase, private val saveDistribution: SaveMonitoringDistributionUseCase,
    private val deleteDistribution: DeleteMonitoringDistributionUseCase, private val copyDistribution: CopyMonitoringDistributionUseCase,
    private val offlineUsage: GetMonitoringOfflineUsageQuery, private val approve: ApproveMonitoringUnitUseCase, private val chooseIndicator: ChooseMonitoringIndicatorUseCase,
    private val sectorRules: ListMonitoringSectorRulesQuery, private val setSectorRule: SetMonitoringSectorRuleUseCase,
) {
    @GetMapping("/export") @RequiresPermission("MONITORING_PANEL_VIEW") @Operation(operationId = "monitoringExport")
    fun export(@RequestParam competence: String): ResponseEntity<ByteArray> {
        val bytes = export.execute(competence)
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"monitoramento-$competence.xlsx\"")
            .body(bytes)
    }

    @GetMapping("/me") @Operation(operationId = "monitoringMe")
    fun me(@RequestParam competence: String): ApiResponse<List<MonitoringUnitResponse>> = ApiResponse.ok(me.execute(competence).map(MonitoringMapper::unit))

    @GetMapping("/entries") @Operation(operationId = "monitoringEntries")
    fun entries(@RequestParam competence: String, @RequestParam sectorId: UUID, @RequestParam(required = false) kind: String?): ApiResponse<MonitoringEntriesResponse> = ApiResponse.ok(MonitoringMapper.entries(entries.execute(competence, sectorId, kind)))

    @PutMapping("/entries/{id}") @Operation(operationId = "monitoringEntrySave")
    fun saveEntry(@PathVariable id: UUID, @RequestBody request: SaveMonitoringEntryRequest): ApiResponse<MonitoringEntryResponse> = ApiResponse.ok(MonitoringMapper.entry(saveEntry.execute(MonitoringMapper.input(id, request))), "Lançamento salvo")

    @DeleteMapping("/entries/{id}") @RequiresPermission("MONITORING_ENTRY_DELETE") @Operation(operationId = "monitoringEntryDelete")
    fun deleteEntry(@PathVariable id: UUID, @RequestParam(required = false) reason: String?): ApiResponse<MonitoringEntryResponse> = ApiResponse.ok(MonitoringMapper.entry(deleteEntry.execute(id, reason)), "Lançamento excluído")

    @PostMapping("/send") @RequiresPermission("MONITORING_SEND") @Operation(operationId = "monitoringSend")
    fun send(@RequestBody request: SendMonitoringUnitRequest): ApiResponse<MonitoringSendResponse> = ApiResponse.ok(MonitoringMapper.send(send.execute(request.competence, request.sectorId)), "Monitoramento enviado")

    @PostMapping("/approve") @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringApprove")
    fun approve(@RequestBody request: SendMonitoringUnitRequest): ApiResponse<MonitoringApproveResponse> = ApiResponse.ok(MonitoringMapper.approve(approve.execute(request.competence, request.sectorId)), "Monitoramento aprovado; o Dashboard foi atualizado")

    @PutMapping("/indicator-choice") @Operation(operationId = "monitoringIndicatorChoiceSave")
    fun saveIndicatorChoice(@RequestBody request: SaveMonitoringIndicatorChoiceRequest): ApiResponse<MonitoringIndicatorChoiceResultResponse> =
        ApiResponse.ok(MonitoringMapper.choice(chooseIndicator.execute(request.competence, request.sectorId, request.meta, request.questionKey)), "Escolha do Dashboard salva")

    @GetMapping("/panel") @RequiresPermission("MONITORING_PANEL_VIEW") @Operation(operationId = "monitoringPanel")
    fun panel(@RequestParam competence: String, @RequestParam(required = false) sectorId: UUID?): ApiResponse<MonitoringPanelResponse> = ApiResponse.ok(MonitoringMapper.panel(panel.execute(competence, sectorId)))

    @GetMapping("/offline-usage") @RequiresPermission("MONITORING_PANEL_VIEW") @Operation(operationId = "monitoringOfflineUsage")
    fun offlineUsage(@RequestParam competence: String): ApiResponse<MonitoringOfflineUsageResponse> = ApiResponse.ok(MonitoringMapper.offlineUsage(offlineUsage.execute(competence)))

    @GetMapping("/fields") @Operation(operationId = "monitoringFields")
    fun fields(): ApiResponse<MonitoringFieldsResponse> = ApiResponse.ok(MonitoringMapper.fields(fields.execute()))

    @PutMapping("/fields") @RequiresPermission("MONITORING_FIELDS_MANAGE") @Operation(operationId = "monitoringFieldsSave")
    fun saveFields(@RequestBody request: SaveMonitoringFieldsRequest): ApiResponse<MonitoringFieldsResponse> {
        val revision = saveFields.execute(request.version, request.metas.mapValues { it.value.map(MonitoringMapper::question) }, request.profile)
        return ApiResponse.ok(MonitoringMapper.fields(revision.fields, revision.changes), "Campos das metas salvos")
    }
    @GetMapping("/distribution") @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringDistribution")
    fun distribution(@RequestParam competence: String): ApiResponse<List<MonitoringDistributionResponse>> = ApiResponse.ok(distribution.execute(competence).map(MonitoringMapper::distribution))

    @PutMapping("/distribution") @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringDistributionSave")
    fun saveDistribution(@RequestBody request: SaveMonitoringDistributionRequest): ApiResponse<MonitoringDistributionResponse> = ApiResponse.ok(MonitoringMapper.distribution(saveDistribution.execute(MonitoringMapper.input(request))), "Distribuição salva")

    @DeleteMapping("/distribution") @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringDistributionDelete")
    fun deleteDistribution(@RequestParam competence: String, @RequestParam sectorId: UUID): ApiResponse<Boolean> {
        deleteDistribution.execute(competence, sectorId)
        return ApiResponse.ok(true, "Distribuição removida")
    }
    @PostMapping("/distribution/copy") @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringDistributionCopy")
    fun copyDistribution(@RequestBody request: CopyMonitoringDistributionRequest): ApiResponse<List<MonitoringDistributionResponse>> = ApiResponse.ok(copyDistribution.execute(request.competence).map(MonitoringMapper::distribution), "Distribuição copiada do mês anterior")

    @GetMapping("/sector-rules") @RequiresPermission("MONITORING_FIELDS_MANAGE") @Operation(operationId = "monitoringSectorRules")
    fun sectorRules(@RequestParam competence: String): ApiResponse<List<MonitoringSectorRuleRowResponse>> = ApiResponse.ok(sectorRules.execute(competence).map(MonitoringMapper::sectorRule))

    /** Ensaio: os meses que a mudança alcança, sem gravar. */
    @PostMapping("/sector-rules/{sectorId}/{rule}/check") @RequiresPermission("MONITORING_FIELDS_MANAGE") @Operation(operationId = "monitoringSectorRuleCheck")
    fun checkSectorRule(@PathVariable sectorId: UUID, @PathVariable rule: String, @RequestBody request: SetMonitoringSectorRuleRequest): ApiResponse<MonitoringSectorRuleChangeResponse> =
        ApiResponse.ok(MonitoringMapper.sectorRuleChange(setSectorRule.execute(MonitoringMapper.sectorRuleInput(sectorId, rule, request), dry = true)))

    @PutMapping("/sector-rules/{sectorId}/{rule}") @RequiresPermission("MONITORING_FIELDS_MANAGE") @Operation(operationId = "monitoringSectorRuleSet")
    fun setSectorRule(@PathVariable sectorId: UUID, @PathVariable rule: String, @RequestBody request: SetMonitoringSectorRuleRequest): ApiResponse<MonitoringSectorRuleChangeResponse> =
        ApiResponse.ok(MonitoringMapper.sectorRuleChange(setSectorRule.execute(MonitoringMapper.sectorRuleInput(sectorId, rule, request))), "Regra da unidade gravada")
}
