package com.nsp.dashboard.monitoring.adapter.persistence

import com.nsp.dashboard.monitoring.usecase.port.MonitoringSectorAliasPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.util.UUID

class MonitoringSectorAliasPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : MonitoringSectorAliasPort {
    override fun aliases(): Map<String, UUID> = jdbc.query("SELECT alias_key, sector_id FROM monitoring_sector_aliases", emptyMap<String, Any>()) { rs, _ ->
        rs.getString(1) to rs.getObject(2, UUID::class.java) }.toMap()
    override fun save(key: String, sectorId: UUID) {
        jdbc.update("INSERT INTO monitoring_sector_aliases(alias_key, sector_id) VALUES (:key, :sector) ON CONFLICT (alias_key) DO UPDATE SET sector_id = EXCLUDED.sector_id",
            mapOf("key" to key.take(160), "sector" to sectorId))
    }
}
