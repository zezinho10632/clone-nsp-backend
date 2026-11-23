package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.surgery.domain.SurgeryChecklist
import com.nsp.dashboard.surgery.usecase.port.SurgeryRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import tools.jackson.core.type.TypeReference
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

class SurgeryPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper): SurgeryRepositoryPort {
    /** Também lê o registro anterior guardado no lote de carga (mesmas colunas da tabela). */
    internal fun read(rs: ResultSet) = SurgeryChecklist(
        id = rs.getString("id"), competence = rs.getString("competence"), origin = rs.getString("origin"),
        sector = rs.getString("sector"), unit = rs.getString("unit"), procedureDate = rs.getString("procedure_date"),
        admissionDate = rs.getString("admission_date"), collectionDate = rs.getString("collection_date"),
        initials = rs.getString("initials"), record = rs.getString("record"),
        answers = mapper.readValue(rs.getString("answers"), object: TypeReference<Map<String,String>>() {}),
        userId = rs.getObject("created_by",UUID::class.java), userName = rs.getString("created_by_name"), updatedBy = rs.getString("updated_by_name"),
        createdAt = rs.getTimestamp("created_at")?.toInstant(), updatedAt = rs.getTimestamp("updated_at")?.toInstant(),
        invalidDates = rs.getString("invalid_dates")?.let { mapper.readValue(it,Any::class.java) }, sheet = rs.getString("sheet"), row = rs.getObject("sheet_row") as? Int,
        collaborators = mapper.readValue(rs.getString("collaborators"), object: TypeReference<Map<String,String>>() {}),
        screenEditedAt = optionalInstant(rs,"screen_edited_at"))
    /** A coluna é da V36; os testes de migrations antigas leem a tabela antes dela existir. */
    private fun optionalInstant(rs: ResultSet, column: String) = runCatching { rs.findColumn(column) }.getOrNull()?.let { rs.getTimestamp(it)?.toInstant() }
    override fun list() = jdbc.query("SELECT * FROM surgery_checklists ORDER BY id",emptyMap<String,Any>()) { rs, _ -> read(rs) }
    override fun get(id: String) = jdbc.query("SELECT * FROM surgery_checklists WHERE id=:id",mapOf("id" to id)) { rs, _ -> read(rs) }.singleOrNull()
    override fun save(checklist: SurgeryChecklist) {
        val r = checklist
        jdbc.update("""INSERT INTO surgery_checklists(id,competence,origin,sector,unit,procedure_date,admission_date,collection_date,initials,record,answers,invalid_dates,sheet,sheet_row,created_by,created_by_name,updated_by_name,created_at,updated_at,collaborators,screen_edited_at)
            VALUES (:id,:competence,:origin,:sector,:unit,CAST(:procedure AS date),CAST(:admission AS date),CAST(:collection AS date),:initials,:record,CAST(:answers AS jsonb),CAST(:invalid AS jsonb),:sheet,:row,:user,:name,:updatedBy,:created,:updated,CAST(:collaborators AS jsonb),:screenEdited)
            ON CONFLICT(id) DO UPDATE SET competence=EXCLUDED.competence,origin=EXCLUDED.origin,sector=EXCLUDED.sector,unit=EXCLUDED.unit,
            procedure_date=EXCLUDED.procedure_date,admission_date=EXCLUDED.admission_date,collection_date=EXCLUDED.collection_date,initials=EXCLUDED.initials,record=EXCLUDED.record,
            answers=EXCLUDED.answers,invalid_dates=EXCLUDED.invalid_dates,sheet=EXCLUDED.sheet,sheet_row=EXCLUDED.sheet_row,created_by=EXCLUDED.created_by,created_by_name=EXCLUDED.created_by_name,
            updated_by_name=EXCLUDED.updated_by_name,created_at=EXCLUDED.created_at,updated_at=EXCLUDED.updated_at,collaborators=EXCLUDED.collaborators,screen_edited_at=EXCLUDED.screen_edited_at""",
            mapOf("collaborators" to mapper.writeValueAsString(r.collaborators),"id" to r.id,"competence" to r.competence,"origin" to r.origin,"sector" to r.sector,"unit" to r.unit,"procedure" to r.procedureDate,"admission" to r.admissionDate,
                "collection" to r.collectionDate,"initials" to r.initials,"record" to r.record,"answers" to mapper.writeValueAsString(r.answers),"invalid" to r.invalidDates?.let(mapper::writeValueAsString),
                "sheet" to r.sheet,"row" to r.row,"user" to r.userId,"name" to r.userName,"updatedBy" to r.updatedBy,"created" to r.createdAt?.let(Timestamp::from),"updated" to r.updatedAt?.let(Timestamp::from),"screenEdited" to r.screenEditedAt?.let(Timestamp::from)))
    }
}
