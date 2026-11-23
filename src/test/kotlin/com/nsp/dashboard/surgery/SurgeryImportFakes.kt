package com.nsp.dashboard.surgery

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryColumnAliasPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportBatchPort
import com.nsp.dashboard.surgery.usecase.port.SurgeryMonthDeletionPort
import java.time.Instant
import java.util.UUID

/** Lotes em memória: guarda o registro anterior lendo o mesmo `store` que o repositório fictício (como o adapter faz no banco). */
class InMemorySurgeryBatches(private val store: MutableMap<String, SurgeryChecklist>): SurgeryImportBatchPort {
    val batches = linkedMapOf<UUID, SurgeryImportBatch>()
    val items = linkedMapOf<UUID, MutableList<Pair<SurgeryImportBatchItem, SurgeryChecklist?>>>()
    override fun create(batch: SurgeryImportBatch) { batches[batch.id] = batch; items[batch.id] = mutableListOf() }
    override fun record(batchId: UUID, item: SurgeryImportBatchItem) {
        val previous = if (item.action == SurgeryImportBatchAction.UPDATED) store.getValue(item.checklistId) else null
        items.getValue(batchId) += item.copy(previousCompetence = previous?.competence, previousSector = previous?.sector) to previous
    }
    override fun finish(batchId: UUID, months: List<SurgeryImportBatchMonth>) { batches[batchId] = batches.getValue(batchId).copy(months = months) }
    override fun list(limit: Int) = batches.values.sortedByDescending { it.loadedAt }.take(limit)
    override fun get(id: UUID, lock: Boolean) = batches[id]
    override fun items(batchId: UUID) = items[batchId].orEmpty().map { it.first }
    override fun previous(batchId: UUID, checklistId: String) = items[batchId].orEmpty().firstOrNull { it.first.checklistId == checklistId }?.second
    override fun restore(batchId: UUID, checklistId: String) { store[checklistId] = items.getValue(batchId).first { it.first.checklistId == checklistId }.second!! }
    override fun remove(checklistId: String) { store.remove(checklistId) }
    override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) {
        batches[batchId] = batches.getValue(batchId).copy(undoneAt = at, undoneById = byId, undoneByName = byName)
    }
}

class InMemorySurgeryAliases: SurgeryColumnAliasPort {
    val aliases = linkedMapOf<String, SurgeryColumnAlias>()
    override fun list() = aliases.values.toList()
    override fun save(alias: SurgeryColumnAlias) { aliases[alias.key] = alias }
    override fun delete(key: String) = aliases.remove(key) != null
}

class InMemorySurgeryMonthDeletions(private val store: MutableMap<String, SurgeryChecklist>): SurgeryMonthDeletionPort {
    val copies = mutableListOf<Pair<SurgeryMonthDeletion, List<SurgeryChecklist>>>()
    override fun archiveAndDelete(deletion: SurgeryMonthDeletion, checklistIds: List<String>): Int {
        val rows = checklistIds.mapNotNull { store[it] }
        copies += deletion to rows
        rows.forEach { store.remove(it.id) }
        return rows.size
    }
}
