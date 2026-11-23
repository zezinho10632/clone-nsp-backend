package com.nsp.dashboard.birth.adapter.rest

import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.birth.usecase.command.*
import com.nsp.dashboard.birth.usecase.query.*
import com.nsp.dashboard.birth.adapter.rest.response.*
import io.swagger.v3.oas.annotations.Operation
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/**
 * Carregar planilha do Parto Seguro. Permissão de carregar (BIRTH_CENTRAL_VIEW ou MONITORING_DISTRIBUTION_MANAGE) em tudo, inclusive
 * desfazer carga e colunas ensinadas (V36). `columns` (opcional) = JSON { "título ou chave normalizada": "chave da pergunta" | "ignore" }.
 */
@RestController
@RequestMapping("/birth/import")
class BirthImportController(private val importer: ImportBirthWorkbookUseCase, private val batches: ListBirthImportBatchesQuery,
    private val undo: UndoBirthImportBatchUseCase, private val aliases: ListBirthColumnAliasesQuery, private val forget: ForgetBirthColumnAliasUseCase,
    private val mapper: ObjectMapper) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    @Operation(operationId = "birthImportPreview")
    fun preview(@RequestPart("file") file: MultipartFile, @RequestParam("columns", required = false) columns: String?) = run(file,true,columns)
    @PostMapping("/check", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    @Operation(operationId = "birthImportCheck")
    fun check(@RequestPart("file") file: MultipartFile, @RequestParam("columns", required = false) columns: String?) = run(file,true,columns)
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize(IMPORT)
    @Operation(operationId = "birthImportLoad")
    fun load(@RequestPart("file") file: MultipartFile, @RequestParam("columns", required = false) columns: String?) = run(file,false,columns)

    @GetMapping("/batches") @PreAuthorize(IMPORT) @Operation(operationId = "birthImportBatches", summary = "Cargas gravadas, da mais recente para a mais antiga")
    fun batches(): ApiResponse<List<BirthImportBatchResponse>> = ApiResponse.ok(batches.execute().map(BirthImportMapper::batch))
    @PostMapping("/batches/{id}/undo/check") @PreAuthorize(IMPORT) @Operation(operationId = "birthImportUndoCheck", summary = "Ensaio de desfazer uma carga (não grava)")
    fun undoCheck(@PathVariable id: UUID): ApiResponse<BirthImportUndoResponse> = ApiResponse.ok(BirthImportMapper.undo(undo.execute(id,dry = true)))
    @PostMapping("/batches/{id}/undo") @PreAuthorize(IMPORT) @Operation(operationId = "birthImportUndo", summary = "Desfazer uma carga")
    fun undo(@PathVariable id: UUID): ApiResponse<BirthImportUndoResponse> = ApiResponse.ok(BirthImportMapper.undo(undo.execute(id,dry = false)),"Carga desfeita")
    @GetMapping("/columns") @PreAuthorize(IMPORT) @Operation(operationId = "birthImportColumns", summary = "Colunas ensinadas")
    fun columns(): ApiResponse<List<BirthColumnAliasResponse>> = ApiResponse.ok(aliases.execute().map(BirthImportMapper::alias))
    @DeleteMapping("/columns/{key}") @PreAuthorize(IMPORT) @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "birthImportColumnForget", summary = "Esquecer uma coluna ensinada")
    fun forget(@PathVariable key: String) = forget.execute(key)

    private fun run(file: MultipartFile, dry: Boolean, columns: String?): ApiResponse<BirthImportResponse> {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx",true) != true) throw ValidationException("file","Envie a planilha .xlsx")
        val result = importer.execute(file.bytes,file.originalFilename.orEmpty(),dry,choices(columns))
        val body = BirthImportMapper.result(result)
        return if (dry) ApiResponse.ok(body) else ApiResponse.ok(body,"Planilha carregada")
    }
    private fun choices(raw: String?): Map<String,String> = if (raw.isNullOrBlank()) emptyMap() else
        runCatching { mapper.readValue(raw, Map::class.java).entries.associate { it.key as String to it.value as String } }
            .getOrElse { throw ValidationException("columns","Escolha de colunas inválida: envie { \"título\": \"chave da pergunta\" ou \"ignore\" }") }

    private companion object { const val IMPORT = "hasAnyAuthority('BIRTH_CENTRAL_VIEW','MONITORING_DISTRIBUTION_MANAGE')" }
}
