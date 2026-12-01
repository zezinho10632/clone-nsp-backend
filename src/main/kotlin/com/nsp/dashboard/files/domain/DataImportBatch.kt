package com.nsp.dashboard.files.domain

import java.time.Instant
import java.util.UUID

/*
 * Desfazer carga da planilha mensal e da lista de notificações do ano (V40).
 * A carga grava em nove tabelas (três de indicadores e seis de notificações). Antes e depois de gravar tira-se uma "foto" das linhas dos
 * períodos tocados; a diferença entre as duas fotos é o que a carga criou, alterou e apagou, com a linha anterior de cada uma.
 */
enum class DataImportKind { MONTHLY, NOTIFICATION_LIST }

enum class DataImportAction(val code: String) { CREATED("created"), UPDATED("updated"), DELETED("deleted");
    companion object { fun of(code: String) = entries.first { it.code == code } } }

/** Uma linha de uma das tabelas da carga. `content` é a linha inteira sem `updated_at` (para comparar); `json` é a linha inteira como está. */
data class DataRow(val table: String, val id: UUID, val periodId: UUID, val updatedAt: Instant, val content: Map<String, Any?>, val json: String)
data class DataSnapshot(val rows: Map<Pair<String, UUID>, DataRow>) {
    companion object { val EMPTY = DataSnapshot(emptyMap()) }
}

/** O que a carga fez numa linha. `previous` (json) existe nas atualizadas e nas apagadas; `savedUpdatedAt` nas criadas e atualizadas. */
data class DataImportItem(val table: String, val rowId: UUID, val periodId: UUID, val action: DataImportAction,
    val previous: String? = null, val savedUpdatedAt: Instant? = null)

object DataImportDiff {
    fun between(before: DataSnapshot, after: DataSnapshot): List<DataImportItem> {
        val created = after.rows.filterKeys { it !in before.rows }.values.map { DataImportItem(it.table, it.id, it.periodId, DataImportAction.CREATED, null, it.updatedAt) }
        val updated = after.rows.mapNotNull { (key, now) -> before.rows[key]?.takeIf { it.content != now.content }
            ?.let { DataImportItem(now.table, now.id, now.periodId, DataImportAction.UPDATED, it.json, now.updatedAt) } }
        val deleted = before.rows.filterKeys { it !in after.rows }.values.map { DataImportItem(it.table, it.id, it.periodId, DataImportAction.DELETED, it.json, null) }
        return (created + updated + deleted).sortedWith(compareBy({ it.table }, { it.rowId }))
    }
}

data class DataImportBatchMonth(val month: Int, val created: Int, val updated: Int, val deleted: Int)

/** Uma carga gravada (nunca o ensaio). `month` só na planilha mensal (a lista tem vários meses em `months`). */
data class DataImportBatch(val id: UUID, val kind: DataImportKind, val fileName: String, val year: Int, val months: List<DataImportBatchMonth>,
    val created: Int, val updated: Int, val deleted: Int, val loadedById: UUID, val loadedByName: String, val loadedAt: Instant,
    val undoneAt: Instant? = null, val undoneById: UUID? = null, val undoneByName: String? = null) {
    val undone get() = undoneAt != null
}

/** Linha como está hoje, para decidir se o desfazer ainda pode mexer nela. */
data class CurrentDataRow(val updatedAt: Instant)

enum class DataUndoOutcome { DELETE, RESTORE, REINSERT, KEPT_CHANGED, KEPT_CLOSED, GONE }

object DataUndoPolicy {
    /** `current` = a linha hoje (nula se não existe); `periodStatus` = OPEN, CLOSED ou nulo se o período já não existe. */
    fun outcome(item: DataImportItem, current: CurrentDataRow?, periodStatus: String?): DataUndoOutcome = when (item.action) {
        DataImportAction.DELETED -> when {
            current != null -> DataUndoOutcome.KEPT_CHANGED          // alguém lançou de novo no lugar: não pisa
            periodStatus == null -> DataUndoOutcome.GONE
            periodStatus == "CLOSED" -> DataUndoOutcome.KEPT_CLOSED
            else -> DataUndoOutcome.REINSERT
        }
        else -> when {
            current == null -> DataUndoOutcome.GONE
            current.updatedAt != item.savedUpdatedAt -> DataUndoOutcome.KEPT_CHANGED   // mudou depois da carga: fica
            periodStatus == "CLOSED" -> DataUndoOutcome.KEPT_CLOSED
            item.action == DataImportAction.CREATED -> DataUndoOutcome.DELETE
            else -> DataUndoOutcome.RESTORE
        }
    }
}

data class DataUndoMonth(val month: Int, val deleted: Int, val restored: Int, val reinserted: Int, val kept: Int, val gone: Int)
/** `executed` = false no ensaio. `kept*` = o que ficou como estava, por motivo. */
data class DataUndoPlan(val batch: DataImportBatch, val deleted: Int, val restored: Int, val reinserted: Int, val keptChangedLater: Int,
    val keptClosedMonth: Int, val gone: Int, val months: List<DataUndoMonth>, val executed: Boolean) {
    val kept get() = keptChangedLater + keptClosedMonth
}
