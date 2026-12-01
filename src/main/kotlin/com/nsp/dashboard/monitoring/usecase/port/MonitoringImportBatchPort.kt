package com.nsp.dashboard.monitoring.usecase.port

import com.nsp.dashboard.monitoring.domain.*
import java.time.Instant
import java.util.UUID

/** Lotes de carga da planilha do tablet (V39): o que cada carga criou/atualizou e as operações de desfazer. */
interface MonitoringImportBatchPort {
    fun create(batch: MonitoringImportBatch)
    /** Chamado ANTES de gravar o lançamento: no atualizado, guarda o registro anterior completo. */
    fun record(batchId: UUID, item: MonitoringImportBatchItem)
    fun finish(batchId: UUID, months: List<MonitoringImportBatchMonth>)
    /** Mais recentes primeiro. */
    fun list(limit: Int): List<MonitoringImportBatch>
    /** `lock` trava o lote até o fim da transação (dois desfazer ao mesmo tempo). */
    fun get(id: UUID, lock: Boolean = false): MonitoringImportBatch?
    fun items(batchId: UUID): List<MonitoringImportBatchItem>
    /** O lançamento como era antes do lote (só nos atualizados), para mostrar como ele volta a ficar. */
    fun previous(batchId: UUID, entryId: UUID): MonitoringEntry?
    /** Devolve o lançamento ao registro anterior guardado no lote (as correções do histórico ficam). */
    fun restore(batchId: UUID, entryId: UUID)
    /** Apaga fisicamente o lançamento criado pelo lote (e o histórico dele, que só existe se mudou depois; nesse caso ele nem chega aqui). */
    fun remove(entryId: UUID)
    fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant)
}

/** Colunas ensinadas da planilha do tablet (V39, tabela `monitoring_column_aliases`). */
interface MonitoringColumnAliasPort {
    fun list(): List<MonitoringColumnAlias>
    fun save(alias: MonitoringColumnAlias)
    fun delete(key: String): Boolean
}
