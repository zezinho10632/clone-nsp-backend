package com.nsp.dashboard.notifications.adapter.persistence

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.notifications.usecase.port.NotificationRepositoryPort
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

@Component
class NotificationPersistenceAdapter(private val jdbc: NamedParameterJdbcTemplate) : NotificationRepositoryPort {
    private fun table(kind: NotificationKind) = when (kind) {
        NotificationKind.TOTAL -> "notification_totals"
        NotificationKind.CLASSIFICATION -> "notifications_by_classification"
        NotificationKind.DESCRIPTION -> "notifications_by_description"
        NotificationKind.PROFESSIONAL_CATEGORY -> "notifications_by_professional_category"
        NotificationKind.SELF -> "self_notifications"
        NotificationKind.ADVERSE -> "adverse_events"
        NotificationKind.GROWTH -> "notification_growth_rates"
    }
    private fun fields(kind: NotificationKind): Map<String, String> = when (kind) {
        NotificationKind.TOTAL -> linkedMapOf("totalQuantity" to "total_quantity")
        NotificationKind.CLASSIFICATION -> linkedMapOf("classificationId" to "classification_id", "quantity" to "quantity")
        NotificationKind.DESCRIPTION -> linkedMapOf("description" to "description", "descriptionQuantity" to "description_quantity")
        NotificationKind.PROFESSIONAL_CATEGORY -> linkedMapOf("professionalCategoryId" to "professional_category_id", "quantity" to "quantity")
        NotificationKind.SELF -> linkedMapOf("notificationQuantity" to "notification_quantity", "notificationPercentage" to "notification_percentage")
        NotificationKind.ADVERSE -> linkedMapOf("quantityCases" to "quantity_cases", "quantityNotifications" to "quantity_notifications")
        NotificationKind.GROWTH -> linkedMapOf("growthPercentage" to "growth_percentage")
    }
    private fun record(kind: NotificationKind, rs: ResultSet) = NotificationRecords.restore(
        kind, rs.getObject("id", UUID::class.java), if (kind == NotificationKind.GROWTH) null else rs.getObject("period_id", UUID::class.java),
        rs.getObject("sector_id", UUID::class.java), if (kind == NotificationKind.GROWTH) rs.getInt("year") else null,
        fields(kind).mapValues { (field, column) -> when (field) {
            "classificationId", "professionalCategoryId" -> rs.getObject(column, UUID::class.java)
            "description" -> rs.getString(column)
            "notificationPercentage", "growthPercentage" -> rs.getDouble(column)
            else -> rs.getInt(column)
        } }, rs.getObject("created_by", UUID::class.java), rs.getTimestamp("created_at")?.toInstant(), rs.getTimestamp("updated_at")?.toInstant(),
    )
    override fun findById(kind: NotificationKind, id: UUID) = jdbc.query("SELECT * FROM ${table(kind)} WHERE id = :id", mapOf("id" to id)) { rs, _ -> record(kind, rs) }.singleOrNull()
    override fun findByKey(kind: NotificationKind, input: NotificationInput): NotificationRecord? {
        val where = when(kind) {
            NotificationKind.GROWTH -> "sector_id = :sectorId AND year = :year"
            NotificationKind.CLASSIFICATION -> "period_id = :periodId AND classification_id = :classificationId"
            NotificationKind.PROFESSIONAL_CATEGORY -> "period_id = :periodId AND professional_category_id = :professionalCategoryId"
            NotificationKind.DESCRIPTION -> "period_id = :periodId AND normalized_description = lower(btrim(:description))"
            else -> "period_id = :periodId"
        }
        return jdbc.query("SELECT * FROM ${table(kind)} WHERE $where", input.values + mapOf("sectorId" to input.sectorId, "periodId" to input.periodId, "year" to input.year)) { rs, _ -> record(kind, rs) }.singleOrNull()
    }
    override fun findByPeriods(kind: NotificationKind, periodIds: List<UUID>): List<NotificationRecord> =
        if(periodIds.isEmpty() || kind == NotificationKind.GROWTH) emptyList() else jdbc.query("SELECT * FROM ${table(kind)} WHERE period_id IN (:ids) ORDER BY period_id, created_at, id", mapOf("ids" to periodIds)) { rs, _ -> record(kind, rs) }
    override fun findAll(kind: NotificationKind): List<NotificationRecord> =
        jdbc.query("SELECT * FROM ${table(kind)} ORDER BY created_at, id", emptyMap<String, Any>()) { rs, _ -> record(kind, rs) }
    private fun parameters(r: NotificationRecord): Map<String, Any?> = r.values() + mapOf("id" to r.id, "sectorId" to r.sectorId, "periodId" to r.periodId, "year" to r.year, "createdBy" to r.createdBy, "createdAt" to r.createdAt?.let(Timestamp::from), "updatedAt" to r.updatedAt?.let(Timestamp::from))
    override fun insert(kind: NotificationKind, record: NotificationRecord): Boolean {
        val f = fields(kind)
        val coordinate = if (kind == NotificationKind.GROWTH) "year" else "period_id"
        val parameter = if (kind == NotificationKind.GROWTH) "year" else "periodId"
        return jdbc.update("INSERT INTO ${table(kind)} (id, sector_id, $coordinate, ${f.values.joinToString()}, created_by, created_at, updated_at) VALUES (:id, :sectorId, :$parameter, ${f.keys.joinToString { ":$it" }}, :createdBy, :createdAt, :updatedAt) ON CONFLICT DO NOTHING", parameters(record)) == 1
    }
    override fun update(kind: NotificationKind, record: NotificationRecord): Boolean {
        // Índice UNIQUE arbitrará também conflitos de chave provocados por PATCH.
        return jdbc.update("UPDATE ${table(kind)} SET ${fields(kind).entries.joinToString { (f,c) -> "$c = :$f" }}, updated_at = :updatedAt WHERE id = :id", parameters(record)) == 1
    }
    override fun delete(kind: NotificationKind, id: UUID) { jdbc.update("DELETE FROM ${table(kind)} WHERE id = :id", mapOf("id" to id)) }
    override fun lockSector(id: UUID) { jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(CAST(:id AS text), 0))", mapOf("id" to id)) { _, _ -> Unit } }
}
