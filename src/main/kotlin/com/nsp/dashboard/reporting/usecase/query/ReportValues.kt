package com.nsp.dashboard.reporting.usecase.query

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.query.NotificationLaunchReference
import com.nsp.dashboard.reporting.domain.policy.IndicatorCalculationPolicy
import java.util.UUID

internal fun ReportingSnapshot.notificationValues(kind: NotificationKind, r: NotificationLaunchReference): Map<String, Any?> = when (kind) {
    NotificationKind.CLASSIFICATION -> linkedMapOf("classificationId" to r.values["classificationId"],
        "classificationName" to classifications.getValue(r.values["classificationId"] as UUID), "classificationQuantity" to r.values["quantity"])
    NotificationKind.PROFESSIONAL_CATEGORY -> linkedMapOf("professionalCategoryId" to r.values["professionalCategoryId"],
        "professionalCategory" to categories.getValue(r.values["professionalCategoryId"] as UUID), "professionalQuantity" to r.values["quantity"])
    else -> r.values
}
internal fun ReportingSnapshot.dashboardPeriod(month: Int, periods: List<com.nsp.dashboard.organization.usecase.port.PeriodReference>, general: Boolean): Map<String, Any?> {
    val ids = periods.map { it.id }.toSet()
    val policy = IndicatorCalculationPolicy()
    fun indicator(kind: IndicatorKind): Map<String, Double?>? {
        val values = indicators.getValue(kind).filterKeys { it in ids }.values.map { policy.riskLevels(kind, policy.recorded(it.values)) }
        val result = if (general) policy.aggregate(values) else values.singleOrNull()
        // Ordem do dashboard difere da leitura detalhada de LP.
        return if (kind == IndicatorKind.PRESSURE_INJURY && result != null) listOf("assessedOnAdmission", "veryHigh", "highRisk", "mediumRisk", "moderateRisk", "lowRisk", "notAssessed").associateWith { result[it] } else result
    }
    fun records(kind: NotificationKind) = notifications.getValue(kind).filterKeys { it in ids }.values.flatten()
    fun scalar(kind: NotificationKind): Map<String, Any?>? {
        val records = records(kind)
        if (records.isEmpty()) return null
        if (!general) return records.single().values
        // não observado: geral soma contagens e faz média dos percentuais gravados, sem recalculá-los.
        return records.first().values.keys.associateWith { key ->
            val values = records.map { (it.values.getValue(key) as Number).toDouble() }
            if (key.endsWith("Percentage")) values.average() else values.sum().toLong()
        }
    }
    fun grouped(kind: NotificationKind, name: String, quantity: String): List<Map<String, Any?>> {
        val values = records(kind).map { notificationValues(kind, it) }.map {
            linkedMapOf<String, Any?>(name to (if (kind == NotificationKind.PROFESSIONAL_CATEGORY) it["professionalCategory"] else it[name]), quantity to it[quantity])
        }
        if (!general) return values
        return values.groupBy { it[name] }.map { (label, entries) -> linkedMapOf(name to label, quantity to entries.sumOf { (it[quantity] as Number).toLong() }) }
    }
    return linkedMapOf("month" to month, "status" to (if (general) "AGGREGATED" else periods.singleOrNull()?.status?.name),
        "complianceIndicator" to indicator(IndicatorKind.COMPLIANCE), "fallRiskAssessment" to indicator(IndicatorKind.FALL_RISK),
        "pressureInjuryRiskAssessment" to indicator(IndicatorKind.PRESSURE_INJURY), "selfNotification" to scalar(NotificationKind.SELF),
        "adverseEvent" to scalar(NotificationKind.ADVERSE),
        "notificationsByClassification" to grouped(NotificationKind.CLASSIFICATION, "classificationName", "classificationQuantity"),
        "notificationsByDescription" to grouped(NotificationKind.DESCRIPTION, "description", "descriptionQuantity"),
        "notificationsByProfessionalCategory" to grouped(NotificationKind.PROFESSIONAL_CATEGORY, "professionalCategoryName", "professionalQuantity"),
        "notificationsTotal" to scalar(NotificationKind.TOTAL))
}
