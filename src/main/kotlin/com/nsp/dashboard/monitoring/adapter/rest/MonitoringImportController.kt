package com.nsp.dashboard.monitoring.adapter.rest

import com.nsp.dashboard.monitoring.adapter.rest.response.*
import com.nsp.dashboard.monitoring.domain.ImportIssue
import com.nsp.dashboard.monitoring.usecase.command.*
import com.nsp.dashboard.monitoring.usecase.query.*
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/** Carregar no sistema a planilha que os colaboradores preenchem no tablet: primeiro a prévia, depois a gravação. */
@Tag(name = "monitoring")
@RestController
@RequestMapping("/monitoring/import")
class MonitoringImportController(
    private val preview: PreviewMonitoringImportQuery, private val importer: ImportMonitoringWorkbookUseCase, private val mapper: ObjectMapper,
) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportPreview", summary = "Ler a planilha do tablet sem gravar")
    fun preview(@RequestPart("file") file: MultipartFile): ApiResponse<MonitoringImportPreviewResponse> {
        val result = preview.execute(bytes(file), file.originalFilename.orEmpty())
        return ApiResponse.ok(MonitoringImportPreviewResponse(result.fileName, result.person, result.competence, result.patients, result.hygiene,
            result.units.map { MonitoringImportUnitResponse(it.source, it.sectorId, it.sure, it.patients, it.hygiene, it.responsibleName, it.sent) }, result.issues.map(::issue)))
    }

    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImportCheck", summary = "Ensaiar o carregamento da planilha do tablet",
        description = "Mesmos campos da gravação. Conta, por unidade, o que é novo, o que muda e o que já está igual no sistema, sem gravar nada.")
    fun check(
        @RequestPart("file") file: MultipartFile, @RequestParam competence: String, @RequestParam authorId: UUID,
        @RequestParam units: String, @RequestParam(required = false) collaboratorId: UUID?,
    ): ApiResponse<MonitoringImportResultResponse> = ApiResponse.ok(response(run(file, competence, authorId, units, collaboratorId, dryRun = true)))

    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("MONITORING_DISTRIBUTION_MANAGE") @Operation(operationId = "monitoringImport", summary = "Gravar os lançamentos da planilha do tablet",
        description = "`units` é um JSON { \"nome na planilha\": \"id da unidade\" }. Carregar o mesmo arquivo de novo atualiza em vez de duplicar.")
    fun import(
        @RequestPart("file") file: MultipartFile, @RequestParam competence: String, @RequestParam authorId: UUID,
        @RequestParam units: String, @RequestParam(required = false) collaboratorId: UUID?,
    ): ApiResponse<MonitoringImportResultResponse> =
        ApiResponse.ok(response(run(file, competence, authorId, units, collaboratorId, dryRun = false)), "Planilha carregada")

    private fun run(file: MultipartFile, competence: String, authorId: UUID, units: String, collaboratorId: UUID?, dryRun: Boolean): ImportMonitoringWorkbookResult {
        val map = runCatching { mapper.readValue(units, Map::class.java).entries.associate { it.key as String to UUID.fromString(it.value as String) } }
            .getOrElse { throw ValidationException("units", "Unidades inválidas") }
        return importer.execute(ImportMonitoringWorkbookInput(bytes(file), file.originalFilename.orEmpty(), competence, authorId, map, collaboratorId, dryRun))
    }
    private fun response(result: ImportMonitoringWorkbookResult) = MonitoringImportResultResponse(result.created, result.updated, result.unchanged, result.skipped,
        result.issues.map(::issue), result.units.map { MonitoringImportUnitCountResponse(it.source, it.created, it.updated, it.unchanged, it.skipped, it.filled) }, result.filled)

    private fun bytes(file: MultipartFile): ByteArray {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx", ignoreCase = true) != true) throw ValidationException("file", "Envie a planilha .xlsx")
        return file.bytes
    }
    private fun issue(it: ImportIssue) = MonitoringImportIssueResponse(it.sheet, it.row, it.unit, it.patient, it.message, it.blocking)
}
