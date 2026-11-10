package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class GetMonitoringPanelQuery(private val access: MonitoringAccessPolicy, private val snapshot: ReadMonitoringSnapshotQuery) {
    fun execute(competence: String, sectorId: UUID?): MonitoringPanel {
        access.require("PANEL_VIEW")
        return monitoringPanel(snapshot.execute(competence, sectorId, panel = true))
    }
}
