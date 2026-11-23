package com.nsp.dashboard.birth

import com.nsp.dashboard.birth.domain.*
import com.nsp.dashboard.birth.usecase.port.BirthColumnAliasPort
import com.nsp.dashboard.birth.usecase.port.BirthImportBatchPort
import com.nsp.dashboard.birth.usecase.port.BirthMonthDeletionPort
import java.time.Instant
import java.util.UUID

class InMemoryBirthBatches(private val store: MutableMap<String, BirthChecklist>): BirthImportBatchPort {
    val batches = linkedMapOf<UUID, BirthImportBatch>()
    val items = linkedMapOf<UUID, MutableList<Pair<BirthImportBatchItem, BirthChecklist?>>>()
    override fun create(batch: BirthImportBatch) { batches[batch.id] = batch; items[batch.id] = mutableListOf() }
    override fun record(batchId: UUID, item: BirthImportBatchItem) {
        items.getValue(batchId) += item to (if (item.action == BirthImportBatchAction.UPDATED) store.getValue(item.checklistId) else null)
    }
    override fun finish(batchId: UUID, months: List<BirthImportBatchMonth>) { batches[batchId] = batches.getValue(batchId).copy(months = months) }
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

class InMemoryBirthAliases: BirthColumnAliasPort {
    val aliases = linkedMapOf<String, BirthColumnAlias>()
    override fun list() = aliases.values.toList()
    override fun save(alias: BirthColumnAlias) { aliases[alias.key] = alias }
    override fun delete(key: String) = aliases.remove(key) != null
}

class InMemoryBirthMonthDeletions(private val store: MutableMap<String, BirthChecklist>): BirthMonthDeletionPort {
    val copies = mutableListOf<Pair<BirthMonthDeletion, List<BirthChecklist>>>()
    override fun archiveAndDelete(deletion: BirthMonthDeletion, checklistIds: List<String>): Int {
        val rows = checklistIds.mapNotNull { store[it] }
        copies += deletion to rows
        rows.forEach { store.remove(it.id) }
        return rows.size
    }
}
