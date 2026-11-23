package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.shared.spreadsheet.ImportColumnChoices
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading
import com.nsp.dashboard.surgery.domain.SurgeryChecklist

data class SurgeryImportIssue(val row: Int, val message: String)
/** `columns`: colunas não reconhecidas, ensinadas e perguntas sem coluna (ensinar coluna, V36). */
data class SurgeryWorkbook(val rows: List<SurgeryChecklist>, val issues: List<SurgeryImportIssue>, val columns: ImportColumnsReading = ImportColumnsReading.NONE)
interface SurgeryWorkbookReaderPort { fun read(bytes: ByteArray, fileName: String, choices: ImportColumnChoices = ImportColumnChoices()): SurgeryWorkbook }
