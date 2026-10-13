package com.nsp.dashboard.notifications.adapter.persistence

import com.nsp.dashboard.notifications.usecase.port.ImportNotificationsPort
import com.nsp.dashboard.shared.persistence.ImmutableImportWriter
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("migration & !dev & !test")
class ImportNotificationsPersistenceAdapter(jdbc: NamedParameterJdbcTemplate) : ImportNotificationsPort {
    private val writer = ImmutableImportWriter(jdbc)
    private val tables = mapOf(
        "notification_totals" to "id sector_id period_id total_quantity created_by created_at updated_at".split(" ").toSet(),
        "notifications_by_classification" to "id sector_id period_id classification_id quantity created_by created_at updated_at".split(" ").toSet(),
        "notifications_by_description" to "id sector_id period_id description description_quantity created_by created_at updated_at".split(" ").toSet(),
        "notifications_by_professional_category" to "id sector_id period_id professional_category_id quantity created_by created_at updated_at".split(" ").toSet(),
        "self_notifications" to "id sector_id period_id notification_quantity notification_percentage created_by created_at updated_at".split(" ").toSet(),
        "adverse_events" to "id sector_id period_id quantity_cases quantity_notifications created_by created_at updated_at".split(" ").toSet(),
        "notification_growth_rates" to "id sector_id year growth_percentage created_by created_at updated_at".split(" ").toSet()
    )
    override fun importRecord(table: String, values: Map<String, Any?>) =
        writer.insert(table, requireNotNull(tables[table]) { "Tabela não pertence a notifications: $table" }, values)
}
