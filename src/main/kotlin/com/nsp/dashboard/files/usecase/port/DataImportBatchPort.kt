package com.nsp.dashboard.files.usecase.port

import com.nsp.dashboard.files.domain.*
import java.time.Instant
import java.util.UUID

/** Lotes de carga da planilha mensal e da lista do ano (V40). */
interface DataImportBatchPort {
    /** Foto das linhas dos períodos nas tabelas de indicadores e notificações. */
    fun snapshot(periodIds: Collection<UUID>): DataSnapshot
    /** Grava o lote e os itens e devolve com a contagem por mês. */
    fun save(batch: DataImportBatch, items: List<DataImportItem>): DataImportBatch
    fun list(limit: Int): List<DataImportBatch>
    fun get(id: UUID, lock: Boolean): DataImportBatch?
    fun items(batchId: UUID): List<DataImportItem>
    /** Linha como está hoje (nula se não existe). */
    fun current(table: String, id: UUID): CurrentDataRow?
    /** OPEN, CLOSED ou nulo se o período não existe mais. */
    fun periodStatus(periodId: UUID): String?
    fun periodMonths(periodIds: Collection<UUID>): Map<UUID, Int>
    fun remove(table: String, id: UUID)
    /** Devolve a linha ao que era (UPDATE com a linha anterior guardada no lote). */
    fun restore(batchId: UUID, table: String, id: UUID)
    /** Põe de volta uma linha apagada pela carga; falso se algo no lugar (mesma chave) impede. */
    fun reinsert(batchId: UUID, table: String, id: UUID): Boolean
    fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant)
}
