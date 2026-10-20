package com.nsp.dashboard.monitoring.usecase.command

import com.nsp.dashboard.monitoring.domain.MonitoringCompetence
import com.nsp.dashboard.monitoring.domain.MonitoringDistribution
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class CopyMonitoringDistributionUseCase(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy, private val save: SaveMonitoringDistributionUseCase) {
    @Transactional
    fun execute(competence: String): List<MonitoringDistribution> {
        access.require("DISTRIBUTION_MANAGE")
        val previous = MonitoringCompetence.parse(competence).minusMonths(1).toString()
        return repository.distributions(previous).sortedBy { it.sectorId }.map { unit ->
            save.execute(SaveMonitoringDistributionInput(competence, unit.sectorId, unit.responsible.id, unit.quotas, unit.extra))
        }
    }
}
