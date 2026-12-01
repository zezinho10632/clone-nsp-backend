package com.nsp.dashboard.audit.usecase.query

import com.nsp.dashboard.audit.domain.AuditLog
import com.nsp.dashboard.audit.usecase.port.AuditLogRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.ValidationException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Pedido do cliente (24/10): "A última edição foi feita há 8 horas", como no Google Planilhas, nas telas de lançamento.
 * A trilha de auditoria guarda quem alterou; os lançamentos guardam só quem criou.
 */
@Component
class GetLastEditQuery(private val repository: AuditLogRepositoryPort, private val organization: OrganizationLookupPort) {
    @Transactional(readOnly = true)
    fun execute(area: String, sectorId: UUID, year: Int, month: Int?): AuditLog? {
        val resources = areas[area] ?: throw ValidationException("area", "Área inválida")
        if (month != null && month !in 1..12) throw ValidationException("month", "Mês inválido")
        return repository.latest(resources, organization.resolveSector(sectorId).name, year, month)
    }

    companion object {
        // Nomes atuais e os do sistema original (tabelas), que vieram na migração da auditoria.
        val areas = mapOf(
            // "De onde vem este número" (Dashboard): além dos lançamentos, a planilha mensal que grava os indicadores.
            "indicator-origin" to setOf("ComplianceIndicator", "FallRiskAssessment", "PressureInjuryRiskAssessment", "SpreadsheetImport"),
            "notifications" to setOf("NotificationTotal", "SelfNotification", "AdverseEvent", "NotificationByClassification", "NotificationByDescription",
                "NotificationByProfessionalCategory", "NotificationGrowthRate", "notifications_total", "self_notifications", "adverse_events",
                "notifications_by_classification", "notifications_by_description", "notifications_by_professional_category"),
            "indicators" to setOf("ComplianceIndicator", "FallRiskAssessment", "PressureInjuryRiskAssessment", "FallRisk", "PressureInjuryRisk",
                "MetaCompliance", "HandHygiene", "MedicationCompliance", "compliance_indicators", "fall_risk_assessments",
                "pressure_injury_risk_assessments", "hand_hygiene_assessments", "medication_compliance", "meta_compliance"),
        )
    }
}
