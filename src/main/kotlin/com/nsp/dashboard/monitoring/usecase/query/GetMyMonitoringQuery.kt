package com.nsp.dashboard.monitoring.usecase.query

import org.springframework.stereotype.Component
@Component
class GetMyMonitoringQuery(private val snapshot: ReadMonitoringSnapshotQuery) {
    fun execute(competence: String): List<MonitoringUnitView> = snapshot.execute(competence).units
}
