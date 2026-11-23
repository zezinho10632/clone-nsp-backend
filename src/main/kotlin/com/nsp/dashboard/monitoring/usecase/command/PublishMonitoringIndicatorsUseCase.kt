package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsInput
import com.nsp.dashboard.indicators.usecase.command.WriteMonitoringIndicatorsUseCase
import com.nsp.dashboard.monitoring.domain.*
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import com.nsp.dashboard.organization.usecase.port.OrganizationLookupPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/** Materialização pública dos indicadores; também chamada em cada correção após envio. */
@Component
class PublishMonitoringIndicatorsUseCase(private val repository: MonitoringRepositoryPort, private val indicators: WriteMonitoringIndicatorsUseCase, private val organization: OrganizationLookupPort) {
    @Transactional(propagation = Propagation.MANDATORY)
    fun execute(unit: MonitoringDistribution): MonitoringCalculation {
        val entries = repository.entries(listOf(unit.periodId)).map { it.data }
        val choices = repository.choices(listOf(unit.periodId))[unit.periodId].orEmpty().mapValues { it.value.questionKey }
        val result = MonitoringCalculations.calculate(entries, repository.fields(), choices, mapOf(unit.sectorId to repository.sectorRules().of(unit.sectorId, organization.resolveSector(unit.sectorId).name, unit.competence).profile))
        indicators.execute(WriteMonitoringIndicatorsInput(unit.periodId, unit.sectorId, result.result.complianceIndicator, result.result.fallRisk, result.result.pressureInjuryRisk))
        return result
    }
}
