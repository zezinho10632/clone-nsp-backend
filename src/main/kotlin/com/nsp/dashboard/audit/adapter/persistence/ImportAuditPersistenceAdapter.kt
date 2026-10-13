package com.nsp.dashboard.audit.adapter.persistence

import com.nsp.dashboard.audit.usecase.port.ImportAuditPort
import com.nsp.dashboard.shared.persistence.ImmutableImportWriter
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("migration & !dev & !test")
class ImportAuditPersistenceAdapter(jdbc: NamedParameterJdbcTemplate) : ImportAuditPort {
    private val writer = ImmutableImportWriter(jdbc)
    private val tables = mapOf(
        "audit_logs" to "id user_id user_email user_name period_month period_year sector_name action resource details created_at".split(" ").toSet()
    )
    override fun importRecord(table: String, values: Map<String, Any?>) =
        writer.insert(table, requireNotNull(tables[table]) { "Tabela não pertence a audit: $table" }, values)
}
