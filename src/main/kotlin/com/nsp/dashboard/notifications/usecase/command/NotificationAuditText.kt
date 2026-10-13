package com.nsp.dashboard.notifications.usecase.command

import com.nsp.dashboard.notifications.domain.*
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import java.util.UUID
import java.math.BigDecimal

@Component
class NotificationAuditText(private val organization: OrganizationLookupPort) {
    private fun category(r: NotificationRecord) = organization.resolveProfessionalCategory(r.values()["professionalCategoryId"] as UUID).name
    private fun classification(r: NotificationRecord) = organization.resolveClassification(r.values()["classificationId"] as UUID).name
    private fun number(v: Any?) = BigDecimal(v.toString()).stripTrailingZeros().toPlainString()
    fun create(kind: NotificationKind, r: NotificationRecord): String = when (kind) {
        NotificationKind.TOTAL -> "Registrou total de notificações: ${r.values()["totalQuantity"]}"
        NotificationKind.CLASSIFICATION -> "Registrou notificação por classificação: ${classification(r)} = ${r.values()["quantity"]}"
        NotificationKind.DESCRIPTION -> "Registrou notificação por descrição: ${r.values()["description"]} = ${r.values()["descriptionQuantity"]}"
        NotificationKind.PROFESSIONAL_CATEGORY -> "Registrou notificação por categoria profissional: ${category(r)} = ${r.values()["quantity"]}"
        NotificationKind.SELF -> "Registrou auto-notificação"
        NotificationKind.ADVERSE -> "Registrou evento adverso: ${r.values()["quantityCases"]} casos, ${r.values()["quantityNotifications"]} notificações"
        NotificationKind.GROWTH -> "Registrou taxa de crescimento: ${number(r.values()["growthPercentage"])}%"
    }
    fun update(kind: NotificationKind, a: NotificationRecord, b: NotificationRecord): String = when (kind) {
        NotificationKind.TOTAL -> "Atualizou total de notificações: ${a.values()["totalQuantity"]} → ${b.values()["totalQuantity"]}"
        NotificationKind.CLASSIFICATION -> "Atualizou notificação por classificação: ${classification(a)}=${a.values()["quantity"]} → ${classification(b)}=${b.values()["quantity"]}"
        NotificationKind.DESCRIPTION -> "Atualizou notificação por descrição: ${a.values()["description"]}=${a.values()["descriptionQuantity"]} → ${b.values()["description"]}=${b.values()["descriptionQuantity"]}"
        NotificationKind.PROFESSIONAL_CATEGORY -> "Atualizou notificação por categoria: ${category(a)}=${a.values()["quantity"]} → ${category(b)}=${b.values()["quantity"]}"
        NotificationKind.SELF -> "Atualizou auto-notificação: quantidade ${a.values()["notificationQuantity"]} → ${b.values()["notificationQuantity"]}, percentual ${a.values()["notificationPercentage"]} → ${b.values()["notificationPercentage"]}"
        NotificationKind.ADVERSE -> "Atualizou evento adverso: casos ${a.values()["quantityCases"]} → ${b.values()["quantityCases"]}, notificações ${a.values()["quantityNotifications"]} → ${b.values()["quantityNotifications"]}"
        NotificationKind.GROWTH -> "Atualizou taxa de crescimento: ${"%.2f".format(java.util.Locale.ROOT, a.values()["growthPercentage"])}% → ${number(b.values()["growthPercentage"])}%"
    }
    fun delete(kind: NotificationKind, r: NotificationRecord): String = when (kind) {
        NotificationKind.CLASSIFICATION -> "Removeu notificação por classificação '${classification(r)}': ${r.values()["quantity"]} registro(s)"
        NotificationKind.DESCRIPTION -> "Removeu notificação por descrição '${r.values()["description"]}': ${r.values()["descriptionQuantity"]} registro(s)"
        NotificationKind.PROFESSIONAL_CATEGORY -> "Removeu notificação por categoria '${category(r)}': ${r.values()["quantity"]} registro(s)"
        else -> error("Exclusão não suportada")
    }
}
