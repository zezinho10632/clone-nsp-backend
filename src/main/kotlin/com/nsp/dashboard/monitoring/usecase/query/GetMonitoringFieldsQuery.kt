package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import com.nsp.dashboard.monitoring.usecase.port.MonitoringRepositoryPort
import org.springframework.stereotype.Component
@Component
class GetMonitoringFieldsQuery(private val repository: MonitoringRepositoryPort, private val access: MonitoringAccessPolicy) {
    fun execute() = run { access.requireRead(); repository.fields() }
}
