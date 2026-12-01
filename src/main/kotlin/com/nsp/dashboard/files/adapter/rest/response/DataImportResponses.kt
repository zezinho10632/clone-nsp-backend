package com.nsp.dashboard.files.adapter.rest.response

import java.time.Instant
import java.util.UUID

data class DataImportBatchMonthResponse(val month: Int, val created: Int, val updated: Int, val deleted: Int)
/** Uma carga gravada. `kind` = MONTHLY (planilha do mês) ou NOTIFICATION_LIST (lista do ano). `deleted` = linhas que a carga apagou (a lista troca as classificações do mês). */
data class DataImportBatchResponse(val id: UUID, val kind: String, val fileName: String, val year: Int, val months: List<DataImportBatchMonthResponse>,
    val created: Int, val updated: Int, val deleted: Int, val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undone: Boolean, val undoneAt: Instant?, val undoneById: UUID?, val undoneByName: String?)
data class DataImportUndoMonthResponse(val month: Int, val deleted: Int, val restored: Int, val reinserted: Int, val kept: Int, val gone: Int)
/**
 * Desfazer (ensaio ou execução). `deleted` = criados pela carga e apagados; `restored` = voltam ao que eram; `reinserted` = apagados pela carga
 * e devolvidos; `kept` = ficam como estão (`keptChangedLater` mudaram depois da carga + `keptClosedMonth` em mês fechado); `gone` = já não existem.
 */
data class DataImportUndoResponse(val batch: DataImportBatchResponse, val executed: Boolean, val deleted: Int, val restored: Int, val reinserted: Int,
    val kept: Int, val keptChangedLater: Int, val keptClosedMonth: Int, val gone: Int, val months: List<DataImportUndoMonthResponse>)
