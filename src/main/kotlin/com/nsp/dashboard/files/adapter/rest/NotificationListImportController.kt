package com.nsp.dashboard.files.adapter.rest

import com.nsp.dashboard.files.adapter.rest.request.NotificationListChoicesRequest
import com.nsp.dashboard.files.adapter.rest.response.NotificationListImportResponse
import com.nsp.dashboard.files.adapter.rest.response.NotificationListPreviewResponse
import com.nsp.dashboard.files.domain.NotificationListPolicy
import com.nsp.dashboard.files.usecase.command.ImportNotificationListUseCase
import com.nsp.dashboard.files.usecase.port.SpreadsheetReaderPort
import com.nsp.dashboard.files.usecase.query.NotificationListInput
import com.nsp.dashboard.files.usecase.query.PreviewNotificationListQuery
import com.nsp.dashboard.shared.domain.ValidationException
import com.nsp.dashboard.shared.security.RequiresPermission
import com.nsp.dashboard.shared.web.ApiResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import tools.jackson.databind.ObjectMapper

/**
 * Lista de notificações (uma linha por notificação, com a coluna MÊS), como a "NOTIFICAÇÃO 2025" do NQSP: primeiro a
 * prévia com as pendências, depois a gravação com as escolhas da ficha.
 */
@Tag(name = "files")
@RestController
@RequestMapping("/files/notification-list")
class NotificationListImportController(private val preview: PreviewNotificationListQuery, private val importer: ImportNotificationListUseCase,
    private val reader: SpreadsheetReaderPort, private val mapper: ObjectMapper) {
    @PostMapping("/preview", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("SPREADSHEET_IMPORT")
    @Operation(operationId = "notificationListPreview", summary = "Ler a lista de notificações sem gravar",
        description = "`choices` (opcional) é o JSON da ficha. Planilha que não é lista de notificações devolve 400 NOT_NOTIFICATION_LIST.")
    fun preview(@RequestPart("file") file: MultipartFile, @RequestParam(required = false) choices: String?): ApiResponse<NotificationListPreviewResponse> =
        ApiResponse.ok(NotificationListMapper.toResponse(preview.execute(input(file, choices))))

    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @RequiresPermission("SPREADSHEET_IMPORT")
    @Operation(operationId = "notificationListImport", summary = "Gravar a lista de notificações",
        description = "Substitui, nas unidades e meses da lista, total, auto-notificação, classificação, categoria e (se escolhido) descrição. Recusa com pendência.")
    fun import(@RequestPart("file") file: MultipartFile, @RequestParam choices: String): ApiResponse<NotificationListImportResponse> =
        ApiResponse.ok(NotificationListMapper.toResponse(importer.execute(input(file, choices))), "Lista de notificações carregada")

    private fun input(file: MultipartFile, choices: String?): NotificationListInput {
        if (file.isEmpty || file.originalFilename?.endsWith(".xlsx", ignoreCase = true) != true) throw ValidationException("file", "Envie a planilha .xlsx")
        val request = choices?.takeIf { it.isNotBlank() }?.let {
            runCatching { mapper.readValue(it, NotificationListChoicesRequest::class.java) }.getOrElse { throw ValidationException("choices", "Escolhas inválidas") }
        }
        val name = file.originalFilename.orEmpty()
        return NotificationListInput(NotificationListPolicy.parse(reader.read(file.bytes), name), name, NotificationListMapper.toChoices(request))
    }
}
