package com.nsp.dashboard.files.adapter.rest.request

import com.nsp.dashboard.files.domain.ParsedSpreadsheet
import com.nsp.dashboard.files.domain.SpreadsheetBlock
import io.swagger.v3.oas.annotations.media.Schema

/** Resolvido antes da segurança de método: arquivo/campos inválidos têm precedência sobre 403. */
data class SpreadsheetImportRequest(val month: Int, val year: Int, val spreadsheet: ParsedSpreadsheet, val fileName: String = "planilha.xlsx",
    val blocks: Set<SpreadsheetBlock>? = null)

@Schema(name = "SpreadsheetUploadRequest")
data class SpreadsheetUploadRequest(
    @field:Schema(type = "string", format = "binary", requiredMode = Schema.RequiredMode.REQUIRED) val file: String,
    @field:Schema(minimum = "1", maximum = "12", requiredMode = Schema.RequiredMode.REQUIRED) val month: Int,
    @field:Schema(minimum = "2000", maximum = "2100", requiredMode = Schema.RequiredMode.REQUIRED) val year: Int,
    @field:Schema(description = "Abas que entram na carga, separadas por vírgula (sem diferenciar caixa; espaços ignorados): " +
        "NOTIFICATIONS, COMPLIANCE, FALL_RISK, PRESSURE_INJURY, ADVERSE_EVENTS. Ausente ou vazio = todas as que têm dado no arquivo. " +
        "Aba escolhida sem dado é ignorada; nome desconhecido, ou escolha sem nenhuma aba com dado, → 400 VALIDATION_ERROR no campo blocks. " +
        "Aba com problema de conteúdo (BAD_NUMBER, MISSING_COLUMN...) só recusa se entrar na carga (escolhida, ou sem escolha): 400 com o erro dela " +
        "e block/availableBlocks no item de fields; aba não escolhida com problema não impede nada.",
        example = "NOTIFICATIONS,ADVERSE_EVENTS", requiredMode = Schema.RequiredMode.NOT_REQUIRED) val blocks: String? = null,
)

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class SpreadsheetUpload
