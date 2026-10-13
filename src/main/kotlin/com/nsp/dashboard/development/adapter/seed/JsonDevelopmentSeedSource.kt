package com.nsp.dashboard.development.adapter.seed

import com.nsp.dashboard.development.usecase.port.*
import com.nsp.dashboard.organization.usecase.command.*
import com.nsp.dashboard.indicators.domain.IndicatorKind
import com.nsp.dashboard.indicators.usecase.command.IndicatorInput
import com.nsp.dashboard.notifications.domain.NotificationKind
import com.nsp.dashboard.notifications.usecase.command.NotificationInput
import org.springframework.context.annotation.Profile
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

@Component
@Profile("dev")
class JsonDevelopmentSeedSource(private val mapper: ObjectMapper) : DevelopmentSeedSourcePort {
    private fun read(name: String): JsonNode = ClassPathResource("seed-dev/$name.json").inputStream.use(mapper::readTree)
    private fun uuid(node: JsonNode, field: String) = UUID.fromString(node[field].asString())
    private fun catalog(name: String) = read(name).toList().map { SeedCatalogEntry(uuid(it, "id"), it["name"].asString(), it["active"].asBoolean(),
        Instant.parse(it["createdAt"].asString()), Instant.parse(it["updatedAt"].asString())) }
    override fun read(): DevelopmentSeed {
        val sectors = catalog("sectors"); val classifications = catalog("classifications"); val categories = catalog("professional-categories")
        val periods = read("periods").toList().map { SeedPeriodEntry(uuid(it, "id"), uuid(it, "sectorId"), it["month"].asInt(), it["year"].asInt(), it["status"].asString(),
            it["active"].asBoolean(), Instant.parse(it["createdAt"].asString()), Instant.parse(it["updatedAt"].asString())) }
        val indicatorNodes = read("indicators")
        val indicators = mapOf(IndicatorKind.COMPLIANCE to "complianceIndicator", IndicatorKind.FALL_RISK to "fallRiskAssessment", IndicatorKind.PRESSURE_INJURY to "pressureInjuryRiskAssessment").mapValues { (_, field) ->
            indicatorNodes.toList().mapNotNull { node -> node[field]?.takeUnless { it.isNull }?.let { values ->
                // O seed não possui os dois campos de admissão; permanecem null, sem fabricar histórico.
                IndicatorInput(uuid(node, "periodId"), uuid(node, "sectorId"), values.properties().associate { it.key to it.value.asDouble() })
            } }
        }
        val notifications = mutableMapOf<NotificationKind, MutableList<NotificationInput>>()
        fun add(kind: NotificationKind, node: JsonNode, values: Map<String, Any>) {
            notifications.getOrPut(kind) { mutableListOf() }.add(NotificationInput(uuid(node, "sectorId"), uuid(node, "periodId"), values = values))
        }
        read("notifications").forEach { node ->
            add(NotificationKind.TOTAL, node, mapOf("totalQuantity" to node["notificationsTotal"]["totalQuantity"].asInt()))
            add(NotificationKind.SELF, node, mapOf("notificationQuantity" to node["selfNotification"]["notificationQuantity"].asInt(), "notificationPercentage" to node["selfNotification"]["notificationPercentage"].asDouble()))
            add(NotificationKind.ADVERSE, node, mapOf("quantityCases" to node["adverseEvent"]["quantityCases"].asInt(), "quantityNotifications" to node["adverseEvent"]["quantityNotifications"].asInt()))
            node["notificationsByClassification"].forEach { entry -> add(NotificationKind.CLASSIFICATION, node, mapOf("classificationId" to classifications.single { it.name == entry["classificationName"].asString() }.id, "quantity" to entry["classificationQuantity"].asInt())) }
            node["notificationsByProfessionalCategory"].forEach { entry -> add(NotificationKind.PROFESSIONAL_CATEGORY, node, mapOf("professionalCategoryId" to categories.single { it.name == entry["professionalCategoryName"].asString() }.id, "quantity" to entry["professionalQuantity"].asInt())) }
            node["notificationsByDescription"].forEach { entry -> add(NotificationKind.DESCRIPTION, node, mapOf("description" to entry["description"].asString(), "descriptionQuantity" to entry["descriptionQuantity"].asInt())) }
        }
        return DevelopmentSeed(SeedOrganizationInput(sectors, periods, classifications, categories), indicators, notifications)
    }
}
