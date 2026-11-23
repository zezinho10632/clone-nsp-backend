package com.nsp.dashboard.monitoring.adapter.persistence

import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import tools.jackson.databind.ObjectMapper
import java.util.UUID

/** JSONB conserva o formulário versionado sem acoplar domínio a serialização. Chaves e vínculos são relacionais. */
class MonitoringPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate, private val mapper: ObjectMapper) : MonitoringRepositoryPort {
    override fun distribution(periodId: UUID) = jdbc.query("SELECT payload FROM monitoring_distributions WHERE period_id = :id", mapOf("id" to periodId)) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringDistribution::class.java) }.singleOrNull()
    override fun distributions(competence: String) = jdbc.query("SELECT payload FROM monitoring_distributions WHERE payload->>'competence' = :competence ORDER BY period_id", mapOf("competence" to competence)) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringDistribution::class.java) }
    override fun saveDistribution(distribution: MonitoringDistribution) {
        jdbc.update("INSERT INTO monitoring_distributions(period_id, responsible_id, payload) VALUES (:id, :responsible, CAST(:payload AS jsonb)) ON CONFLICT (period_id) DO UPDATE SET responsible_id = EXCLUDED.responsible_id, payload = EXCLUDED.payload", mapOf("id" to distribution.periodId, "responsible" to distribution.responsible.id, "payload" to mapper.writeValueAsString(distribution)))
    }
    override fun deleteDistribution(periodId: UUID) { jdbc.update("DELETE FROM monitoring_distributions WHERE period_id = :id", mapOf("id" to periodId)) }
    override fun choices(periodIds: List<UUID>): Map<UUID, Map<String, MonitoringIndicatorChoice>> = if (periodIds.isEmpty()) emptyMap() else
        jdbc.query("SELECT period_id, meta, question_key, chosen_by, chosen_by_name, chosen_at FROM monitoring_indicator_choices WHERE period_id IN (:ids)", mapOf("ids" to periodIds)) { rs, _ ->
            MonitoringIndicatorChoice(rs.getObject(1, UUID::class.java), rs.getString(2), rs.getString(3), rs.getObject(4, UUID::class.java), rs.getString(5), rs.getTimestamp(6).toInstant())
        }.groupBy { it.periodId }.mapValues { (_, list) -> list.associateBy { it.meta } }
    override fun saveChoice(choice: MonitoringIndicatorChoice) {
        jdbc.update("INSERT INTO monitoring_indicator_choices(period_id, meta, question_key, chosen_by, chosen_by_name, chosen_at) VALUES (:period, :meta, :key, :by, :name, :at) ON CONFLICT (period_id, meta) DO UPDATE SET question_key = EXCLUDED.question_key, chosen_by = EXCLUDED.chosen_by, chosen_by_name = EXCLUDED.chosen_by_name, chosen_at = EXCLUDED.chosen_at",
            mapOf("period" to choice.periodId, "meta" to choice.meta, "key" to choice.questionKey, "by" to choice.by, "name" to choice.byName, "at" to java.sql.Timestamp.from(choice.at)))
    }
    override fun deleteChoice(periodId: UUID, meta: String) { jdbc.update("DELETE FROM monitoring_indicator_choices WHERE period_id = :period AND meta = :meta", mapOf("period" to periodId, "meta" to meta)) }
    override fun lockEntry(id: UUID) { jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(:id, 0))", mapOf("id" to id.toString())) { _, _ -> Unit } }
    override fun entry(id: UUID) = jdbc.query("SELECT payload FROM monitoring_entries WHERE id = :id", mapOf("id" to id)) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringEntry::class.java) }.singleOrNull()
    override fun entries(periodIds: List<UUID>): List<MonitoringEntry> = if (periodIds.isEmpty()) emptyList() else jdbc.query("SELECT payload FROM monitoring_entries WHERE period_id IN (:ids) ORDER BY id", mapOf("ids" to periodIds)) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringEntry::class.java) }.filterNot { it.deleted }
    override fun saveEntry(entry: MonitoringEntry) {
        jdbc.update("INSERT INTO monitoring_entries(id, period_id, payload, offline, device_at) VALUES (:id, :period, CAST(:payload AS jsonb), :offline, :deviceAt) ON CONFLICT (id) DO UPDATE SET payload = EXCLUDED.payload, offline = EXCLUDED.offline, device_at = EXCLUDED.device_at",
            mapOf("id" to entry.id, "period" to entry.periodId, "payload" to mapper.writeValueAsString(entry), "offline" to entry.offline, "deviceAt" to entry.deviceAt?.let(java.sql.Timestamp::from)))
    }
    /** Só contagens por unidade e pessoa (quem enviou por último); nenhum dado de paciente. */
    override fun offlineUsage(competence: String): List<MonitoringOfflineUsageRow> {
        val month = MonitoringCompetence.parse(competence)
        return jdbc.query("""SELECT s.id, s.name, e.payload #>> '{updatedBy,id}', e.payload #>> '{updatedBy,name}', count(*), count(*) FILTER (WHERE e.offline)
            FROM monitoring_entries e JOIN periods p ON p.id = e.period_id JOIN sectors s ON s.id = p.sector_id
            WHERE p.month = :month AND p.year = :year AND e.payload->>'deleted' = 'false'
            GROUP BY s.id, s.name, e.payload #>> '{updatedBy,id}', e.payload #>> '{updatedBy,name}'
            ORDER BY s.name, 4""", mapOf("month" to month.monthValue, "year" to month.year)) { rs, _ ->
            MonitoringOfflineUsageRow(rs.getObject(1, UUID::class.java), rs.getString(2), UUID.fromString(rs.getString(3)), rs.getString(4), rs.getInt(5), rs.getInt(6))
        }
    }
    override fun fixes(periodIds: List<UUID>): List<MonitoringFix> = if (periodIds.isEmpty()) emptyList() else jdbc.query("SELECT payload FROM monitoring_fixes WHERE period_id IN (:ids) ORDER BY payload->>'at' DESC, id", mapOf("ids" to periodIds)) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringFix::class.java) }
    override fun appendFix(fix: MonitoringFix, periodId: UUID) {
        jdbc.update("INSERT INTO monitoring_fixes VALUES (:id, :entry, :period, CAST(:payload AS jsonb))", mapOf("id" to fix.id, "entry" to fix.entryId, "period" to periodId, "payload" to mapper.writeValueAsString(fix)))
    }
    override fun fields(lock: Boolean): MonitoringFields {
        // O lock não depende da versão corrente: dois tablets não podem criar a mesma próxima versão.
        if (lock) jdbc.query("SELECT pg_advisory_xact_lock(736264981)", emptyMap<String, Any>()) { _, _ -> Unit }
        return jdbc.query("SELECT payload FROM monitoring_field_versions ORDER BY version DESC LIMIT 1", emptyMap<String, Any>()) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringFields::class.java) }.single()
    }
    override fun fieldVersions(versions: Set<Long>): Map<Long, MonitoringFields> =
        if (versions.isEmpty()) emptyMap() else jdbc.query(
            "SELECT payload FROM monitoring_field_versions WHERE version IN (:versions)", mapOf("versions" to versions),
        ) { rs, _ -> mapper.readValue(rs.getString(1), MonitoringFields::class.java) }.associateBy { it.version }

    override fun sectorRules() = MonitoringSectorRules(jdbc.query(
        "SELECT sector_id, rule, value, valid_from, changed_by, changed_by_name, changed_at FROM monitoring_sector_rules", emptyMap<String, Any>(),
    ) { rs, _ ->
        MonitoringSectorRule(rs.getObject(1, UUID::class.java), MonitoringSectorRuleKind.valueOf(rs.getString(2)), rs.getString(3), rs.getString(4),
            rs.getObject(5, UUID::class.java), rs.getString(6), rs.getTimestamp(7).toInstant())
    })
    override fun saveSectorRule(rule: MonitoringSectorRule) {
        jdbc.update("""INSERT INTO monitoring_sector_rules(id, sector_id, rule, value, valid_from, changed_by, changed_by_name, changed_at)
            VALUES (:id, :sector, :rule, :value, :from, :by, :name, :at)
            ON CONFLICT (sector_id, rule, coalesce(valid_from, '')) DO UPDATE SET value = EXCLUDED.value, changed_by = EXCLUDED.changed_by,
                changed_by_name = EXCLUDED.changed_by_name, changed_at = EXCLUDED.changed_at""",
            mapOf("id" to UUID.randomUUID(), "sector" to rule.sectorId, "rule" to rule.kind.name, "value" to rule.value, "from" to rule.validFrom,
                "by" to rule.by, "name" to rule.byName, "at" to java.sql.Timestamp.from(rule.at)))
    }

    override fun saveFields(fields: MonitoringFields) { jdbc.update("INSERT INTO monitoring_field_versions VALUES (:version, CAST(:payload AS jsonb))", mapOf("version" to fields.version, "payload" to mapper.writeValueAsString(fields))) }
}
