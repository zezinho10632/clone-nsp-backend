package com.nsp.dashboard.shared.persistence

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Timestamp
import java.time.Instant

/** Technical INSERT-only primitive. SQL identifiers must come from the owning adapter's whitelist. */
class ImmutableImportWriter(private val jdbc: NamedParameterJdbcTemplate) {
    fun insert(table: String, columns: Set<String>, values: Map<String, Any?>): Boolean {
        require(values.keys == columns) { "Campos de importação inválidos em $table" }
        val parameters = values.mapValues { (_, v) -> if (v is Instant) Timestamp.from(v) else v }
        val same = columns.joinToString(" AND ") { "$it IS NOT DISTINCT FROM :$it" }
        val inserted = jdbc.update("INSERT INTO $table (${columns.joinToString()}) VALUES (${columns.joinToString { ":$it" }}) ON CONFLICT (id) DO NOTHING", parameters)
        if (inserted == 1) return true
        check(jdbc.queryForObject("SELECT count(*) FROM $table WHERE $same", parameters, Int::class.java) == 1) {
            "Conflito de conteúdo em $table id=${values["id"]}"
        }
        return false
    }
}
