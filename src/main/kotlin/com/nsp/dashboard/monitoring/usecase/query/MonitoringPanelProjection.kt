package com.nsp.dashboard.monitoring.usecase.query

import com.nsp.dashboard.monitoring.domain.*

internal fun monitoringPanel(data: MonitoringSnapshot): MonitoringPanel {
        val records = data.entries.map { entry ->
            val metas = if (entry.data.kind == "patient") MonitoringMetas.patient.associateWith { meta ->
                when {
                    entry.data.notApplicable[meta] == true -> "notApplicable"
                    entry.data.metaDone(meta, data.fields) -> "complete"
                    else -> "incomplete"
                }
            } else emptyMap()
            val unit = data.units.single { it.distribution.periodId == entry.periodId }
            MonitoringRecordView(entry, unit, metas,
                if (entry.data.kind == "hygiene") entry.data.hygieneDone(unit.sector.name) else null, data.fixes.count { it.entryId == entry.id })
        }
        return MonitoringPanel(data, MonitoringCalculations.calculate(data.entries.map { it.data }, data.fields, profiles = data.units.associate { it.sector.id to MonitoringProfiles.of(it.sector.name, it.distribution.competence) }), records)
}
