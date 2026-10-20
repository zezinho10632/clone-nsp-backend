package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.MonitoringCalculations
import com.nsp.dashboard.monitoring.domain.MonitoringMetas
import com.nsp.dashboard.monitoring.usecase.authorization.MonitoringAccessPolicy
import org.springframework.stereotype.Component
import java.util.UUID
@Component
class GetMonitoringPanelQuery(private val access: MonitoringAccessPolicy, private val snapshot: ReadMonitoringSnapshotQuery) {
    fun execute(competence: String, sectorId: UUID?): MonitoringPanel {
        access.require("PANEL_VIEW")
        val data = snapshot.execute(competence, sectorId)
        val records = data.entries.map { entry ->
            val metas = if (entry.data.kind == "patient") MonitoringMetas.patient.associateWith { meta ->
                when {
                    entry.data.notApplicable[meta] == true -> "notApplicable"
                    entry.data.metaDone(meta, data.fields) -> "complete"
                    else -> "incomplete"
                }
            } else emptyMap()
            MonitoringRecordView(entry, data.units.single { it.distribution.periodId == entry.periodId }, metas,
                if (entry.data.kind == "hygiene") entry.data.hygieneDone() else null, data.fixes.count { it.entryId == entry.id })
        }
        return MonitoringPanel(data, MonitoringCalculations.calculate(data.entries.map { it.data }, data.fields), records)
    }
}
