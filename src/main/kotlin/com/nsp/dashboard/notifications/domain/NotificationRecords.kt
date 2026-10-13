package com.nsp.dashboard.notifications.domain

import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

object NotificationRecords {
    fun create(kind: NotificationKind, periodId: UUID?, sectorId: UUID, year: Int?, values: Map<String, Any>, author: UUID?, now: Instant) =
        restore(kind, UUID.randomUUID(), periodId, sectorId, year, values, author, now, now)
    fun overwrite(kind: NotificationKind, old: NotificationRecord, values: Map<String, Any>, now: Instant) =
        restore(kind, old.id, old.periodId, old.sectorId, old.year, old.values() + values, old.createdBy, old.createdAt, now)
    fun restore(kind: NotificationKind, id: UUID, periodId: UUID?, sectorId: UUID, year: Int?, values: Map<String, Any>, author: UUID?, created: Instant?, updated: Instant?): NotificationRecord {
        NotificationValues.validateLaunch(kind, values)
        val c = created?.truncatedTo(ChronoUnit.MICROS)
        val u = updated?.truncatedTo(ChronoUnit.MICROS)
        return when (kind) {
            NotificationKind.TOTAL -> NotificationTotal(id, periodId!!, sectorId, values["totalQuantity"] as Int, author, c, u)
            NotificationKind.CLASSIFICATION -> NotificationByClassification(id, periodId!!, sectorId, values["classificationId"] as UUID, values["quantity"] as Int, author, c, u)
            NotificationKind.DESCRIPTION -> NotificationByDescription(id, periodId!!, sectorId, values["description"] as String, values["descriptionQuantity"] as Int, author, c, u)
            NotificationKind.PROFESSIONAL_CATEGORY -> NotificationByProfessionalCategory(id, periodId!!, sectorId, values["professionalCategoryId"] as UUID, values["quantity"] as Int, author, c, u)
            NotificationKind.SELF -> SelfNotification(id, periodId!!, sectorId, values["notificationQuantity"] as Int, NotificationValues.rounded(values["notificationPercentage"] as Double), author, c, u)
            NotificationKind.ADVERSE -> AdverseEvent(id, periodId!!, sectorId, values["quantityCases"] as Int, values["quantityNotifications"] as Int, author, c, u)
            NotificationKind.GROWTH -> NotificationGrowthRate(id, sectorId, year!!, values["growthPercentage"] as Double, author, c, u)
        }
    }
}
