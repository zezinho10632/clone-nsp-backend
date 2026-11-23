package com.nsp.dashboard.birth.usecase.port

import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.domain.BirthImportBatch
import com.nsp.dashboard.birth.domain.BirthImportBatchItem
import com.nsp.dashboard.birth.domain.BirthImportBatchMonth
import java.time.Instant
import java.util.UUID

/** Lotes de carga do Parto Seguro (V36): registro do que cada carga criou/atualizou e as operações de desfazer. */
interface BirthImportBatchPort {
    fun create(batch: BirthImportBatch)
    /** Chamado ANTES de gravar o checklist: no atualizado, guarda o registro anterior completo. */
    fun record(batchId: UUID, item: BirthImportBatchItem)
    fun finish(batchId: UUID, months: List<BirthImportBatchMonth>)
    fun list(limit: Int): List<BirthImportBatch>
    fun get(id: UUID, lock: Boolean = false): BirthImportBatch?
    fun items(batchId: UUID): List<BirthImportBatchItem>
    /** O registro anterior guardado no lote (só nos atualizados), para mostrar como o checklist volta a ficar. */
    fun previous(batchId: UUID, checklistId: String): BirthChecklist?
    fun restore(batchId: UUID, checklistId: String)
    fun remove(checklistId: String)
    fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant)
}
