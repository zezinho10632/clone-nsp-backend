package com.nsp.dashboard.birth.adapter.persistence

import com.nsp.dashboard.birth.domain.BirthMonthDeletion
import com.nsp.dashboard.birth.usecase.port.BirthMonthDeletionPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Timestamp

/** Copia as linhas inteiras (jsonb) para `birth_month_deletions` e só então apaga; a mesma lista de ids nas duas instruções. */
class BirthMonthDeletionPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate): BirthMonthDeletionPort {
    override fun archiveAndDelete(deletion: BirthMonthDeletion, checklistIds: List<String>): Int {
        val params = mapOf("id" to deletion.id,"competence" to deletion.competence,"by" to deletion.deletedById,
            "name" to deletion.deletedByName.take(160),"at" to Timestamp.from(deletion.deletedAt),"ids" to checklistIds)
        // Trava as linhas para a cópia e o apagar verem exatamente o mesmo conjunto.
        jdbc.queryForList("SELECT id FROM birth_checklists WHERE id IN (:ids) FOR UPDATE",params)
        jdbc.update("""INSERT INTO birth_month_deletions(id,competence,deleted_count,records,deleted_by,deleted_by_name,deleted_at)
            SELECT :id,:competence,count(*),coalesce(jsonb_agg(to_jsonb(s) ORDER BY s.id),'[]'::jsonb),:by,:name,:at
            FROM birth_checklists s WHERE s.id IN (:ids)""",params)
        return jdbc.update("DELETE FROM birth_checklists WHERE id IN (:ids)",params)
    }
}
