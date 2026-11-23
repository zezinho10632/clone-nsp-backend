package com.nsp.dashboard.surgery.adapter.persistence

import com.nsp.dashboard.surgery.domain.SurgeryColumnAlias
import com.nsp.dashboard.surgery.usecase.port.SurgeryColumnAliasPort
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Timestamp
import java.util.UUID

class SurgeryColumnAliasPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate): SurgeryColumnAliasPort {
    override fun list() = jdbc.query("SELECT * FROM surgery_column_aliases ORDER BY title_key",emptyMap<String,Any>()) { rs, _ ->
        SurgeryColumnAlias(rs.getString("title_key"),rs.getString("target"),rs.getString("title"),rs.getObject("taught_by",UUID::class.java),
            rs.getString("taught_by_name"),rs.getTimestamp("taught_at").toInstant()) }
    override fun save(alias: SurgeryColumnAlias) {
        jdbc.update("""INSERT INTO surgery_column_aliases(title_key,target,title,taught_by,taught_by_name,taught_at) VALUES (:key,:target,:title,:by,:name,:at)
            ON CONFLICT (title_key) DO UPDATE SET target = EXCLUDED.target, title = EXCLUDED.title, taught_by = EXCLUDED.taught_by,
            taught_by_name = EXCLUDED.taught_by_name, taught_at = EXCLUDED.taught_at""",
            mapOf("key" to alias.key,"target" to alias.target,"title" to alias.title,"by" to alias.taughtById,"name" to alias.taughtByName.take(160),"at" to Timestamp.from(alias.taughtAt)))
    }
    override fun delete(key: String) = jdbc.update("DELETE FROM surgery_column_aliases WHERE title_key = :key",mapOf("key" to key)) > 0
}
