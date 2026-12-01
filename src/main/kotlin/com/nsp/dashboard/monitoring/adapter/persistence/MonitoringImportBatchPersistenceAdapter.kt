package com.nsp.dashboard.monitoring.adapter.persistence

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringColumnAliasPort
import com.nsp.dashboard.monitoring.usecase.port.MonitoringImportBatchPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/**
 * Lotes de carga (V39). O registro anterior é a linha inteira de `monitoring_entries` em jsonb (`to_jsonb`), copiada antes da gravação do lote.
 * Desfazer devolve payload, offline e device_at com UPDATE (o histórico de correções do lançamento fica: apagar a linha o levaria junto).
 */
class MonitoringImportBatchPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper) : MonitoringImportBatchPort {
    private fun months(json: String): List<MonitoringImportBatchMonth> = mapper.readValue(json, object : TypeReference<List<Map<String, Any?>>>() {}).map {
        MonitoringImportBatchMonth(it["competence"] as String, (it["created"] as Number).toInt(), (it["updated"] as Number).toInt(),
            (it["unchanged"] as Number).toInt(), (it["skipped"] as Number).toInt())
    }
    private fun read(rs: ResultSet) = MonitoringImportBatch(rs.getObject("id", UUID::class.java), rs.getString("file_name"), months(rs.getString("months")),
        rs.getObject("loaded_by", UUID::class.java), rs.getString("loaded_by_name"), rs.getTimestamp("loaded_at").toInstant(),
        rs.getTimestamp("undone_at")?.toInstant(), rs.getObject("undone_by", UUID::class.java), rs.getString("undone_by_name"))

    override fun create(batch: MonitoringImportBatch) {
        jdbc.update("""INSERT INTO monitoring_import_batches(id,file_name,months,created,updated,unchanged,skipped,loaded_by,loaded_by_name,loaded_at)
            VALUES (:id,:file,CAST(:months AS jsonb),0,0,0,0,:by,:name,:at)""",
            mapOf("id" to batch.id, "file" to batch.fileName.take(255), "months" to mapper.writeValueAsString(batch.months),
                "by" to batch.loadedById, "name" to batch.loadedByName.take(160), "at" to Timestamp.from(batch.loadedAt)))
    }
    override fun record(batchId: UUID, item: MonitoringImportBatchItem) {
        jdbc.update("""INSERT INTO monitoring_import_batch_items(batch_id,entry_id,action,competence,sector_id,previous,saved_updated_at)
            VALUES (:batch,:id,:action,:competence,:sector,CASE WHEN :action = 'updated' THEN (SELECT to_jsonb(e) FROM monitoring_entries e WHERE e.id = :id) END,:saved)
            ON CONFLICT (batch_id,entry_id) DO NOTHING""",
            mapOf("batch" to batchId, "id" to item.entryId, "action" to item.action.code, "competence" to item.competence, "sector" to item.sectorId,
                "saved" to Timestamp.from(item.savedUpdatedAt)))
    }
    override fun finish(batchId: UUID, months: List<MonitoringImportBatchMonth>) {
        jdbc.update("""UPDATE monitoring_import_batches SET months = CAST(:months AS jsonb), created = :created, updated = :updated, unchanged = :unchanged, skipped = :skipped WHERE id = :id""",
            mapOf("id" to batchId, "months" to mapper.writeValueAsString(months), "created" to months.sumOf { it.created }, "updated" to months.sumOf { it.updated },
                "unchanged" to months.sumOf { it.unchanged }, "skipped" to months.sumOf { it.skipped }))
    }
    override fun list(limit: Int) = jdbc.query("SELECT * FROM monitoring_import_batches ORDER BY loaded_at DESC, id LIMIT :limit", mapOf("limit" to limit)) { rs, _ -> read(rs) }
    override fun get(id: UUID, lock: Boolean) = jdbc.query("SELECT * FROM monitoring_import_batches WHERE id = :id${if (lock) " FOR UPDATE" else ""}", mapOf("id" to id)) { rs, _ -> read(rs) }.singleOrNull()
    override fun items(batchId: UUID) = jdbc.query("""SELECT entry_id,action,competence,sector_id,saved_updated_at FROM monitoring_import_batch_items WHERE batch_id = :batch ORDER BY entry_id""",
        mapOf("batch" to batchId)) { rs, _ ->
        MonitoringImportBatchItem(rs.getObject("entry_id", UUID::class.java), MonitoringImportBatchAction.of(rs.getString("action")), rs.getString("competence"),
            rs.getObject("sector_id", UUID::class.java), rs.getTimestamp("saved_updated_at").toInstant())
    }
    override fun previous(batchId: UUID, entryId: UUID): MonitoringEntry? = jdbc.query("""SELECT previous->'payload' FROM monitoring_import_batch_items
            WHERE batch_id = :batch AND entry_id = :id AND previous IS NOT NULL""", mapOf("batch" to batchId, "id" to entryId)) { rs, _ ->
        mapper.readValue(rs.getString(1), MonitoringEntry::class.java)
    }.singleOrNull()
    override fun restore(batchId: UUID, entryId: UUID) {
        jdbc.update("""UPDATE monitoring_entries e SET payload = i.previous->'payload', offline = (i.previous->>'offline')::boolean, device_at = (i.previous->>'device_at')::timestamptz
            FROM monitoring_import_batch_items i WHERE i.batch_id = :batch AND i.entry_id = :id AND i.previous IS NOT NULL AND e.id = i.entry_id""",
            mapOf("batch" to batchId, "id" to entryId))
    }
    override fun remove(entryId: UUID) { jdbc.update("DELETE FROM monitoring_entries WHERE id = :id", mapOf("id" to entryId)) }
    override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) {
        jdbc.update("UPDATE monitoring_import_batches SET undone_at = :at, undone_by = :by, undone_by_name = :name WHERE id = :id",
            mapOf("id" to batchId, "at" to Timestamp.from(at), "by" to byId, "name" to byName.take(160)))
    }
}

class MonitoringColumnAliasPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : MonitoringColumnAliasPort {
    override fun list() = jdbc.query("SELECT * FROM monitoring_column_aliases ORDER BY title_key", emptyMap<String, Any>()) { rs, _ ->
        MonitoringColumnAlias(rs.getString("title_key"), rs.getString("target"), rs.getString("title"), rs.getObject("taught_by", UUID::class.java),
            rs.getString("taught_by_name"), rs.getTimestamp("taught_at").toInstant())
    }
    override fun save(alias: MonitoringColumnAlias) {
        jdbc.update("""INSERT INTO monitoring_column_aliases(title_key,target,title,taught_by,taught_by_name,taught_at) VALUES (:key,:target,:title,:by,:name,:at)
            ON CONFLICT (title_key) DO UPDATE SET target = EXCLUDED.target, title = EXCLUDED.title, taught_by = EXCLUDED.taught_by,
            taught_by_name = EXCLUDED.taught_by_name, taught_at = EXCLUDED.taught_at""",
            mapOf("key" to alias.key, "target" to alias.target, "title" to alias.title.take(500), "by" to alias.taughtById, "name" to alias.taughtByName.take(160),
                "at" to Timestamp.from(alias.taughtAt)))
    }
    override fun delete(key: String) = jdbc.update("DELETE FROM monitoring_column_aliases WHERE title_key = :key", mapOf("key" to key)) > 0
}
