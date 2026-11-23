package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.identity.domain.Role
import com.nsp.dashboard.identity.usecase.authorization.CurrentUserProvider
import com.nsp.dashboard.monitoring.domain.MonitoringCalculations
import com.nsp.dashboard.monitoring.domain.MonitoringProfiles
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import com.nsp.dashboard.shared.domain.AccessDeniedException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class SentMonitoringCompliance(val competence: String, val sectorId: UUID, val compliance: Map<String, Double?>)

/** Superfície pública mínima: calcula exatamente como PublishMonitoringIndicatorsUseCase; nunca expõe fichas. */
@Component
class ReadSentMonitoringComplianceQuery(private val repository: MonitoringRepositoryPort,
    private val organization: OrganizationLookupPort, private val current: CurrentUserProvider) {
    @Transactional(readOnly = true)
    fun execute(year: Int): List<SentMonitoringCompliance> {
        if (!current.require().has("XRAY_MANAGE") && !current.require().has("AUDIT_LOG_VIEW")) throw AccessDeniedException()
        val periodList = organization.listPeriods(listOf(year)).filter { it.active && it.sector.active }
        val periods = periodList.map { it.id }.toSet()
        val sent = (1..12).flatMap { repository.distributions("$year-${it.toString().padStart(2, '0')}") }.filter { it.approved != null && it.periodId in periods }
        if (sent.isEmpty()) return emptyList()
        val entries = repository.entries(sent.map { it.periodId }).groupBy { it.periodId }; val fields = repository.fields()
        val choices = repository.choices(sent.map { it.periodId })
        // O ano inteiro mistura competências: o perfil de cada unidade vale pela competência dela (regra em MonitoringSectorRules).
        val sectorRules = repository.sectorRules()
        val sectorNames = periodList.associate { it.sector.id to it.sector.name }
        return sent.map { u ->
            val profiles = mapOf(u.sectorId to sectorRules.of(u.sectorId, sectorNames.getValue(u.sectorId), u.competence).profile)
            SentMonitoringCompliance(u.competence, u.sectorId, MonitoringCalculations.calculate(entries[u.periodId].orEmpty().map { it.data }, fields, choices[u.periodId].orEmpty().mapValues { it.value.questionKey }, profiles).result.complianceIndicator)
        }
    }
}
