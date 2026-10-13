package com.nsp.dashboard.organization.adapter.persistence

import com.nsp.dashboard.organization.usecase.port.ImportOrganizationPort
import com.nsp.dashboard.shared.persistence.ImmutableImportWriter
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("migration & !dev & !test")
class ImportOrganizationPersistenceAdapter(jdbc: NamedParameterJdbcTemplate) : ImportOrganizationPort {
    private val writer = ImmutableImportWriter(jdbc)
    private val tables = mapOf(
        "sectors" to "id name active created_at updated_at created_by".split(" ").toSet(),
        "periods" to "id sector_id month year status active created_at updated_at".split(" ").toSet(),
        "classifications" to "id name active created_at updated_at".split(" ").toSet(),
        "professional_categories" to "id name active created_at updated_at".split(" ").toSet()
    )
    override fun importRecord(table: String, values: Map<String, Any?>) =
        writer.insert(table, requireNotNull(tables[table]) { "Tabela não pertence a organization: $table" }, values)
}
