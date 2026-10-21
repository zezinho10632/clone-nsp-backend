package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class GetMonitoringCentralQuery(private val access: MonitoringAccessPolicy, private val snapshot: ReadMonitoringSnapshotQuery) {
    fun execute(competence: String, sectorId: UUID?): MonitoringPanel {
        access.require("CENTRAL_VIEW")
        return monitoringPanel(snapshot.execute(competence, sectorId))
    }
}
