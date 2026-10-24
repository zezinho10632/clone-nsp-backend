package com.nsp.dashboard.indicators.adapter.persistence

import com.nsp.dashboard.indicators.domain.*
import com.nsp.dashboard.indicators.usecase.port.IndicatorRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

@Component
class IndicatorPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : IndicatorRepositoryPort {
    override fun isMonitoringOwned(periodId: UUID) = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM indicator_monitoring_sources WHERE period_id = :id)", mapOf("id" to periodId), Boolean::class.java) == true
    override fun markMonitoringOwned(periodId: UUID, author: UUID, at: java.time.Instant) {
        jdbc.update("INSERT INTO indicator_monitoring_sources(period_id, updated_by, updated_at) VALUES (:id, :author, :at) ON CONFLICT (period_id) DO UPDATE SET updated_by = EXCLUDED.updated_by, updated_at = EXCLUDED.updated_at", mapOf("id" to periodId, "author" to author, "at" to Timestamp.from(at)))
    }
    private fun table(kind: IndicatorKind) = when (kind) {
        IndicatorKind.COMPLIANCE -> "compliance_indicators"
        IndicatorKind.FALL_RISK -> "fall_risk_assessments"
        IndicatorKind.PRESSURE_INJURY -> "pressure_injury_risk_assessments"
    }
    private fun fields(kind: IndicatorKind) = when (kind) {
        IndicatorKind.COMPLIANCE -> linkedMapOf("completeWristband" to "complete_wristband", "patientCommunication" to "patient_communication", "medicationIdentified" to "medication_identified", "handHygieneAdherence" to "hand_hygiene_adherence", "fallRiskAssessment" to "fall_risk_assessment", "pressureInjuryRiskAssessment" to "pressure_injury_risk_assessment", "fallRiskAssessmentAdmission" to "fall_risk_assessment_admission", "pressureInjuryRiskAssessmentAdmission" to "pressure_injury_risk_assessment_admission")
        IndicatorKind.FALL_RISK -> linkedMapOf("assessedOnAdmission" to "assessed_on_admission", "highRisk" to "high_risk", "mediumRisk" to "medium_risk", "lowRisk" to "low_risk")
        IndicatorKind.PRESSURE_INJURY -> linkedMapOf("assessedOnAdmission" to "assessed_on_admission", "veryHigh" to "very_high", "highRisk" to "high_risk", "mediumRisk" to "medium_risk", "lowRisk" to "low_risk", "moderateRisk" to "moderate_risk", "notAssessed" to "not_assessed")
    }
    private fun record(kind: IndicatorKind, rs: ResultSet) = IndicatorRecords.restore(
        kind, rs.getObject("id", UUID::class.java), rs.getObject("period_id", UUID::class.java), rs.getObject("sector_id", UUID::class.java),
        fields(kind).mapValues { (_, column) -> (rs.getObject(column) as Number?)?.toDouble() },
        rs.getObject("created_by", UUID::class.java), rs.getTimestamp("created_at")?.toInstant(), rs.getTimestamp("updated_at")?.toInstant(),
    )
    override fun findById(kind: IndicatorKind, id: UUID) = jdbc.query("SELECT * FROM ${table(kind)} WHERE id = :id", mapOf("id" to id)) { rs, _ -> record(kind, rs) }.singleOrNull()
    override fun findByPeriod(kind: IndicatorKind, periodId: UUID) = jdbc.query("SELECT * FROM ${table(kind)} WHERE period_id = :id", mapOf("id" to periodId)) { rs, _ -> record(kind, rs) }.singleOrNull()
    override fun findByPeriods(kind: IndicatorKind, periodIds: List<UUID>): List<IndicatorRecord> =
        if (periodIds.isEmpty()) emptyList() else jdbc.query("SELECT * FROM ${table(kind)} WHERE period_id IN (:ids) ORDER BY period_id", mapOf("ids" to periodIds)) { rs, _ -> record(kind, rs) }
    override fun findAll(kind: IndicatorKind): List<IndicatorRecord> = jdbc.query("SELECT * FROM ${table(kind)}", emptyMap<String, Any>()) { rs, _ -> record(kind, rs) }
    private fun parameters(r: IndicatorRecord): Map<String, Any?> = r.values() + mapOf(
        "id" to r.id, "periodId" to r.periodId, "sectorId" to r.sectorId, "createdBy" to r.createdBy,
        "createdAt" to r.createdAt?.let(Timestamp::from), "updatedAt" to r.updatedAt?.let(Timestamp::from),
    )
    override fun insert(kind: IndicatorKind, record: IndicatorRecord): Boolean {
        val fields = fields(kind)
        return jdbc.update("INSERT INTO ${table(kind)} (id, period_id, sector_id, ${fields.values.joinToString()}, created_by, created_at, updated_at) VALUES (:id, :periodId, :sectorId, ${fields.keys.joinToString { ":$it" }}, :createdBy, :createdAt, :updatedAt) ON CONFLICT (period_id) DO NOTHING", parameters(record)) == 1
    }
    override fun update(kind: IndicatorKind, record: IndicatorRecord) {
        jdbc.update("UPDATE ${table(kind)} SET ${fields(kind).entries.joinToString { (field, column) -> "$column = :$field" }}, updated_at = :updatedAt WHERE id = :id", parameters(record))
    }
    override fun delete(kind: IndicatorKind, id: UUID) { jdbc.update("DELETE FROM ${table(kind)} WHERE id = :id", mapOf("id" to id)) }
}
