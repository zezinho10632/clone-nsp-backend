package com.nsp.dashboard.identity.adapter.persistence

import com.nsp.dashboard.identity.usecase.port.ImportIdentityPort
import com.nsp.dashboard.shared.persistence.ImmutableImportWriter
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("migration & !dev & !test")
class ImportIdentityPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : ImportIdentityPort {
    private val writer = ImmutableImportWriter(jdbc)
    private val tables = mapOf(
        "users" to "id name email password_hash role active profile_image_url created_by created_at updated_at".split(" ").toSet()
    )
    /** Permissões criadas depois do catálogo V2 (V8 a V11, V36, V38, V41): o acervo histórico não as conhece. */
    private val addedAfterV2 = listOf("SURGERY_CHECKLIST", "SURGERY_CENTRAL_VIEW", "BIRTH_CHECKLIST", "BIRTH_CENTRAL_VIEW", "XRAY_MANAGE",
        "DASHBOARD_VIEW", "HISTORICAL_SERIES_VIEW", "SPREADSHEET_IMPORT", "ACCESS_MANAGE", "SURGERY_MONTH_DELETE", "BIRTH_MONTH_DELETE",
        "ASSISTANT_REQUEST_MANAGE", "DASHBOARD_GOALS_MANAGE").joinToString(",", "(", ")") { "'$it'" }
    override fun verifyPermissions(permissions: List<Map<String, Any?>>, roles: Map<String, List<Map<String, Any?>>>) {
        // O acervo histórico valida o catálogo V2; permissões adicionadas depois são preservadas.
        val catalog = jdbc.queryForList("SELECT id, name, description, active FROM permissions WHERE name NOT LIKE 'MONITORING_%' AND name NOT IN $addedAfterV2", emptyMap<String, Any>())
        require(permissions.size == permissions.map { it["id"] }.distinct().size) { "Permissão duplicada no acervo" }
        check(catalog.toSet() == permissions.toSet()) { "Catálogo de permissões diverge de V2" }
        require(roles.keys == setOf("ADMIN", "MANAGER")) { "Papéis divergentes" }
        roles.forEach { (role, entries) ->
            require(entries.size == entries.map { it["id"] }.distinct().size) { "Permissão de papel duplicada" }
            val actual = jdbc.queryForList("SELECT p.id, p.name, p.description, p.active FROM permissions p JOIN role_permissions r ON r.permission_id=p.id WHERE r.role=:role AND p.name NOT LIKE 'MONITORING_%' AND p.name NOT IN $addedAfterV2", mapOf("role" to role))
            check(actual.toSet() == entries.toSet()) { "Permissões do papel $role divergem de V2" }
        }
    }
    override fun importRecord(table: String, values: Map<String, Any?>) =
        writer.insert(table, requireNotNull(tables[table]) { "Tabela não pertence a identity: $table" }, values)
}
