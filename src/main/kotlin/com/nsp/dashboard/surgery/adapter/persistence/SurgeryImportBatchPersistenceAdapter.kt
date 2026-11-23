package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.surgery.domain.*
import com.nsp.dashboard.surgery.usecase.port.SurgeryImportBatchPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.core.type.TypeReference
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/**
 * Lotes de carga (V36). O registro anterior é a linha inteira de `surgery_checklists` em jsonb (`to_jsonb`), copiada antes da
 * gravação do lote; desfazer o devolve com `jsonb_populate_record`, então nenhuma coluna fica de fora.
 */
class SurgeryImportBatchPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper): SurgeryImportBatchPort {
    private val rows = SurgeryPersistenceAdapter(jdbc,mapper)
    private fun months(json: String): List<SurgeryImportBatchMonth> = mapper.readValue(json, object: TypeReference<List<Map<String,Any?>>>() {}).map {
        SurgeryImportBatchMonth(it["competence"] as String,(it["created"] as Number).toInt(),(it["updated"] as Number).toInt(),
            (it["unchanged"] as Number).toInt(),(it["skipped"] as Number).toInt()) }
    private fun read(rs: ResultSet) = SurgeryImportBatch(rs.getObject("id",UUID::class.java),rs.getString("file_name"),rs.getString("sector"),
        months(rs.getString("months")),rs.getObject("loaded_by",UUID::class.java),rs.getString("loaded_by_name"),rs.getTimestamp("loaded_at").toInstant(),
        rs.getTimestamp("undone_at")?.toInstant(),rs.getObject("undone_by",UUID::class.java),rs.getString("undone_by_name"))

    override fun create(batch: SurgeryImportBatch) {
        jdbc.update("""INSERT INTO surgery_import_batches(id,file_name,sector,months,created,updated,unchanged,skipped,loaded_by,loaded_by_name,loaded_at)
            VALUES (:id,:file,:sector,CAST(:months AS jsonb),0,0,0,0,:by,:name,:at)""",
            mapOf("id" to batch.id,"file" to batch.fileName,"sector" to batch.sector,"months" to mapper.writeValueAsString(batch.months),
                "by" to batch.loadedById,"name" to batch.loadedByName.take(160),"at" to Timestamp.from(batch.loadedAt)))
    }
    override fun record(batchId: UUID, item: SurgeryImportBatchItem) {
        jdbc.update("""INSERT INTO surgery_import_batch_items(batch_id,checklist_id,action,competence,previous,saved_updated_at)
            VALUES (:batch,:id,:action,:competence,CASE WHEN :action = 'updated' THEN (SELECT to_jsonb(s) FROM surgery_checklists s WHERE s.id = :id) END,:saved)
            ON CONFLICT (batch_id,checklist_id) DO NOTHING""",
            mapOf("batch" to batchId,"id" to item.checklistId,"action" to item.action.code,"competence" to item.competence,"saved" to Timestamp.from(item.savedUpdatedAt)))
    }
    override fun finish(batchId: UUID, months: List<SurgeryImportBatchMonth>) {
        jdbc.update("""UPDATE surgery_import_batches SET months = CAST(:months AS jsonb), created = :created, updated = :updated, unchanged = :unchanged, skipped = :skipped WHERE id = :id""",
            mapOf("id" to batchId,"months" to mapper.writeValueAsString(months),"created" to months.sumOf { it.created },"updated" to months.sumOf { it.updated },
                "unchanged" to months.sumOf { it.unchanged },"skipped" to months.sumOf { it.skipped }))
    }
    override fun list(limit: Int) = jdbc.query("SELECT * FROM surgery_import_batches ORDER BY loaded_at DESC, id LIMIT :limit",mapOf("limit" to limit)) { rs, _ -> read(rs) }
    override fun get(id: UUID, lock: Boolean) = jdbc.query("SELECT * FROM surgery_import_batches WHERE id = :id${if (lock) " FOR UPDATE" else ""}",mapOf("id" to id)) { rs, _ -> read(rs) }.singleOrNull()
    override fun items(batchId: UUID) = jdbc.query("""SELECT checklist_id,action,competence,saved_updated_at,previous->>'competence' AS previous_competence,
            previous->>'sector' AS previous_sector FROM surgery_import_batch_items WHERE batch_id = :batch ORDER BY checklist_id""",mapOf("batch" to batchId)) { rs, _ ->
        SurgeryImportBatchItem(rs.getString("checklist_id"),SurgeryImportBatchAction.of(rs.getString("action")),rs.getString("competence"),
            rs.getTimestamp("saved_updated_at").toInstant(),rs.getString("previous_competence"),rs.getString("previous_sector")) }
    override fun previous(batchId: UUID, checklistId: String) = jdbc.query("""SELECT (jsonb_populate_record(NULL::surgery_checklists, previous)).*
            FROM surgery_import_batch_items WHERE batch_id = :batch AND checklist_id = :id AND previous IS NOT NULL""",
        mapOf("batch" to batchId,"id" to checklistId)) { rs, _ -> rows.read(rs) }.singleOrNull()
    override fun restore(batchId: UUID, checklistId: String) {
        val params = mapOf("batch" to batchId,"id" to checklistId)
        jdbc.update("DELETE FROM surgery_checklists WHERE id = :id",params)
        jdbc.update("""INSERT INTO surgery_checklists SELECT (jsonb_populate_record(NULL::surgery_checklists, previous)).*
            FROM surgery_import_batch_items WHERE batch_id = :batch AND checklist_id = :id AND previous IS NOT NULL""",params)
    }
    override fun remove(checklistId: String) { jdbc.update("DELETE FROM surgery_checklists WHERE id = :id",mapOf("id" to checklistId)) }
    override fun markUndone(batchId: UUID, byId: UUID, byName: String, at: Instant) {
        jdbc.update("UPDATE surgery_import_batches SET undone_at = :at, undone_by = :by, undone_by_name = :name WHERE id = :id",
            mapOf("id" to batchId,"at" to Timestamp.from(at),"by" to byId,"name" to byName.take(160)))
    }
}
