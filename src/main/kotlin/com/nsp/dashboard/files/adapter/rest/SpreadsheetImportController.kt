package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.request.*
import com.nsp.dashboard.files.domain.SpreadsheetMessages
import com.nsp.dashboard.files.usecase.command.ImportSpreadsheetUseCase
import com.nsp.dashboard.files.usecase.query.PreviewSpreadsheetImportQuery
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import com.nsp.dashboard.shared.web.ApiErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.parameters.RequestBody
import io.swagger.v3.oas.annotations.responses.ApiResponse as OpenApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping(value = ["/files/spreadsheet-import"], produces = ["application/json"])
@ApiResponses(value = [
    OpenApiResponse(responseCode = "400", description = "BAD_REQUEST ou VALIDATION_ERROR", content = [Content(mediaType = "application/json", schema = Schema(implementation = ApiErrorResponse::class))]),
    OpenApiResponse(responseCode = "401", description = "UNAUTHORIZED", content = [Content(mediaType = "application/json", schema = Schema(implementation = ApiErrorResponse::class))]),
    OpenApiResponse(responseCode = "403", description = "ACCESS_DENIED", content = [Content(mediaType = "application/json", schema = Schema(implementation = ApiErrorResponse::class))]),
    OpenApiResponse(responseCode = "500", description = "INTERNAL_ERROR; na gravação, toda a transação é revertida", content = [Content(mediaType = "application/json", schema = Schema(implementation = ApiErrorResponse::class))]),
])
class SpreadsheetImportController(private val preview: PreviewSpreadsheetImportQuery, private val importer: ImportSpreadsheetUseCase) {
    // não observado: ambas as rotas multipart são novas; contrato documentado no README e OpenAPI.
    @PostMapping("/preview", consumes = ["multipart/form-data"])
    @RequiresPermission("FILE_VIEW", screenPermission = "SPREADSHEET_IMPORT")
    @OpenApiResponse(responseCode = "200", description = "Revisão e conferência da planilha")
    @Operation(operationId = "previewSpreadsheetImport", summary = "Revisar importação mensal sem gravar",
        description = "Cada aba é opcional: aba ausente ou sem dado é ignorada. O parâmetro opcional blocks escolhe as abas que entram; " +
            "a resposta traz availableBlocks (abas com dado), selectedBlocks (as que entram) e blockProblems (problemas das abas que ficaram de fora), " +
            "e todo o resto usa só as escolhidas. Aba que entra com problema de conteúdo → 400 com block e availableBlocks no detalhe.",
        requestBody = RequestBody(required = true, content = [Content(mediaType = "multipart/form-data", schema = Schema(implementation = SpreadsheetUploadRequest::class))]))
    fun preview(@SpreadsheetUpload @Parameter(hidden = true) request: SpreadsheetImportRequest) =
        preview.execute(SpreadsheetMapper.toInput(request)).let { result ->
            val response = SpreadsheetMapper.toResponse(result)
            if (result.pending.isEmpty()) ApiResponse.ok(response, SpreadsheetMessages.READY) else ApiResponse.ok(response)
        }

    @PostMapping(consumes = ["multipart/form-data"])
    @ApiResponses(value = [
        OpenApiResponse(responseCode = "200", description = "Resultado por bloco e pendências"),
        OpenApiResponse(responseCode = "409", description = "PERIOD_CLOSED", content = [Content(mediaType = "application/json", schema = Schema(implementation = ApiErrorResponse::class))]),
    ])
    @Operation(operationId = "importSpreadsheet", summary = "Importar os blocos escolhidos e resolvidos em uma transação",
        description = "Grava só as abas escolhidas em blocks (ausente = todas as que têm dado); as outras não são tocadas. Exige as permissões CREATE " +
            "dos recursos dos blocos escolhidos. Pendências são devolvidas; qualquer falha de persistência reverte todos os blocos e a auditoria.",
        requestBody = RequestBody(required = true, content = [Content(mediaType = "multipart/form-data", schema = Schema(implementation = SpreadsheetUploadRequest::class))]))
    @RequiresPermission("SPREADSHEET_IMPORT")
    fun importSpreadsheet(@SpreadsheetUpload @Parameter(hidden = true) request: SpreadsheetImportRequest) =
        ApiResponse.ok(SpreadsheetMapper.toResponse(importer.execute(SpreadsheetMapper.toInput(request))), "Importação concluída")
}
