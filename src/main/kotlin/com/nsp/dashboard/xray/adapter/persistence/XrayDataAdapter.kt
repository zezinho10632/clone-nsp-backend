package com.nsp.dashboard.xray.adapter.persistence

import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.monitoring.usecase.query.ReadSentMonitoringComplianceQuery
import com.nsp.dashboard.reporting.usecase.query.ReadReportingSnapshotQuery
import com.nsp.dashboard.xray.domain.*
import com.nsp.dashboard.xray.usecase.port.XrayDataPort
import org.springframework.stereotype.Component

/** Consome somente snapshots públicos dos contextos donos dos lançamentos. */
@Component
class XrayDataAdapter(private val reporting: ReadReportingSnapshotQuery, private val monitoring: ReadSentMonitoringComplianceQuery) : XrayDataPort {
    override fun load(year: Int): XrayData {
        val r = reporting.execute(listOf(year - 1, year), null)
        val sectors = r.sectors.filter { it.active }; val sectorIds = sectors.map { it.id }.toSet()
        val periods = r.periods.filter { it.active && it.sector.id in sectorIds }.map { it.id }.toSet()
        fun indicators(kind: IndicatorKind, mapping: Map<String, String>) = r.indicators[kind].orEmpty().values.filter { it.periodId in periods }.map { row ->
            XrayRow(row.sectorId.toString(), row.year, row.month, mapping.mapValues { (_, source) -> row.values[source] })
        }
        fun notifications(kind: NotificationKind) = r.notifications[kind].orEmpty().values.flatten().filter { it.periodId in periods }
        fun numbers(kind: NotificationKind, mapping: Map<String, String>) = notifications(kind).map { row ->
            XrayRow(row.sectorId.toString(), row.year, row.month!!, mapping.mapValues { (_, source) -> (row.values[source] as? Number)?.toDouble() })
        }
        val descriptions = notifications(NotificationKind.DESCRIPTION).filter { it.year == year }.map { it.values.getValue("description").toString() }.distinct().sorted()
        // Texto exato como referência virtual; norm fica exclusivamente no motor, para não esconder duplicidades.
        val items = listOf(Triple(NotificationKind.CLASSIFICATION, "classification", "classificationId"), Triple(NotificationKind.DESCRIPTION, "description", "description"), Triple(NotificationKind.PROFESSIONAL_CATEGORY, "category", "professionalCategoryId")).flatMap { (kind, label, ref) ->
            notifications(kind).map { row -> XrayItem(row.sectorId.toString(), row.year, row.month!!, label, row.values.getValue(ref).toString(), (row.values.getValue(if (kind == NotificationKind.DESCRIPTION) "descriptionQuantity" else "quantity") as Number).toDouble()) }
        }
        return XrayData(sectors.map { XraySector(it.id.toString(), it.name) }, indicators(IndicatorKind.COMPLIANCE, complianceMapping),
            indicators(IndicatorKind.FALL_RISK, mapOf("avaliado_adm" to "assessedOnAdmission", "alto" to "highRisk", "medio" to "mediumRisk", "baixo" to "lowRisk")),
            indicators(IndicatorKind.PRESSURE_INJURY, mapOf("avaliado_adm" to "assessedOnAdmission", "muito_alto" to "veryHigh", "alto" to "highRisk", "moderado" to "moderateRisk", "medio" to "mediumRisk", "baixo" to "lowRisk", "sem_risco" to "notAssessed")),
            numbers(NotificationKind.TOTAL, mapOf("qty" to "totalQuantity")), numbers(NotificationKind.SELF, mapOf("qty" to "notificationQuantity", "pct" to "notificationPercentage")),
            numbers(NotificationKind.ADVERSE, mapOf("cases" to "quantityCases", "notifications" to "quantityNotifications")), items,
            mapOf("classification" to r.classifications.map { XrayName(it.key.toString(), it.value) }, "category" to r.categories.map { XrayName(it.key.toString(), it.value) }, "description" to descriptions.map { XrayName(it, it) }),
            monitoring.execute(year).map { u -> XrayMonitoring(u.competence, u.sectorId.toString(), complianceMapping.mapValues { (_, source) -> u.compliance[source] }) })
    }
    companion object {
        val complianceMapping = linkedMapOf("pulseira" to "completeWristband", "comunicacao" to "patientCommunication", "medicacao" to "medicationIdentified", "higiene" to "handHygieneAdherence", "queda_adm" to "fallRiskAssessmentAdmission", "queda_dia" to "fallRiskAssessment", "lp_adm" to "pressureInjuryRiskAssessmentAdmission", "lp_dia" to "pressureInjuryRiskAssessment")
    }
}
