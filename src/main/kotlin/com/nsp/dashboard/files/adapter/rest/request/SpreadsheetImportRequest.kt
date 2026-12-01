package com.nsp.dashboard.files.adapter.rest.request

import com.nsp.dashboard.files.domain.ParsedSpreadsheet
import io.swagger.v3.oas.annotations.media.Schema

/** Resolvido antes da segurança de método: arquivo/campos inválidos têm precedência sobre 403. */
data class SpreadsheetImportRequest(val month: Int, val year: Int, val spreadsheet: ParsedSpreadsheet, val fileName: String = "planilha.xlsx")

@Schema(name = "SpreadsheetUploadRequest")
data class SpreadsheetUploadRequest(
    @field:Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.REQUIRED) val file: String,
    @field:Schema(minimum = "1", maximum = "12", requiredMode = Schema.RequiredMode.REQUIRED) val month: Int,
    @field:Schema(minimum = "2000", maximum = "2100", requiredMode = Schema.RequiredMode.REQUIRED) val year: Int,
)

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class SpreadsheetUpload
