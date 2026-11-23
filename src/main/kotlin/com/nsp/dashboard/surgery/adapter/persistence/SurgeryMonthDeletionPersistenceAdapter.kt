package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.surgery.domain.SurgeryMonthDeletion
import com.nsp.dashboard.surgery.usecase.port.SurgeryMonthDeletionPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Timestamp

/** Copia as linhas inteiras (jsonb) para `surgery_month_deletions` e só então apaga; a mesma lista de ids nas duas instruções. */
class SurgeryMonthDeletionPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate): SurgeryMonthDeletionPort {
    override fun archiveAndDelete(deletion: SurgeryMonthDeletion, checklistIds: List<String>): Int {
        val params = mapOf("id" to deletion.id,"competence" to deletion.competence,"sector" to deletion.sector,"by" to deletion.deletedById,
            "name" to deletion.deletedByName.take(160),"at" to Timestamp.from(deletion.deletedAt),"ids" to checklistIds)
        // Trava as linhas para a cópia e o apagar verem exatamente o mesmo conjunto.
        jdbc.queryForList("SELECT id FROM surgery_checklists WHERE id IN (:ids) FOR UPDATE",params)
        jdbc.update("""INSERT INTO surgery_month_deletions(id,competence,sector,deleted_count,records,deleted_by,deleted_by_name,deleted_at)
            SELECT :id,:competence,:sector,count(*),coalesce(jsonb_agg(to_jsonb(s) ORDER BY s.id),'[]'::jsonb),:by,:name,:at
            FROM surgery_checklists s WHERE s.id IN (:ids)""",params)
        return jdbc.update("DELETE FROM surgery_checklists WHERE id IN (:ids)",params)
    }
}
