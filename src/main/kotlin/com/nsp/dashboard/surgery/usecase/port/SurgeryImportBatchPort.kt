package com.nsp.dashboard.surgery.usecase.port

import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.domain.SurgeryImportBatch
import com.nsp.dashboard.surgery.domain.SurgeryImportBatchItem
import com.nsp.dashboard.surgery.domain.SurgeryImportBatchMonth
import java.time.Instant
import java.util.UUID

/** Lotes de carga da Cirurgia Segura (V36): registro do que cada carga criou/atualizou e as operações de desfazer. */
interface SurgeryImportBatchPort {
    fun create(batch: SurgeryImportBatch)
    /** Chamado ANTES de gravar o checklist: no atualizado, guarda o registro anterior completo. */
    fun record(batchId: UUID, item: SurgeryImportBatchItem)
    fun finish(batchId: UUID, months: List<SurgeryImportBatchMonth>)
    /** Mais recentes primeiro. */
    fun list(limit: Int): List<SurgeryImportBatch>
    /** `lock` trava o lote até o fim da transação (dois desfazer ao mesmo tempo). */
    fun get(id: UUID, lock: Boolean = false): SurgeryImportBatch?
    fun items(batchId: UUID): List<SurgeryImportBatchItem>
    /** O registro anterior guardado no lote (só nos atualizados), para mostrar como o checklist volta a ficar. */
    fun previous(batchId: UUID, checklistId: String): SurgeryChecklist?
    /** Volta o checklist ao registro anterior guardado no lote. */
    fun restore(batchId: UUID, checklistId: String)
    /** Apaga fisicamente o checklist criado pelo lote. */
    fun remove(checklistId: String)
    fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant)
}
