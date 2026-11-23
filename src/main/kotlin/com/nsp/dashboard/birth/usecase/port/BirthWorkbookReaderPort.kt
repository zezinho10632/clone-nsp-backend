package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.shared.spreadsheet.ImportColumnChoices
import com.nsp.dashboard.shared.spreadsheet.ImportColumnsReading

data class BirthImportIssue(val row: Int, val message: String)
/** `columns`: colunas não reconhecidas, ensinadas e perguntas sem coluna (ensinar coluna, V36). */
data class BirthWorkbook(val rows: List<BirthChecklist>, val issues: List<BirthImportIssue>, val columns: ImportColumnsReading = ImportColumnsReading.NONE)
interface BirthWorkbookReaderPort { fun read(bytes: ByteArray, fileName: String, choices: ImportColumnChoices = ImportColumnChoices()): BirthWorkbook }
