package com.nsp.dashboard.monitoring.usecase.query

import org.springframework.stereotype.Component
import java.util.UUID
@Component
class GetMonitoringEntriesQuery(private val snapshot: ReadMonitoringSnapshotQuery) {
    fun execute(competence: String, sectorId: UUID): MonitoringUnitEntries {
        val data = snapshot.execute(competence, sectorId)
        val users = data.entries.flatMap { listOf(it.createdBy, it.updatedBy) } + data.units.map { it.distribution.responsible }
        return MonitoringUnitEntries(data.units.single(), users.associate { it.id to it.name } + data.fixes.associate { it.userId to it.userName }, data.entries, data.fixes)
    }
}
