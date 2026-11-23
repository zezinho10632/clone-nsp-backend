package com.nsp.dashboard.birth.adapter.persistence

import com.nsp.dashboard.birth.domain.BirthChecklist
import com.nsp.dashboard.birth.usecase.port.BirthRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import tools.jackson.core.type.TypeReference
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

class BirthPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper): BirthRepositoryPort {
    /** Também lê o registro anterior guardado no lote de carga (mesmas colunas da tabela). */
    internal fun read(rs: ResultSet) = BirthChecklist(
        id = rs.getString("id"),
        competence = rs.getString("competence"),
        origin = rs.getString("origin"),
        birthDate = rs.getString("birth_date"),
        collectionDate = rs.getString("collection_date"),
        submittedAt = rs.getString("submitted_at"),
        initials = rs.getString("initials"),
        record = rs.getString("record"),
        answers = mapper.readValue(rs.getString("answers"),object: TypeReference<Map<String,String>>() {}),
        details = mapper.readValue(rs.getString("details"),object: TypeReference<Map<String,String>>() {}),
        multi = mapper.readValue(rs.getString("multi"),object: TypeReference<Map<String,List<String>>>() {}),
        bloodLossMl = rs.getBigDecimal("blood_loss_ml")?.toDouble(),
        bloodLossIc = rs.getBigDecimal("blood_loss_ic")?.toDouble(),
        responsible = rs.getString("responsible"),
        row = rs.getObject("sheet_row") as? Int,
        userId = rs.getObject("created_by",UUID::class.java),
        userName = rs.getString("created_by_name"),
        updatedBy = rs.getString("updated_by_name"),
        createdAt = rs.getTimestamp("created_at")?.toInstant(),
        updatedAt = rs.getTimestamp("updated_at")?.toInstant(),
        screenEditedAt = optionalInstant(rs,"screen_edited_at"))
    /** A coluna é da V36; os testes de migrations antigas leem a tabela antes dela existir. */
    private fun optionalInstant(rs: ResultSet, column: String) = runCatching { rs.findColumn(column) }.getOrNull()?.let { rs.getTimestamp(it)?.toInstant() }
    override fun list() = jdbc.query("SELECT * FROM birth_checklists ORDER BY id",emptyMap<String,Any>()) { rs, _ -> read(rs) }
    override fun get(id: String) = jdbc.query("SELECT * FROM birth_checklists WHERE id=:id",mapOf("id" to id)) { rs, _ -> read(rs) }.singleOrNull()
    override fun save(checklist: BirthChecklist) {
        val r = checklist
        jdbc.update("""INSERT INTO birth_checklists(id,competence,origin,birth_date,collection_date,submitted_at,initials,record,answers,details,multi,blood_loss_ml,blood_loss_ic,responsible,sheet_row,created_by,created_by_name,updated_by_name,created_at,updated_at,screen_edited_at)
            VALUES (:id,:competence,:origin,CAST(:birth_date AS date),CAST(:collection_date AS date),:submitted_at,:initials,:record,CAST(:answers AS jsonb),CAST(:details AS jsonb),CAST(:multi AS jsonb),:blood_loss_ml,:blood_loss_ic,:responsible,:sheet_row,:created_by,:created_by_name,:updated_by_name,:created_at,:updated_at,:screen_edited_at)
            ON CONFLICT(id) DO UPDATE SET competence=EXCLUDED.competence,
            origin=EXCLUDED.origin,
            birth_date=EXCLUDED.birth_date,
            collection_date=EXCLUDED.collection_date,
            submitted_at=EXCLUDED.submitted_at,
            initials=EXCLUDED.initials,
            record=EXCLUDED.record,
            answers=EXCLUDED.answers,
            details=EXCLUDED.details,
            multi=EXCLUDED.multi,
            blood_loss_ml=EXCLUDED.blood_loss_ml,
            blood_loss_ic=EXCLUDED.blood_loss_ic,
            responsible=EXCLUDED.responsible,
            sheet_row=EXCLUDED.sheet_row,
            created_by=EXCLUDED.created_by,
            created_by_name=EXCLUDED.created_by_name,
            updated_by_name=EXCLUDED.updated_by_name,
            created_at=EXCLUDED.created_at,
            updated_at=EXCLUDED.updated_at,
            screen_edited_at=EXCLUDED.screen_edited_at""",
            mapOf(
                "id" to r.id,
                "competence" to r.competence,
                "origin" to r.origin,
                "birth_date" to r.birthDate,
                "collection_date" to r.collectionDate,
                "submitted_at" to r.submittedAt,
                "initials" to r.initials,
                "record" to r.record,
                "answers" to mapper.writeValueAsString(r.answers),
                "details" to mapper.writeValueAsString(r.details),
                "multi" to mapper.writeValueAsString(r.multi),
                "blood_loss_ml" to r.bloodLossMl,
                "blood_loss_ic" to r.bloodLossIc,
                "responsible" to r.responsible,
                "sheet_row" to r.row,
                "created_by" to r.userId,
                "created_by_name" to r.userName,
                "updated_by_name" to r.updatedBy,
                "created_at" to r.createdAt?.let(Timestamp::from),
                "updated_at" to r.updatedAt?.let(Timestamp::from),
                "screen_edited_at" to r.screenEditedAt?.let(Timestamp::from)))
    }
}
