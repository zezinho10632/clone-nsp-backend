package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.MonitoringCompetence
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
@Component
class GetMonitoringDistributionQuery(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy) {
    fun execute(competence: String) = run { access.require("DISTRIBUTION_MANAGE"); MonitoringCompetence.parse(competence); repository.distributions(competence) }
}
