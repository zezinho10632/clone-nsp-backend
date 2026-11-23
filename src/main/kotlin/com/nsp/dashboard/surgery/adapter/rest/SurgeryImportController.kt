package com.nsp.dashboard.surgery.adapter.rest

import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.surgery.usecase.command.*
import com.nsp.dashboard.surgery.usecase.query.*
import com.nsp.dashboard.surgery.adapter.rest.response.*
import io.swagger.v3.oas.annotations.Operation
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Carregar planilha da Cirurgia Segura. Permissão de carregar (SURGERY_CENTRAL_VIEW ou MONITORING_DISTRIBUTION_MANAGE) em tudo, inclusive
 * desfazer carga e colunas ensinadas (V36). `columns` (opcional) = JSON { "título ou chave normalizada": "chave da pergunta" | "ignore" }.
 */
@RestController
@RequestMapping("/surgery/import")
class SurgeryImportController(private val importer: ImportSurgeryWorkbookUseCase, private val batches: ListSurgeryImportBatchesQuery,
    private val undo: UndoSurgeryImportBatchUseCase, private val aliases: ListSurgeryColumnAliasesQuery, private val forget: ForgetSurgeryColumnAliasUseCase,
    private val mapper: ObjectMapper) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    fun preview(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?,
        @RequestParam("columns", required = false) columns: String?) = run(file,true,sector,columns)
    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    fun check(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?,
        @RequestParam("columns", required = false) columns: String?) = run(file,true,sector,columns)
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    fun load(@RequestPart("file") file: MultipartFile, @RequestParam("sector", required = false) sector: String?,
        @RequestParam("columns", required = false) columns: String?) = run(file,false,sector,columns)

    @GetMapping("/batches") @PreAuthorize(IMPORT) @Operation(operationId = "surgeryImportBatches", summary = "Cargas gravadas, da mais recente para a mais antiga")
    fun batches(): ApiResponse<List<SurgeryImportBatchResponse>> = ApiResponse.ok(batches.execute().map(SurgeryImportMapper::batch))
    @PostMapping("/batches/{id}/undo/check") @PreAuthorize(IMPORT) @Operation(operationId = "surgeryImportUndoCheck", summary = "Ensaio de desfazer uma carga (não grava)")
    fun undoCheck(@PathVariable id: UUID): ApiResponse<SurgeryImportUndoResponse> = ApiResponse.ok(SurgeryImportMapper.undo(undo.execute(id,dry = true)))
    @PostMapping("/batches/{id}/undo") @PreAuthorize(IMPORT) @Operation(operationId = "surgeryImportUndo", summary = "Desfazer uma carga")
    fun undo(@PathVariable id: UUID): ApiResponse<SurgeryImportUndoResponse> = ApiResponse.ok(SurgeryImportMapper.undo(undo.execute(id,dry = false)),"Carga desfeita")
    @GetMapping("/columns") @PreAuthorize(IMPORT) @Operation(operationId = "surgeryImportColumns", summary = "Colunas ensinadas")
    fun columns(): ApiResponse<List<SurgeryColumnAliasResponse>> = ApiResponse.ok(aliases.execute().map(SurgeryImportMapper::alias))
    @DeleteMapping("/columns/{key}") @PreAuthorize(IMPORT) @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "surgeryImportColumnForget", summary = "Esquecer uma coluna ensinada")
    fun forget(@PathVariable key: String) = forget.execute(key)

    private fun run(file: MultipartFile, dry: Boolean, sector: String?, columns: String?): ApiResponse<SurgeryImportResponse> {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx",true) != true) throw ValidationException("file","Envie a planilha .xlsx")
        val result = importer.execute(file.bytes,file.originalFilename.orEmpty(),dry,sector,choices(columns))
        val body = SurgeryImportMapper.result(result)
        return if (dry) ApiResponse.ok(body) else ApiResponse.ok(body,"Planilha carregada")
    }
    private fun choices(raw: String?): Map<String,String> = if (raw.isNullOrBlank()) emptyMap() else
        runCatching { mapper.readValue(raw, Map::class.java).entries.associate { it.key as String to it.value as String } }
            .getOrElse { throw ValidationException("columns","Escolha de colunas inválida: envie { \"título\": \"chave da pergunta\" ou \"ignore\" }") }

    private companion object { const val IMPORT = "hasAnyAuthority('SURGERY_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')" }
}
