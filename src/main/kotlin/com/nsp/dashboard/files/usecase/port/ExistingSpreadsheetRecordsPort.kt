package com.nsp.dashboard.files.usecase.port

import com.nsp.dashboard.files.domain.SpreadsheetBlock
import java.util.UUID

/** Registros gravados no setor/período, independentemente dos valores da planilha. */
interface ExistingSpreadsheetRecordsPort {
    fun count(sectorId: UUID, periodId: UUID): Map<SpreadsheetBlock, Int>
    /** Valores gravados hoje no setor/período, com os mesmos nomes de campo da planilha (para a revisão "atual → novo"). */
    fun current(sectorId: UUID, periodId: UUID): Map<SpreadsheetBlock, Map<String, Double?>> = emptyMap()
    /** Total de notificações gravado hoje em cada período (lista de notificações: "no sistema hoje"). */
    fun notificationTotals(periodIds: Collection<UUID>): Map<UUID, Int> = emptyMap()
    /** Linhas de classificação, categoria e auto-notificação (e de descrição, se pedido) gravadas nos períodos. */
    fun breakdownRows(periodIds: Collection<UUID>, descriptions: Boolean): Int = 0
}
