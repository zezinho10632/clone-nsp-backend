package com.nsp.dashboard.files.adapter.persistence

import com.nsp.dashboard.files.domain.*
import com.nsp.dashboard.files.usecase.port.DataImportBatchPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Lotes da carga (V40). A foto de cada tabela é `to_jsonb` da linha (sem a coluna gerada); desfazer devolve a linha por
 * `jsonb_populate_record`, então nenhuma coluna fica de fora. Os nomes de tabela vêm só da lista abaixo (nunca do pedido).
 */
@Component
class DataImportBatchPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper) : DataImportBatchPort {
    companion object {
        val TABLES = listOf("compliance_indicators", "fall_risk_assessments", "pressure_injury_risk_assessments", "notification_totals",
            "self_notifications", "notifications_by_classification", "notifications_by_professional_category", "notifications_by_description", "adverse_events")
        private val GENERATED = setOf("normalized_description")
    }
    private val columnCache = ConcurrentHashMap<String, List<String>>()
    private fun table(name: String): String { require(name in TABLES) { "Tabela fora da carga" }; return name }
    /** Colunas gravaveis (sem as geradas), na ordem da tabela. */
    private fun columns(table: String): List<String> = columnCache.getOrPut(table(table)) {
        jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = :t AND is_generated = 'NEVER' ORDER BY ordinal_position",
            mapOf("t" to table), String::class.java).filterNotNull()
    }

    override fun snapshot(periodIds: Collection<UUID>): DataSnapshot {
        val ids = periodIds.distinct()
        if (ids.isEmpty()) return DataSnapshot.EMPTY
        val rows = TABLES.flatMap { table ->
            jdbc.query("SELECT id, period_id, updated_at, (to_jsonb(t) - 'normalized_description')::text AS json FROM $table t WHERE period_id IN (:ids)", mapOf("ids" to ids)) { rs, _ ->
                val json = rs.getString("json")
                @Suppress("UNCHECKED_CAST")
                val content = (mapper.readValue(json, Map::class.java) as Map<String, Any?>) - "updated_at"
                DataRow(table, rs.getObject("id", UUID::class.java), rs.getObject("period_id", UUID::class.java), rs.getTimestamp("updated_at").toInstant(), content, json)
            }
        }
        return DataSnapshot(rows.associateBy { it.table to it.id })
    }

    private fun months(json: String): List<DataImportBatchMonth> = mapper.readValue(json, object : TypeReference<List<Map<String, Any?>>>() {}).map {
        DataImportBatchMonth((it["month"] as Number).toInt(), (it["created"] as Number).toInt(), (it["updated"] as Number).toInt(), (it["deleted"] as Number).toInt()) }
    private fun read(rs: ResultSet) = DataImportBatch(rs.getObject("id", UUID::class.java), DataImportKind.valueOf(rs.getString("kind")), rs.getString("file_name"),
        rs.getInt("year"), months(rs.getString("months")), rs.getInt("created"), rs.getInt("updated"), rs.getInt("deleted"),
        rs.getObject("loaded_by", UUID::class.java), rs.getString("loaded_by_name"), rs.getTimestamp("loaded_at").toInstant(),
        rs.getTimestamp("undone_at")?.toInstant(), rs.getObject("undone_by", UUID::class.java), rs.getString("undone_by_name"))

    override fun save(batch: DataImportBatch, items: List<DataImportItem>): DataImportBatch {
        jdbc.update("""INSERT INTO data_import_batches(id,kind,file_name,year,months,created,updated,deleted,loaded_by,loaded_by_name,loaded_at)
            VALUES (:id,:kind,:file,:year,CAST(:months AS jsonb),:created,:updated,:deleted,:by,:name,:at)""",
            mapOf("id" to batch.id, "kind" to batch.kind.name, "file" to batch.fileName.take(255), "year" to batch.year,
                "months" to mapper.writeValueAsString(batch.months.map { mapOf("month" to it.month, "created" to it.created, "updated" to it.updated, "deleted" to it.deleted) }),
                "created" to batch.created, "updated" to batch.updated, "deleted" to batch.deleted,
                "by" to batch.loadedById, "name" to batch.loadedByName.take(160), "at" to Timestamp.from(batch.loadedAt)))
        items.forEach { item ->
            jdbc.update("""INSERT INTO data_import_batch_items(batch_id,table_name,row_id,period_id,action,previous,saved_updated_at)
                VALUES (:batch,:table,:row,:period,:action,CAST(:previous AS jsonb),:saved)""",
                mapOf("batch" to batch.id, "table" to table(item.table), "row" to item.rowId, "period" to item.periodId, "action" to item.action.code,
                    "previous" to item.previous, "saved" to item.savedUpdatedAt?.let { Timestamp.from(it) }))
        }
        return batch
    }
    override fun list(limit: Int) = jdbc.query("SELECT * FROM data_import_batches ORDER BY loaded_at DESC, id LIMIT :limit", mapOf("limit" to limit)) { rs, _ -> read(rs) }
    override fun get(id: UUID, lock: Boolean) = jdbc.query("SELECT * FROM data_import_batches WHERE id = :id${if (lock) " FOR UPDATE" else ""}", mapOf("id" to id)) { rs, _ -> read(rs) }.singleOrNull()
    override fun items(batchId: UUID) = jdbc.query("""SELECT table_name,row_id,period_id,action,previous::text AS previous,saved_updated_at
            FROM data_import_batch_items WHERE batch_id = :batch ORDER BY table_name,row_id""", mapOf("batch" to batchId)) { rs, _ ->
        DataImportItem(rs.getString("table_name"), rs.getObject("row_id", UUID::class.java), rs.getObject("period_id", UUID::class.java),
            DataImportAction.of(rs.getString("action")), rs.getString("previous"), rs.getTimestamp("saved_updated_at")?.toInstant()) }
    override fun current(table: String, id: UUID) = jdbc.query("SELECT updated_at FROM ${table(table)} WHERE id = :id", mapOf("id" to id)) { rs, _ -> CurrentDataRow(rs.getTimestamp("updated_at").toInstant()) }.singleOrNull()
    override fun periodStatus(periodId: UUID) = jdbc.query("SELECT status FROM periods WHERE id = :id", mapOf("id" to periodId)) { rs, _ -> rs.getString("status") }.singleOrNull()
    override fun periodMonths(periodIds: Collection<UUID>): Map<UUID, Int> =
        if (periodIds.isEmpty()) emptyMap()
        else jdbc.query("SELECT id, month FROM periods WHERE id IN (:ids)", mapOf("ids" to periodIds.distinct())) { rs, _ -> rs.getObject("id", UUID::class.java) to rs.getInt("month") }.toMap()
    override fun remove(table: String, id: UUID) { jdbc.update("DELETE FROM ${table(table)} WHERE id = :id", mapOf("id" to id)) }
    override fun restore(batchId: UUID, table: String, id: UUID) {
        val set = columns(table).filter { it != "id" }.joinToString(",") { "$it = r.$it" }
        jdbc.update("""UPDATE ${table(table)} t SET $set FROM data_import_batch_items i, jsonb_populate_record(NULL::${table(table)}, i.previous) r
            WHERE i.batch_id = :batch AND i.table_name = :table AND i.row_id = :id AND t.id = :id""", mapOf("batch" to batchId, "table" to table, "id" to id))
    }
    override fun reinsert(batchId: UUID, table: String, id: UUID): Boolean {
        val cols = columns(table).joinToString(",")
        return jdbc.update("""INSERT INTO ${table(table)} ($cols) SELECT ${columns(table).joinToString(",") { "r.$it" }}
            FROM data_import_batch_items i, jsonb_populate_record(NULL::${table(table)}, i.previous) r
            WHERE i.batch_id = :batch AND i.table_name = :table AND i.row_id = :id ON CONFLICT DO NOTHING""", mapOf("batch" to batchId, "table" to table, "id" to id)) > 0
    }
    override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) {
        jdbc.update("UPDATE data_import_batches SET undone_at = :at, undone_by = :by, undone_by_name = :name WHERE id = :id",
            mapOf("id" to batchId, "at" to Timestamp.from(at), "by" to byId, "name" to byName.take(160)))
    }
}
