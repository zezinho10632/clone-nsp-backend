package com.nsp.dashboard.xray.adapter.persistence

import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.port.XrayRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import tools.jackson.core.type.TypeReference
import java.sql.ResultSet
import java.time.Instant
import java.util.UUID

class XrayPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper) : XrayRepositoryPort {
    private fun json(v: Any?) = mapper.writeValueAsString(v)
    private inline fun <reified T> decode(rs: ResultSet, col: String): T = mapper.readValue(rs.getString(col), object : TypeReference<T>() {})
    private fun uuid(rs: ResultSet, col: String) = rs.getObject(col, UUID::class.java)
    private fun time(rs: ResultSet, col: String): Instant? = rs.getTimestamp(col)?.toInstant()
    override fun lockWrites() { jdbc.query("SELECT pg_advisory_xact_lock(736264982)", emptyMap<String, Any>()) { _, _ -> Unit } }
    override fun insertRun(run: XrayRun) {
        val a = run.analysis
        jdbc.update("""INSERT INTO xray_runs(id,created_at,user_email,user_name,scope,scope_key,scope_label,months,not_loaded,units,metrics,panorama,priorities,narrative,narrative_source,narrative_model,narrative_at,narrative_by,duration_ms)
            VALUES (:id,:created,:email,:name,CAST(:scope AS jsonb),:key,:label,CAST(:months AS jsonb),CAST(:notLoaded AS jsonb),CAST(:units AS jsonb),CAST(:metrics AS jsonb),CAST(:panorama AS jsonb),CAST(:priorities AS jsonb),CAST(:narrative AS jsonb),:source,:model,:at,:by,:duration)""",
            readingParams(run) + mapOf("created" to java.sql.Timestamp.from(run.createdAt), "email" to run.userEmail, "name" to run.userName, "scope" to json(a.scope), "key" to run.scopeKey, "label" to run.scopeLabel, "months" to json(a.months), "notLoaded" to json(a.notLoaded), "units" to json(a.units), "metrics" to json(a.metrics), "panorama" to json(a.panorama), "priorities" to json(a.priorities), "duration" to run.durationMs))
    }
    private fun readingParams(run: XrayRun) = mapOf("id" to run.id, "narrative" to json(run.narrative), "source" to run.narrativeSource, "model" to run.narrativeModel, "at" to java.sql.Timestamp.from(run.narrativeAt), "by" to run.narrativeBy)
    override fun updateReading(run: XrayRun) {
        jdbc.update("UPDATE xray_runs SET narrative=CAST(:narrative AS jsonb),narrative_source=:source,narrative_model=:model,narrative_at=:at,narrative_by=:by WHERE id=:id", readingParams(run))
    }
    private fun readRun(rs: ResultSet): XrayRun {
        val analysis = XrayAnalysis(decode(rs,"scope"), decode(rs,"months"), decode(rs,"not_loaded"), decode(rs,"units"), decode(rs,"metrics"), decode(rs,"panorama"), decode(rs,"priorities"))
        return XrayRun(uuid(rs,"id"),time(rs,"created_at")!!,rs.getString("user_email"),rs.getString("user_name"),rs.getString("scope_key"),rs.getString("scope_label"),analysis,decode(rs,"narrative"),rs.getString("narrative_source"),time(rs,"narrative_at")!!,rs.getString("narrative_by"),rs.getString("narrative_model"),rs.getLong("duration_ms"),rs.getLong("run_seq"))
    }
    override fun run(id: UUID) = jdbc.query("SELECT * FROM xray_runs WHERE id=:id",mapOf("id" to id)) { rs, _ -> readRun(rs) }.singleOrNull()
    override fun listRuns() = jdbc.query("SELECT * FROM xray_runs ORDER BY run_seq DESC LIMIT 60",emptyMap<String,Any>()) { rs, _ -> readRun(rs) }
    override fun previous(run: XrayRun) = jdbc.query("SELECT * FROM xray_runs WHERE scope_key=:key AND run_seq < (SELECT run_seq FROM xray_runs WHERE id=:id) ORDER BY run_seq DESC LIMIT 1",mapOf("id" to run.id,"key" to run.scopeKey)) { rs, _ -> readRun(rs) }.singleOrNull()
    override fun insertFinding(occurrence: XrayOccurrence) {
        val f=occurrence.finding
        jdbc.update("""INSERT INTO xray_findings(id,run_id,ordinal,fp,dimension,severity,code,sector_id,sector,indicator,period,title,detail,evidence,reopened)
            VALUES (:id,:run,:ordinal,:fp,:dimension,:severity,:code,:sectorId,:sector,:indicator,:period,:title,:detail,CAST(:evidence AS jsonb),:reopened)""",
            mapOf("id" to occurrence.id,"run" to occurrence.runId,"ordinal" to occurrence.ordinal,"fp" to f.fp,"dimension" to f.dimension,"severity" to f.severity,"code" to f.code,"sectorId" to f.sectorId?.let(UUID::fromString),"sector" to f.sector,"indicator" to f.indicator,"period" to f.period,"title" to f.title,"detail" to f.detail,"evidence" to f.evidence?.let(::json),"reopened" to occurrence.reopened))
    }
    private fun readFinding(rs: ResultSet) = XrayOccurrence(uuid(rs,"id"),uuid(rs,"run_id"),XrayFinding(rs.getString("dimension"),rs.getString("code"),rs.getString("severity"),rs.getString("fp"),rs.getString("title"),rs.getString("detail"),uuid(rs,"sector_id")?.toString(),rs.getString("sector"),rs.getString("indicator"),rs.getString("period"),rs.getString("evidence")?.let { mapper.readValue(it,XrayEvidence::class.java) }),rs.getBoolean("reopened"),rs.getInt("ordinal"))
    override fun finding(id: UUID) = jdbc.query("SELECT * FROM xray_findings WHERE id=:id",mapOf("id" to id)) { rs, _ -> readFinding(rs) }.singleOrNull()
    override fun findings(runId: UUID) = jdbc.query("SELECT * FROM xray_findings WHERE run_id=:id ORDER BY ordinal",mapOf("id" to runId)) { rs, _ -> readFinding(rs) }
    override fun occurrences(fp: String) = jdbc.query("SELECT f.* FROM xray_findings f JOIN xray_runs r ON r.id=f.run_id WHERE f.fp=:fp ORDER BY r.run_seq DESC",mapOf("fp" to fp)) { rs, _ -> readFinding(rs) }
    override fun tracks(fps: List<String>): Map<String,XrayTrack> = if(fps.isEmpty()) emptyMap() else jdbc.query("SELECT * FROM xray_tracks WHERE fp IN (:fps)",mapOf("fps" to fps)) { rs, _ ->
        XrayTrack(rs.getString("fp"),time(rs,"first_seen")!!,uuid(rs,"first_run"),uuid(rs,"last_run"),rs.getInt("seen"),rs.getString("status"),time(rs,"updated_at"),rs.getString("updated_by"),rs.getString("note"))
    }.associateBy { it.fp }
    override fun saveTrack(track: XrayTrack) {
        jdbc.update("""INSERT INTO xray_tracks(id,fp,first_seen,first_run,last_run,seen,status,updated_at,updated_by,note)
            VALUES (:id,:fp,:firstSeen,:firstRun,:lastRun,:seen,:status,:updatedAt,:updatedBy,:note)
            ON CONFLICT(fp) DO UPDATE SET last_run=EXCLUDED.last_run,seen=EXCLUDED.seen,status=EXCLUDED.status,updated_at=EXCLUDED.updated_at,updated_by=EXCLUDED.updated_by,note=EXCLUDED.note""",
            mapOf("id" to UUID.randomUUID(),"fp" to track.fp,"firstSeen" to java.sql.Timestamp.from(track.firstSeen),"firstRun" to track.firstRun,"lastRun" to track.lastRun,"seen" to track.seen,"status" to track.status,"updatedAt" to track.updatedAt?.let(java.sql.Timestamp::from),"updatedBy" to track.updatedBy,"note" to track.note))
    }
    override fun appendEvent(event: XrayEvent) {
        jdbc.update("""INSERT INTO xray_events(id,ts,kind,run_id,finding_id,fp,user_email,user_name,status_from,status_to,note,detail)
            VALUES (:id,:ts,:kind,:run,:finding,:fp,:email,:name,:from,:to,:note,:detail)""",
            mapOf("id" to event.id,"ts" to java.sql.Timestamp.from(event.ts),"kind" to event.kind,"run" to event.runId,"finding" to event.findingId,"fp" to event.fp,"email" to event.userEmail,"name" to event.userName,"from" to event.statusFrom,"to" to event.statusTo,"note" to event.note,"detail" to event.detail))
    }
    override fun events(runId: UUID?, fp: String?, kind: String?, limit: Int?): List<XrayEvent> {
        val params = mutableMapOf<String,Any>(); val filters=mutableListOf<String>()
        if(runId!=null) { params["run"]=runId; filters += "run_id=:run" }
        if(fp!=null) { params["fp"]=fp; filters += "fp=:fp" }
        if(kind!=null) { params["kind"]=kind; filters += "kind=:kind" }
        val where=if(filters.isEmpty()) "" else " WHERE "+filters.joinToString(" AND ")
        val cap=if(limit==null) "" else " LIMIT :limit".also { params["limit"]=limit }
        return jdbc.query("SELECT * FROM xray_events$where ORDER BY event_seq DESC$cap",params) { rs, _ ->
            XrayEvent(uuid(rs,"id"),time(rs,"ts")!!,rs.getString("kind"),uuid(rs,"run_id"),uuid(rs,"finding_id"),rs.getString("fp"),rs.getString("user_email"),rs.getString("user_name"),rs.getString("status_from"),rs.getString("status_to"),rs.getString("note"),rs.getString("detail"))
        }
    }
}
