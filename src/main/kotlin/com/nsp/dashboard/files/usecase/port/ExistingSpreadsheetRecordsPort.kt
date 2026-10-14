package com.nsp.dashboard.files.usecase.port

import com.nsp.dashboard.files.domain.SpreadsheetBlock
import java.util.UUID

/** Registros gravados no setor/período, independentemente dos valores da planilha. */
interface ExistingSpreadsheetRecordsPort {
    fun count(sectorId: UUID, periodId: UUID): Map<SpreadsheetBlock, Int>
}
