package com.nsp.dashboard.files.usecase

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.command.RecordDataImportBatchUseCase
import com.nsp.dashboard.files.usecase.port.DataImportBatchPort
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** Tabelas em memória (dados fictícios) no lugar do banco: o mesmo contrato do adapter, para testar lote e desfazer sem Docker. */
class InMemoryDataImportBatches : DataImportBatchPort {
    private val mapper = ObjectMapper()
    val rows = linkedMapOf<Pair<String, UUID>, DataRow>()
    val periods = mutableMapOf<UUID, Pair<String, Int>>()      // id → (status, mês)
    private val batches = linkedMapOf<UUID, DataImportBatch>()
    private val saved = mutableMapOf<UUID, List<DataImportItem>>()

    fun put(table: String, id: UUID, periodId: UUID, values: Map<String, Any?>, at: Instant): DataRow {
        val content = values + ("id" to id.toString())
        val row = DataRow(table, id, periodId, at, content, mapper.writeValueAsString(content + ("updated_at" to at.toString())))
        rows[table to id] = row
        return row
    }
    fun touch(table: String, id: UUID, at: Instant, values: Map<String, Any?> = emptyMap()) { rows[table to id]!!.let { put(table, id, it.periodId, it.content + values, at) } }
    fun remove(table: String, id: UUID, ignored: Unit = Unit) { rows.remove(table to id) }

    override fun snapshot(periodIds: Collection<UUID>) = DataSnapshot(rows.filterValues { it.periodId in periodIds }.toMap())
    override fun save(batch: DataImportBatch, items: List<DataImportItem>): DataImportBatch { batches[batch.id] = batch; saved[batch.id] = items; return batch }
    override fun list(limit: Int) = batches.values.sortedByDescending { it.loadedAt }.take(limit)
    override fun get(id: UUID, lock: Boolean) = batches[id]
    override fun items(batchId: UUID) = saved[batchId].orEmpty()
    override fun current(table: String, id: UUID) = rows[table to id]?.let { CurrentDataRow(it.updatedAt) }
    override fun periodStatus(periodId: UUID) = periods[periodId]?.first
    override fun periodMonths(periodIds: Collection<UUID>) = periodIds.mapNotNull { id -> periods[id]?.let { id to it.second } }.toMap()
    override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) { batches[batchId] = batches.getValue(batchId).copy(undoneAt = at, undoneById = byId, undoneByName = byName) }
    override fun remove(table: String, id: UUID) { rows.remove(table to id) }
    @Suppress("UNCHECKED_CAST")
    private fun previous(batchId: UUID, table: String, id: UUID): DataRow {
        val item = saved.getValue(batchId).first { it.table == table && it.rowId == id }
        val parsed = mapper.readValue(item.previous!!, Map::class.java) as Map<String, Any?>
        return DataRow(table, id, item.periodId, Instant.parse(parsed["updated_at"] as String), parsed - "updated_at", item.previous!!)
    }
    override fun restore(batchId: UUID, table: String, id: UUID) { rows[table to id] = previous(batchId, table, id) }
    override fun reinsert(batchId: UUID, table: String, id: UUID): Boolean {
        val row = previous(batchId, table, id)
        // Mesma chave natural já ocupada por outra linha: o banco recusa (ON CONFLICT DO NOTHING).
        if (rows.values.any { it.table == table && it.periodId == row.periodId && it.content["natural_key"] != null && it.content["natural_key"] == row.content["natural_key"] }) return false
        rows[table to id] = row
        return true
    }
}

val fixedClock: Clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
fun recorderFor(batches: DataImportBatchPort, user: CurrentUserProvider) = RecordDataImportBatchUseCase(batches, user, fixedClock)
